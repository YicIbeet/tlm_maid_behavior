package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * Uninterruptible meal lock (1.3.2) with 1.3.3 / 1.3.4 diagnostics.
 *
 * <p>TLM starts a work / heal meal and calls {@code startUsingItem}. From that point the eating
 * animation and use duration must finish: combat, shields, bows, panic, follow and TLM's passive
 * shield tick are all allowed to <em>try</em> to stop the item use, but the guard mixin cancels
 * them.
 *
 * <p>The lock only applies while the active use item is still edible for the maid and the hand
 * still contains that item. Normal completion, death / removal and the player taking the food away
 * are always allowed to stop.
 *
 * <p>1.3.4 diagnostics (all under {@code [meal].lock_log}):
 * <ul>
 *   <li>{@code meal-lock begin} — once per animation (start RETURN);</li>
 *   <li>{@code meal-gate: already eating, restart suppressed} — at most once per lock, so a meal
 *       no longer writes one line per tick;</li>
 *   <li>{@code meal-complete: completeUsingItem} — the completion hook actually ran;</li>
 *   <li>{@code meal-lock complete} — lock released by completion;</li>
 *   <li>{@code meal-lock released: reason=...} — the lock was dropped for another reason
 *       ({@code timeout} = use duration reached 0 without the completion hook,
 *       {@code not-using} / {@code food-gone} / {@code hand-changed} / {@code dead}).</li>
 * </ul>
 */
public final class MealLockState {
    private static final Map<UUID, Lock> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> COMPLETING = new ConcurrentHashMap<>();

    private MealLockState() {
    }

    /** Called at the meal task start RETURN, after TLM has moved the food and started using it. */
    public static void begin(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        if (!MaidBehaviorConfig.MEAL_UNINTERRUPTIBLE.get()) {
            return;
        }
        if (!maid.isUsingItem()) {
            return;
        }
        ItemStack use = maid.getUseItem();
        if (!MaidFood.isFood(maid, use)) {
            return;
        }
        InteractionHand hand = maid.getUsedItemHand();
        ItemStack inHand = maid.getItemInHand(hand);
        if (inHand.isEmpty() || !ItemStack.isSameItemSameComponents(inHand, use)) {
            return;
        }
        ACTIVE.put(maid.getUUID(), new Lock(hand, use.copy(), false));
        if (MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] meal-lock begin: maid={} hand={} item={} tick={}",
                    shortId(maid), hand, use.getItem(), maid.tickCount);
        }
    }

    /**
     * 1.4.0: the extra hand is a virtual off-hand use -- {@code useItem} is the hidden item but
     * the real off hand is unchanged. The lock therefore cannot validate against
     * {@code getItemInHand(OFF_HAND)}; it validates against {@link ExtraHandState} instead.
     */
    public static void beginVirtual(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        if (!MaidBehaviorConfig.MEAL_UNINTERRUPTIBLE.get()) {
            return;
        }
        ItemStack use = maid.getUseItem();
        if (use.isEmpty() || !ExtraHandState.isActive(maid)) {
            return;
        }
        ACTIVE.put(maid.getUUID(), new Lock(InteractionHand.OFF_HAND, use.copy(), true));
        if (MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] meal-lock begin (extra hand): maid={} item={} tick={}",
                    shortId(maid), use.getItem(), maid.tickCount);
        }
    }

    public static boolean isActive(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide()) {
            return false;
        }
        Lock lock = ACTIVE.get(maid.getUUID());
        if (lock == null) {
            return false;
        }
        if (lock.virtual) {
            if (maid.isRemoved() || !ExtraHandState.isActive(maid)) {
                ACTIVE.remove(maid.getUUID());
                return false;
            }
            return ItemStack.isSameItemSameComponents(maid.getUseItem(), lock.useItem);
        }
        if (maid.isRemoved() || !maid.isUsingItem()
                || !MaidFood.isFood(maid, maid.getUseItem())) {
            ACTIVE.remove(maid.getUUID());
            return false;
        }
        return ItemStack.isSameItemSameComponents(maid.getUseItem(), lock.useItem);
    }

    /**
     * Logs the "a new meal was refused while this animation is still running" line at most once per
     * lock. TLM asks both meal tasks every tick, so logging each attempt produced ~2 lines per tick
     * (2797 lines in the 1.3.3 run).
     */
    public static void logGateSuppressed(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        if (!MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
            return;
        }
        Lock lock = ACTIVE.get(maid.getUUID());
        if (lock == null || lock.gateLogged) {
            return;
        }
        lock.gateLogged = true;
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] meal-gate: already eating, restart suppressed: maid={} item={} tick={}",
                shortId(maid), maid.getUseItem().getItem(), maid.tickCount);
    }

    public static void markCompleting(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        COMPLETING.put(maid.getUUID(), Boolean.TRUE);
        if (MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] meal-complete: completeUsingItem: maid={} tick={}",
                    shortId(maid), maid.tickCount);
        }
    }

    public static void end(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        boolean wasActive = ACTIVE.remove(maid.getUUID()) != null;
        COMPLETING.remove(maid.getUUID());
        if (wasActive && MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] meal-lock complete: maid={} tick={}",
                    shortId(maid), maid.tickCount);
        }
    }

    public static void clear(EntityMaid maid) {
        ACTIVE.remove(maid.getUUID());
        COMPLETING.remove(maid.getUUID());
    }

    /** 1.10.9: server stopped, so no lock from the old world may pause the next one. */
    public static int clearAll() {
        int cleared = ACTIVE.size() + COMPLETING.size();
        ACTIVE.clear();
        COMPLETING.clear();
        return cleared;
    }

    /** Called from the LivingEntity#stopUsingItem guard. */
    public static boolean shouldBlockStop(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return false;
        }
        if (maid.isDeadOrDying() || maid.isRemoved()) {
            release(maid, "dead");
            return false;
        }
        if (COMPLETING.containsKey(maid.getUUID())) {
            return false;
        }
        Lock lock = ACTIVE.get(maid.getUUID());
        if (lock == null) {
            return false;
        }
        if (lock.virtual) {
            if (maid.getUseItemRemainingTicks() <= 0) {
                release(maid, "timeout");
                return false;
            }
            if (!ExtraHandState.isActive(maid)) {
                release(maid, "not-using");
                return false;
            }
            return true;
        }
        // Use duration reached 0: the vanilla completion path is about to run. Let it through and
        // keep the lock so MealCompleteMixin / end() can report the completion.
        if (maid.getUseItemRemainingTicks() <= 0) {
            release(maid, "timeout");
            return false;
        }
        if (!maid.isUsingItem()) {
            release(maid, "not-using");
            return false;
        }
        ItemStack use = maid.getUseItem();
        if (!MaidFood.isFood(maid, use)) {
            release(maid, "food-gone");
            return false;
        }
        ItemStack inHand = maid.getItemInHand(lock.hand);
        if (inHand.isEmpty() || !ItemStack.isSameItemSameComponents(inHand, use)) {
            release(maid, "hand-changed");
            return false;
        }
        return true;
    }

    /** Drops stale locks whose use item disappeared without a completion. */
    public static void tick(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        Lock lock = ACTIVE.get(maid.getUUID());
        if (lock == null) {
            COMPLETING.remove(maid.getUUID());
            return;
        }
        if (lock.virtual) {
            if (maid.isRemoved() || !ExtraHandState.isActive(maid)) {
                ACTIVE.remove(maid.getUUID());
                COMPLETING.remove(maid.getUUID());
                if (MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
                    MaidBehaviorMod.LOGGER.info(
                            "[tlm_maid_behavior] meal-lock released: reason=not-using maid={} tick={}",
                            shortId(maid), maid.tickCount);
                }
            }
            return;
        }
        if (maid.isRemoved() || !maid.isUsingItem()) {
            ACTIVE.remove(maid.getUUID());
            COMPLETING.remove(maid.getUUID());
            if (MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior] meal-lock released: reason=not-using maid={} tick={}",
                        shortId(maid), maid.tickCount);
            }
        }
    }

    private static void release(EntityMaid maid, String reason) {
        boolean wasActive = ACTIVE.remove(maid.getUUID()) != null;
        if (wasActive && MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] meal-lock released: reason={} maid={} tick={}",
                    reason, shortId(maid), maid.tickCount);
        }
    }

    private static String shortId(EntityMaid maid) {
        return maid.getUUID().toString().substring(0, 8);
    }

    private static final class Lock {
        private final InteractionHand hand;
        private final ItemStack useItem;
        private final boolean virtual;
        private boolean gateLogged;

        private Lock(InteractionHand hand, ItemStack useItem, boolean virtual) {
            this.hand = hand;
            this.useItem = useItem;
            this.virtual = virtual;
        }
    }
}
