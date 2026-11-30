package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.inventory.ExtraHandHandler;
import org.ibeet.tlmmaidbehavior.inventory.ExtraHandHolder;
import org.ibeet.tlmmaidbehavior.mixin.LivingEntityAccessor;

/**
 * 1.4.0: server-side virtual off-hand use for the hidden extra hand.
 *
 * <p>The item never enters the main / off hand. {@code useItem} is pointed at the hidden stack and
 * the vanilla use flags (using-item + off-hand) are set, while {@code getOffhandItem()} keeps the
 * real off-hand stack (shield / weapon / empty). The renderer therefore plays an off-hand EAT
 * animation without drawing the hidden item, and the real off-hand item keeps rendering.
 *
 * <p>{@code useItem}, {@code useItemRemaining}, {@code triggerItemUseEffects} and
 * {@code setLivingEntityFlag} are protected / private, so they are driven through
 * {@link LivingEntityAccessor}.
 *
 * <p>1.6.1 trash-slot model (see {@code docs/1.6.1-额外手垃圾槽-设计.md}): once a use finishes,
 * the spent stack is tagged with {@link ExtraHandHandler#USED_KEY} and kept in the slot as trash.
 * Every settle path ({@link #settleSlot}) deletes a tagged stack and returns an untagged one to the
 * backpack, so an interrupted (unused) item still goes back while a used one can never be refunded.
 * The trash survives until the next fill, the maid's death or a save reload.
 *
 * <p>1.7.0: a {@code trash} use (see {@code docs/1.7.0-垃圾兜底-计划.md}) keeps the tagged stack in
 * the slot: {@code finish} applies the effect via {@code finishUsingItem} but skips the consume,
 * the container and the refund, so the same trash can be used again.
 *
 * <p>1.7.1: containers (bowl / bottle) are produced by TLM only ({@code MaidAfterEatEvent} ->
 * {@code ConvertFoodEatenEvent}, {@code PotionItemUse}); this class never inserts one. For a trash
 * use the food copy is stripped of its container data ({@link #withoutContainer}), so TLM's
 * listeners give nothing back.
 */
public final class ExtraHandState {
    /**
     * 1.4.3: these are assigned by {@code EntityMaidExtraHandMixin}'s static initializer, which
     * Mixin merges into {@code EntityMaid.<clinit>}. Registering them here (in ExtraHandState's own
     * static initializer) only happened when the {@code defineSynchedData} TAIL injection first
     * touched this class -- i.e. after {@code SynchedEntityData.Builder} had already sized its
     * array from the ids known at construction. The first maid loaded from a save then registered
     * ids 56..58 too late and threw {@code ArrayIndexOutOfBoundsException}, and vanilla dropped
     * the entity (the saved maid disappeared). Do not move these back to {@code defineId} calls in
     * this class.
     */
    public static EntityDataAccessor<Boolean> ACTIVE;
    public static EntityDataAccessor<ItemStack> ITEM;
    public static EntityDataAccessor<Integer> REMAINING;
    /** 1.5.1: short client-side window used only by the potion throw animation condition. */
    public static EntityDataAccessor<Boolean> THROWING;

    private static final Map<UUID, State> ACTIVE_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> THROW_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> PENDING_SWING = new ConcurrentHashMap<>();
    private static final Set<UUID> PENDING_NORMALIZE = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> CLIENT_ACTIVE = ConcurrentHashMap.newKeySet();

    private ExtraHandState() {
    }

    public static ExtraHandHandler handler(EntityMaid maid) {
        if (maid instanceof ExtraHandHolder holder) {
            return holder.tlmMaidBehavior$extraHand();
        }
        throw new IllegalStateException("EntityMaid is missing the extra-hand mixin");
    }

    /** Starts the virtual off-hand use of the stack already stored in the extra hand. */
    public static void begin(EntityMaid maid, ItemStack item) {
        begin(maid, item, false);
    }

    /**
     * 1.7.0: {@code trash = true} marks a last-resort use of the tagged stack already in the slot.
     * The use still runs through the virtual hand, but {@link #finish} neither consumes the stack
     * nor produces a container.
     */
    public static void begin(EntityMaid maid, ItemStack item, boolean trash) {
        if (maid.level().isClientSide()) {
            return;
        }
        ItemStack use = item.copy();
        use.setCount(1);
        int duration = Math.max(1, use.getUseDuration(maid));
        State state = new State(use, duration, trash);
        ACTIVE_STATES.put(maid.getUUID(), state);
        THROW_TICKS.remove(maid.getUUID());
        maid.getEntityData().set(THROWING, false);
        handler(maid).setStackInSlot(0, use.copy());

        maid.getEntityData().set(ACTIVE, true);
        maid.getEntityData().set(ITEM, use.copy());
        maid.getEntityData().set(REMAINING, duration);
        setUseItem(maid, use.copy());
        setUseItemRemaining(maid, duration);
        setUsingFlags(maid, true);
    }

    /**
     * 1.5.1: short "throwing" window for the dedicated TLM animation
     * {@code swing_offhand:throwable_potion}. The extra-hand stack itself is not touched; only the
     * synced {@link #ITEM} is exposed to the client animation condition for about half a second.
     */
    public static void beginThrow(EntityMaid maid, ItemStack potion) {
        if (maid.level().isClientSide()) {
            return;
        }
        ItemStack item = potion.copy();
        item.setCount(1);
        THROW_TICKS.put(maid.getUUID(), 12);
        PENDING_SWING.put(maid.getUUID(), 1);
        maid.getEntityData().set(THROWING, true);
        maid.getEntityData().set(ITEM, item);
    }

    public static boolean isActive(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return maid.getEntityData().get(ACTIVE);
        }
        return ACTIVE_STATES.containsKey(maid.getUUID());
    }

    /** Server-only per-tick driver, called from {@code MaidBehaviorEvents#onMaidTick}. */
    public static void tick(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        if (PENDING_NORMALIZE.remove(maid.getUUID())) {
            // A half-used extra hand must not survive a save / load: tagged trash is deleted,
            // an unused stack goes back to the backpack.
            clearAndSettle(maid, "load");
            ExtraHandMeal.clearLogState(maid);
        }

        Integer swingDelay = PENDING_SWING.get(maid.getUUID());
        if (swingDelay != null) {
            if (swingDelay <= 0) {
                PENDING_SWING.remove(maid.getUUID());
                if (!maid.isRemoved()) {
                    maid.swing(InteractionHand.OFF_HAND);
                }
            } else {
                PENDING_SWING.put(maid.getUUID(), swingDelay - 1);
            }
        }

        Integer throwTicks = THROW_TICKS.get(maid.getUUID());
        if (throwTicks != null) {
            if (throwTicks <= 1) {
                THROW_TICKS.remove(maid.getUUID());
                maid.getEntityData().set(THROWING, false);
                if (!maid.getEntityData().get(ACTIVE)) {
                    maid.getEntityData().set(ITEM, ItemStack.EMPTY);
                }
            } else {
                THROW_TICKS.put(maid.getUUID(), throwTicks - 1);
            }
        }

        State state = ACTIVE_STATES.get(maid.getUUID());
        if (state == null) {
            // 1.6.1: no active use. An untagged leftover is an unused item that is owed back to the
            // backpack; a tagged one is trash and stays here until the next fill / death / load.
            ItemStack idle = handler(maid).getStackInSlot(0);
            if (!idle.isEmpty() && !ExtraHandHandler.isUsed(idle)) {
                settleSlot(maid, "idle");
            }
            return;
        }
        if (maid.isRemoved() || maid.isDeadOrDying()) {
            clearAndSettle(maid, "death");
            return;
        }
        if (!maid.isUsingItem()) {
            clearAndSettle(maid, "not-using");
            return;
        }

        ItemStack stored = handler(maid).getStackInSlot(0);
        if (stored.isEmpty() || !ItemStack.isSameItemSameComponents(stored, state.item)) {
            clearAndSettle(maid, "item-gone");
            return;
        }

        if (state.remaining <= 0) {
            finish(maid, state);
            return;
        }

        // Mirror vanilla updateUsingItem order: onUseTick, then effects, then decrement.
        stored.getItem().onUseTick(maid.level(), maid, stored, state.remaining);
        if (shouldTriggerEffects(stored, state.remaining, maid)) {
            // Server side: this is for the broadcast eating sound only. The item crumbs are
            // spawned by clientTick (ServerLevel.addParticle is a no-op).
            ((LivingEntityAccessor) maid).tlmMaidBehavior$triggerItemUseEffects(stored, 5);
        }
        state.remaining--;

        maid.getEntityData().set(REMAINING, state.remaining);
        setUseItemRemaining(maid, state.remaining);
        if (state.remaining <= 0) {
            finish(maid, state);
        }
    }

    /** Client-side: mirror the synced item / remaining into the vanilla fields. */
    public static void clientSync(EntityMaid maid) {
        if (!maid.level().isClientSide()) {
            return;
        }
        if (maid.getEntityData().get(ACTIVE)) {
            CLIENT_ACTIVE.add(maid.getUUID());
            ItemStack item = maid.getEntityData().get(ITEM);
            setUseItem(maid, item.copy());
            setUseItemRemaining(maid, maid.getEntityData().get(REMAINING));
        } else if (CLIENT_ACTIVE.remove(maid.getUUID())) {
            setUseItem(maid, ItemStack.EMPTY);
            setUseItemRemaining(maid, 0);
        }
    }

    /** Called when a saved maid is read: the half-used state is never restored. */
    public static void markNormalize(EntityMaid maid) {
        if (!maid.level().isClientSide()) {
            PENDING_NORMALIZE.add(maid.getUUID());
        }
    }

    /**
     * Client-side crumb pass (1.4.1, plan B).
     *
     * <p>The virtual use cancels the vanilla {@code updatingUsingItem} on the client too, so the
     * vanilla {@code spawnItemParticles} never runs. The server call to
     * {@code triggerItemUseEffects} only broadcasts the eating sound ({@code ServerLevel.addParticle}
     * is empty). Spawn the {@code ItemParticleOption} here, with the same time window as vanilla;
     * sound stays server-side, so there is no double sound.
     */
    public static void clientTick(EntityMaid maid) {
        if (!maid.level().isClientSide() || !maid.getEntityData().get(ACTIVE)) {
            return;
        }
        ItemStack use = maid.getUseItem();
        if (use.isEmpty() || use.getUseAnimation() != UseAnim.EAT) {
            return;
        }
        int remaining = maid.getUseItemRemainingTicks();
        if (shouldTriggerEffects(use, remaining, maid)) {
            ((LivingEntityAccessor) maid).tlmMaidBehavior$spawnItemParticles(use, 5);
        }
    }

    /** Same window as vanilla {@code LivingEntity#shouldTriggerItemUseEffects}. */
    private static boolean shouldTriggerEffects(ItemStack stack, int remaining, EntityMaid maid) {
        int duration = stack.getUseDuration(maid);
        int elapsed = duration - remaining;
        return elapsed > (int) (duration * 0.21875F) && remaining % 4 == 0;
    }

    /** Death / interrupt / load: settle the slot by its marker, then clear the use. */
    public static void clearAndSettle(EntityMaid maid, String reason) {
        if (maid.level().isClientSide()) {
            return;
        }
        ACTIVE_STATES.remove(maid.getUUID());
        THROW_TICKS.remove(maid.getUUID());
        PENDING_SWING.remove(maid.getUUID());
        maid.getEntityData().set(THROWING, false);
        if (!maid.getEntityData().get(ACTIVE)) {
            maid.getEntityData().set(ITEM, ItemStack.EMPTY);
        }
        settleSlot(maid, reason);
        writeIdle(maid);
        MealLockState.clear(maid);
        HealMealState.clear(maid);
    }

    /**
     * 1.6.1: the single exit of the extra-hand slot.
     *
     * <p>A stack that was used once (tagged with {@link ExtraHandHandler#USED_KEY}) is trash and is
     * deleted; an untagged stack is an unused leftover and goes back to the backpack, exactly like
     * 1.4.0-1.6.0 did. Call only when no virtual use is active: the slot is emptied either way.
     */
    public static void settleSlot(EntityMaid maid, String reason) {
        if (maid.level().isClientSide()) {
            return;
        }
        ExtraHandHandler handler = handler(maid);
        ItemStack stack = handler.getStackInSlot(0);
        if (stack.isEmpty()) {
            return;
        }
        handler.setStackInSlot(0, ItemStack.EMPTY);
        if (ExtraHandHandler.isUsed(stack)) {
            log(maid, "discard reason=" + reason + " item=" + stack.getItem());
        } else {
            BorrowReturnState.insertOrDrop(maid, stack);
            log(maid, "refund reason=" + reason + " item=" + stack.getItem());
        }
    }

    private static void finish(EntityMaid maid, State state) {
        // 1.7.1: containers are TLM's job (`MaidAfterEatEvent` -> ConvertFoodEatenEvent, and
        // `PotionItemUse` for the bottle). We never insert a container ourselves. A trash use
        // additionally strips the container data from the copy, so TLM's listeners see an empty
        // after-eat stack and give nothing back.
        ItemStack use = state.trash ? withoutContainer(state.item) : state.item.copy();
        ItemStack result = use.finishUsingItem(maid.level(), maid);
        boolean consumed = false;
        if (state.trash) {
            // 1.7.0: last-resort use of the tagged stack. The effect above is applied; nothing is
            // consumed, TLM gives no container (see withoutContainer) and the slot copy stays.
        } else {
            if (MaidPotion.form(use) == MaidPotion.Form.DRINK
                    && MaidBehaviorConfig.POTION_CONSUME_DRINK.get()
                    && result.getItem() == use.getItem()) {
                // 1.6.0: reuse TLM's drink rule (1 potion -> 1 glass bottle).
                result = MaidPotion.consumeDrink(maid, result, use.getUseDuration(maid));
            }

            // 1.6.1: `use` is mutated by finishUsingItem. A result that is not the used stack means
            // the item was consumed: keep the slot copy as tagged trash instead of extracting it.
            // The consume_drink = false fallback (result == used stack) keeps "no deduction".
            consumed = result.isEmpty()
                    || !ItemStack.isSameItemSameComponents(result, state.item);
            ExtraHandHandler handler = handler(maid);
            if (consumed) {
                ItemStack stored = handler.getStackInSlot(0);
                if (!stored.isEmpty()) {
                    handler.setStackInSlot(0, ExtraHandHandler.markUsed(stored));
                }
            } else {
                handler.extractItem(0, 1, false);
            }
            if (!result.isEmpty()) {
                BorrowReturnState.insertOrDrop(maid, result);
            }
        }
        BorrowReturnState.clear(maid);

        // Log the completion before clear() removes the lock.
        MealLockState.end(maid);
        writeIdle(maid);
        ACTIVE_STATES.remove(maid.getUUID());
        HealMealState.clear(maid);
        log(maid, "finish item=" + state.item.getItem()
                + (state.trash ? " trash" : consumed ? " consumed" : " kept"));
    }

    /**
     * 1.7.1: a copy of {@code stack} whose food carries no container ({@code usingConvertsTo}
     * emptied). {@code EntityMaid#eat} then posts {@code MaidAfterEatEvent} with an empty after-eat
     * stack, so TLM's {@code ConvertFoodEatenEvent} / {@code RemainFoodEatenEvent} give nothing
     * back; nutrition, effects and eat time are kept as-is.
     */
    private static ItemStack withoutContainer(ItemStack stack) {
        ItemStack copy = stack.copy();
        FoodProperties food = copy.get(DataComponents.FOOD);
        if (food != null && food.usingConvertsTo().isPresent()) {
            copy.set(DataComponents.FOOD, new FoodProperties(
                    food.nutrition(), food.saturation(), food.canAlwaysEat(), food.eatSeconds(),
                    Optional.empty(), food.effects()));
        }
        return copy;
    }

    private static void writeIdle(EntityMaid maid) {
        maid.getEntityData().set(ACTIVE, false);
        maid.getEntityData().set(THROWING, false);
        maid.getEntityData().set(ITEM, ItemStack.EMPTY);
        maid.getEntityData().set(REMAINING, 0);
        setUseItem(maid, ItemStack.EMPTY);
        setUseItemRemaining(maid, 0);
        setUsingFlags(maid, false);
    }

    private static void setUseItem(EntityMaid maid, ItemStack stack) {
        ((LivingEntityAccessor) maid).tlmMaidBehavior$setUseItem(stack);
    }

    private static void setUseItemRemaining(EntityMaid maid, int ticks) {
        ((LivingEntityAccessor) maid).tlmMaidBehavior$setUseItemRemaining(ticks);
    }

    private static void setUsingFlags(EntityMaid maid, boolean using) {
        ((LivingEntityAccessor) maid).tlmMaidBehavior$setLivingEntityFlag(1, using);
        ((LivingEntityAccessor) maid).tlmMaidBehavior$setLivingEntityFlag(2, using);
    }

    private static void log(EntityMaid maid, String message) {
        if (!MaidBehaviorConfig.MEAL_EXTRA_HAND_LOG.get()) {
            return;
        }
        MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] extra-hand {}: maid={} tick={}",
                message, shortId(maid), maid.tickCount);
    }

    private static String shortId(EntityMaid maid) {
        return maid.getUUID().toString().substring(0, 8);
    }

    private static final class State {
        private final ItemStack item;
        private final boolean trash;
        private int remaining;

        private State(ItemStack item, int remaining, boolean trash) {
            this.item = item;
            this.remaining = remaining;
            this.trash = trash;
        }
    }
}
