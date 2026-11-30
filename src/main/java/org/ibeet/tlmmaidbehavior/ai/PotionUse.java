package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.CombatRetreatState;
import org.ibeet.tlmmaidbehavior.general.MaidFriendly;
import org.ibeet.tlmmaidbehavior.inventory.ExtraHandHandler;
import org.ibeet.tlmmaidbehavior.task.ICombatTask;

/**
 * 1.5.0: General Combat potion driver.
 *
 * <p>Two independent chains:
 * <ul>
 *   <li><b>Self</b>: only inside a combat retreat, once {@code CombatRetreatState.canEat} is true
 *       (safe distance, {@code eat = true}). A usable heal meal always wins; only when there is no
 *       meal is a potion used (drink, or splash / lingering thrown at the maid's feet). No retreat
 *       means no self potion at all.</li>
 *   <li><b>Friendly assist</b>: a friendly below half health within 32 blocks is approached with
 *       {@link PotionAssistBehavior}; at 4 blocks a splash / lingering potion is thrown. Enemies are
 *       deliberately ignored (healing priority). Self retreat wins over assist.</li>
 * </ul>
 *
 * <p>1.5.0 did not consume potions. 1.6.0 consumes them: the drink path reuses TLM's
 * {@code PotionItemUse} (1 potion -> 1 glass bottle) and this class drops the thrown stack after
 * {@code extract()}. 1.6.1 keeps the spent stack in the extra hand as tagged trash (the next fill /
 * death / load deletes it); an interrupted use still goes back to the backpack untouched.
 *
 * <p>1.6.2: the trash is settled only at the fill point ({@link #use}), not on every tick. The old
 * per-tick {@code settleSlot} in {@link #tick} deleted the tagged stack one tick after
 * {@code finish}, so the trash never reached the next use.
 *
 * <p>1.7.0: potions are looked up in the main hand, the off hand and then the backpack ({@link
 * MaidPotion#findSelfPotion}); hands are only a source, the use still runs through the extra hand.
 * When nothing is found the tagged trash in the extra hand is used as the last resort (drink,
 * splash or lingering), without consuming it and without a bottle. A consumed throw also leaves
 * the spent stack as tagged trash, so the throwable form becomes reachable.
 */
public final class PotionUse {
    private static final int ASSIST_SCAN_INTERVAL = 5;
    /** 1.8.1: do not spam {@code trash-skip-regen} while the regeneration is still running. */
    private static final int TRASH_SKIP_LOG_INTERVAL = 200;
    private static final Map<UUID, Long> LAST_USE = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<UUID, Long>> LAST_FRIEND = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_TRASH_SKIP = new ConcurrentHashMap<>();

    private PotionUse() {
    }

    public static void tick(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide() || maid.isRemoved() || maid.isDeadOrDying()) {
            return;
        }
        if (!(maid.getTask() instanceof ICombatTask)) {
            PotionAssistState.stop(maid);
            return;
        }
        if (!MaidBehaviorConfig.POTION_ENABLED.get()
                || maid.isPassenger()
                || maid.isMaidInSittingPose()) {
            PotionAssistState.stop(maid);
            return;
        }
        if (maid.isUsingItem() || ExtraHandState.isActive(maid)) {
            if (PotionAssistState.isActive(maid) && MaidFood.isFood(maid, maid.getUseItem())) {
                PotionAssistState.stop(maid);
            }
            return;
        }
        // 1.6.2: no settle here. A leftover must still not be overwritten by a new potion, but the
        // only place that writes the slot is use(), so that is where it is settled. Doing it every
        // tick deleted the tagged trash one tick after finish, long before the next use.
        long now = maid.level().getGameTime();
        Long until = LAST_USE.get(maid.getUUID());
        if (until != null && now < until) {
            return;
        }
        if (CombatRetreatState.isActive(maid)) {
            PotionAssistState.stop(maid);
        }
        if (trySelf(maid, now)) {
            return;
        }
        tryAssist(maid, now);
    }

    public static void clear(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        LAST_USE.remove(maid.getUUID());
        LAST_FRIEND.remove(maid.getUUID());
        LAST_TRASH_SKIP.remove(maid.getUUID());
        PotionAssistState.stop(maid);
    }

    private static boolean trySelf(EntityMaid maid, long now) {
        if (!MaidBehaviorConfig.POTION_SELF_ENABLED.get()) {
            return false;
        }
        if (!CombatRetreatState.isActive(maid) || !CombatRetreatState.canEat(maid)) {
            return false;
        }
        if (maid.getHealth() > maid.getMaxHealth()
                * MaidBehaviorConfig.POTION_HEALTH.get().floatValue()) {
            return false;
        }
        // TLM heal meal always wins; only "no usable meal" falls through to potions.
        if (MaidPotion.hasUsableHealMeal(maid)) {
            log(maid, "self-skip meal");
            return false;
        }
        MaidPotion.Found found = MaidPotion.findSelfPotion(maid,
                MaidBehaviorConfig.POTION_ALLOW_LINGERING.get());
        if (found == null) {
            // 1.7.0: nothing usable anywhere -> last resort (drink / splash / lingering trash).
            return useTrash(maid, trashPotion(maid), maid, now);
        }
        return use(maid, found, maid, now);
    }

    private static boolean tryAssist(EntityMaid maid, long now) {
        if (!MaidBehaviorConfig.POTION_FRIENDLY_ENABLED.get()
                || CombatRetreatState.isActive(maid)) {
            return false;
        }
        if (PotionAssistState.isActive(maid)) {
            return tickAssist(maid, now);
        }
        if (maid.tickCount % ASSIST_SCAN_INTERVAL != 0) {
            return false;
        }
        LivingEntity target = findFriend(maid);
        if (target == null) {
            return false;
        }
        return startOrThrow(maid, target, now);
    }

    private static boolean tickAssist(EntityMaid maid, long now) {
        LivingEntity target = PotionAssistState.target(maid);
        if (target == null || !target.isAlive() || target.isSpectator()
                || !MaidFriendly.isFriendly(maid, target)) {
            PotionAssistState.stop(maid);
            return true;
        }
        long start = PotionAssistState.startTick(maid);
        if (now - start > MaidBehaviorConfig.POTION_ASSIST_TIMEOUT_TICKS.get()) {
            log(maid, "assist-timeout");
            PotionAssistState.stop(maid);
            return true;
        }
        if (target.getHealth() > target.getMaxHealth()
                * MaidBehaviorConfig.POTION_HEALTH.get().floatValue()) {
            PotionAssistState.stop(maid);
            return true;
        }
        double useRange = MaidBehaviorConfig.POTION_ASSIST_USE_RANGE.get();
        if (maid.distanceToSqr(target) <= useRange * useRange && maid.hasLineOfSight(target)) {
            ThrowPlan plan = throwPlan(maid, target);
            if (plan != null) {
                if (plan.trashOnly()) {
                    useTrash(maid, plan.trash(), target, now);
                } else {
                    use(maid, plan.potion(), target, now);
                }
            }
            PotionAssistState.stop(maid);
            return true;
        }
        return true; // PotionAssistBehavior keeps walking
    }

    private static boolean startOrThrow(EntityMaid maid, LivingEntity target, long now) {
        double useRange = MaidBehaviorConfig.POTION_ASSIST_USE_RANGE.get();
        if (maid.distanceToSqr(target) <= useRange * useRange && maid.hasLineOfSight(target)) {
            ThrowPlan plan = throwPlan(maid, target);
            if (plan == null) {
                return false;
            }
            if (plan.trashOnly()) {
                return useTrash(maid, plan.trash(), target, now);
            }
            return use(maid, plan.potion(), target, now);
        }
        PotionAssistState.start(maid, target);
        log(maid, "assist-start target=" + target.getId());
        return true;
    }

    private static boolean use(EntityMaid maid, MaidPotion.Found found, LivingEntity target,
                               long now) {
        ItemStack potion = extract(maid, found);
        if (potion.isEmpty()) {
            return false;
        }
        // 1.6.2: this is the only place that writes the extra-hand slot, so the previous leftover
        // is settled here — a tagged (used) stack is deleted, an unused one goes back to the
        // backpack. Placed after extract() so a refunded leftover cannot shift found.slot().
        ExtraHandState.settleSlot(maid, "stale");
        if (found.form() == MaidPotion.Form.DRINK) {
            // 1.6.1: strip any stray used marker so the fresh drink starts as an unused stack.
            ItemStack drink = ExtraHandHandler.clearUsed(potion);
            ExtraHandState.handler(maid).setStackInSlot(0, drink);
            ExtraHandState.begin(maid, drink);
            LAST_USE.put(maid.getUUID(), now + 32
                    + MaidBehaviorConfig.POTION_COOLDOWN_TICKS.get());
            log(maid, "self-drink " + drink.getItem()
                    + " effects=" + MaidPotion.effectSummary(found.matched()));
            return true;
        }
        throwPotion(maid, potion, target, false);
        LAST_USE.put(maid.getUUID(), now + MaidBehaviorConfig.POTION_COOLDOWN_TICKS.get());
        if (target != maid) {
            markFriendUsed(maid, target, now);
            log(maid, "assist-throw target=" + target.getId() + " item=" + potion.getItem()
                    + " effects=" + MaidPotion.effectSummary(found.matched()));
        } else {
            log(maid, "self-throw " + potion.getItem()
                    + " effects=" + MaidPotion.effectSummary(found.matched()));
        }
        return true;
    }

    private static void throwPotion(EntityMaid maid, ItemStack potion, LivingEntity target,
                                    boolean trash) {
        ThrownPotion thrown = new ThrownPotion(maid.level(), maid);
        thrown.setItem(potion.copy());
        if (target == maid) {
            thrown.shoot(0.0, -1.0, 0.0, 1.0F, 0.0F);
        } else {
            double dx = target.getX() - maid.getX();
            // 1.5.5: aim at the lowest point of the hitbox (feet), keeping the 0.1 gravity lift.
            double dy = target.getBoundingBox().minY - (maid.getEyeY() - 0.1);
            double dz = target.getZ() - maid.getZ();
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            // 1.5.3: speed 1.0 / no spread; lower the old 0.2 lift to 0.1 so the faster
            // projectile still lands near the target's body instead of passing above it.
            thrown.shoot(dx, dy + horizontal * 0.1, dz, 1.0F, 0.0F);
        }
        if (!maid.isSilent()) {
            maid.level().playSound(null, maid.getX(), maid.getY(), maid.getZ(),
                    SoundEvents.SPLASH_POTION_THROW, SoundSource.NEUTRAL,
                    0.5F, 0.4F / (maid.getRandom().nextFloat() * 0.4F + 0.8F));
        }
        maid.level().addFreshEntity(thrown);
        // 1.5.1: dedicated off-hand potion throw animation (`swing_offhand:throwable_potion`).
        // The swing is delayed by one tick in ExtraHandState so the synced THROWING flag reaches
        // the client before the swing condition is evaluated.
        ExtraHandState.beginThrow(maid, potion);

        if (trash) {
            // 1.7.0: last-resort throw of the tagged stack. Nothing is consumed and no new trash
            // is produced (that would let the trash copy itself).
            return;
        }
        if (!MaidBehaviorConfig.POTION_CONSUME_THROW.get()) {
            // 1.5.x: no consumption. Return the potion after the cosmetic throw.
            ExtraHandHandler handler = ExtraHandState.handler(maid);
            handler.setStackInSlot(0, potion.copy());
            ItemStack back = handler.getStackInSlot(0);
            handler.setStackInSlot(0, ItemStack.EMPTY);
            if (!back.isEmpty()) {
                BorrowReturnState.insertOrDrop(maid, back);
            }
            return;
        }
        // 1.6.0: consume_throw = true. The potion was already extracted from the hand / backpack
        // by extract(); the throw is the consumption. Splash / lingering give no bottle.
        // 1.7.0: keep the spent stack as tagged trash, so the throwable form can be used again as a
        // last resort and the next real potion use settles (= deletes) it.
        ExtraHandState.handler(maid).setStackInSlot(0, ExtraHandHandler.markUsed(potion.copy()));
    }

    private static ItemStack extract(EntityMaid maid, MaidPotion.Found found) {
        if (found.hand() != null) {
            // 1.7.0: hands are only a source; take exactly one and leave the rest in the hand.
            ItemStack inHand = maid.getItemInHand(found.hand());
            if (inHand.isEmpty() || !ItemStack.isSameItemSameComponents(inHand, found.stack())) {
                return ItemStack.EMPTY;
            }
            int left = inHand.getCount() - 1;
            ItemStack one = inHand.copyWithCount(1);
            maid.setItemInHand(found.hand(),
                    left <= 0 ? ItemStack.EMPTY : inHand.copyWithCount(left));
            return one;
        }
        CombinedInvWrapper backpack = maid.getAvailableBackpackInv();
        if (found.slot() < 0 || found.slot() >= backpack.getSlots()) {
            return ItemStack.EMPTY;
        }
        ItemStack current = backpack.getStackInSlot(found.slot());
        if (current.isEmpty() || !ItemStack.isSameItemSameComponents(current, found.stack())) {
            return ItemStack.EMPTY;
        }
        return backpack.extractItem(found.slot(), 1, false);
    }

    /**
     * 1.7.0: the tagged potion left in the extra hand, or {@link ItemStack#EMPTY} when the fallback
     * is off / the stack is not a usable potion.
     */
    private static ItemStack trashPotion(EntityMaid maid) {
        if (!MaidBehaviorConfig.MEAL_TRASH_FALLBACK.get()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = ExtraHandState.handler(maid).getStackInSlot(0);
        if (stack.isEmpty() || !ExtraHandHandler.isUsed(stack) || !MaidPotion.isAllowed(stack)) {
            return ItemStack.EMPTY;
        }
        return stack;
    }

    /**
     * 1.8.2: the single "what can be thrown at this target" resolver, shared by {@link #findFriend}
     * and the assist throw path. A real throwable potion wins; otherwise a tagged throwable trash
     * is the last resort. Returns {@code null} when nothing is usable for this target (drinkable
     * trash cannot be thrown, a regeneration trash is skipped while the target still has it, and
     * heal trash is skipped for undead targets).
     */
    private static ThrowPlan throwPlan(EntityMaid maid, LivingEntity target) {
        MaidPotion.Found found = MaidPotion.findThrowable(maid, target,
                MaidBehaviorConfig.POTION_ALLOW_LINGERING.get());
        if (found != null) {
            return new ThrowPlan(found, ItemStack.EMPTY);
        }
        ItemStack trash = trashPotion(maid);
        if (trash.isEmpty() || MaidPotion.form(trash) == MaidPotion.Form.DRINK) {
            return null;
        }
        if (MaidPotion.isRegenerationWasted(target, trash)
                || isHealingTrashHarmful(target, trash)) {
            return null;
        }
        return new ThrowPlan(null, trash);
    }

    /** 1.8.2: a resolved throw — exactly one of {@code potion} / {@code trash} is set. */
    private record ThrowPlan(MaidPotion.Found potion, ItemStack trash) {
        private boolean trashOnly() {
            return this.potion == null;
        }
    }

    /** 1.8.2: true when throwing this trash at the target would hurt it (HEALING vs undead). */
    private static boolean isHealingTrashHarmful(LivingEntity target, ItemStack trash) {
        return target.isInvertedHealAndHarm()
                && MaidPotion.kind(trash) == MaidPotion.Kind.HEALING;
    }

    /**
     * 1.7.0 last resort: use the tagged stack without consuming it. Drinkable trash is drunk, the
     * throwable forms are thrown; the slot copy stays exactly as it is.
     *
     * <p>1.8.1: a REGENERATION trash is skipped while the target still has all of its matched
     * effects (1.8.0 applied the "already active" rule only to the real potion scan). The trash
     * stays in the slot for later; nothing is consumed either way.
     */
    private static boolean useTrash(EntityMaid maid, ItemStack trash, LivingEntity target,
                                    long now) {
        MaidPotion.Form form = MaidPotion.form(trash);
        if (form == null) {
            return false;
        }
        if (MaidPotion.isRegenerationWasted(target, trash)) {
            Long last = LAST_TRASH_SKIP.get(maid.getUUID());
            if (last == null || now - last >= TRASH_SKIP_LOG_INTERVAL) {
                LAST_TRASH_SKIP.put(maid.getUUID(), now);
                log(maid, "trash-skip-regen form="
                        + (form == MaidPotion.Form.DRINK ? "drink" : "throw")
                        + " item=" + trash.getItem()
                        + " effects=" + MaidPotion.effectSummary(trash));
            }
            return false;
        }
        if (form == MaidPotion.Form.DRINK) {
            ExtraHandState.begin(maid, trash, true);
            LAST_USE.put(maid.getUUID(), now + 32
                    + MaidBehaviorConfig.POTION_COOLDOWN_TICKS.get());
            log(maid, "trash-use form=drink item=" + trash.getItem()
                    + " effects=" + MaidPotion.effectSummary(trash));
            return true;
        }
        throwPotion(maid, trash.copy(), target, true);
        LAST_USE.put(maid.getUUID(), now + MaidBehaviorConfig.POTION_COOLDOWN_TICKS.get());
        if (target != maid) {
            markFriendUsed(maid, target, now);
            log(maid, "trash-use form=throw target=" + target.getId()
                    + " item=" + trash.getItem()
                    + " effects=" + MaidPotion.effectSummary(trash));
        } else {
            log(maid, "trash-use form=throw item=" + trash.getItem()
                    + " effects=" + MaidPotion.effectSummary(trash));
        }
        return true;
    }

    private static LivingEntity findFriend(EntityMaid maid) {
        double range = MaidBehaviorConfig.POTION_ASSIST_SEARCH_RANGE.get();
        AABB box = maid.getBoundingBox().inflate(range);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : maid.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (candidate == maid || !candidate.isAlive() || candidate.isSpectator()) {
                continue;
            }
            if (!MaidFriendly.isFriendly(maid, candidate)) {
                continue;
            }
            if (candidate.getHealth() > candidate.getMaxHealth()
                    * MaidBehaviorConfig.POTION_HEALTH.get().floatValue()) {
                continue;
            }
            // 1.8.2: the same resolver the throw path uses; a throwable trash is a valid last
            // resort, so the scan no longer requires a real potion to select a friend.
            if (throwPlan(maid, candidate) == null) {
                continue;
            }
            if (isFriendCoolingDown(maid, candidate)) {
                continue;
            }
            double healthFraction = candidate.getHealth() / candidate.getMaxHealth();
            double score = (candidate == maid.getOwner() ? 0.0 : 1.0) * 10.0
                    + healthFraction
                    + maid.distanceToSqr(candidate) * 1.0E-6;
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isFriendCoolingDown(EntityMaid maid, LivingEntity target) {
        Map<UUID, Long> map = LAST_FRIEND.get(maid.getUUID());
        if (map == null) {
            return false;
        }
        Long until = map.get(target.getUUID());
        return until != null && maid.level().getGameTime() < until;
    }

    private static void markFriendUsed(EntityMaid maid, LivingEntity target, long now) {
        LAST_FRIEND.computeIfAbsent(maid.getUUID(), ignored -> new ConcurrentHashMap<>())
                .put(target.getUUID(),
                        now + MaidBehaviorConfig.POTION_FRIENDLY_COOLDOWN_TICKS.get());
    }

    private static void log(EntityMaid maid, String message) {
        if (!MaidBehaviorConfig.POTION_LOG.get()) {
            return;
        }
        MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] potion {}: maid={} tick={}",
                message, maid.getUUID().toString().substring(0, 8), maid.tickCount);
    }
}
