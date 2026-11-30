package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.CrossbowItem;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.mode.TridentMode;

/**
 * Guard-style shield gate for General Combat (0.9.1 rules).
 *
 * <p>Shield decision is still driven by the current {@code ATTACK_TARGET} only:
 * <ul>
 *   <li>normal target within 2.0 blocks;</li>
 *   <li>configured special target (creeper / ravager by default) within 8 blocks;</li>
 *   <li>configured ranged target (skeleton / pillager by default) between 5 and 8 blocks;</li>
 *   <li>no target: lower.</li>
 * </ul>
 *
 * <p>1.3.8: in a ranged mode, a special target within 8 blocks that is <b>not</b> attacking this
 * maid holds the weapon window open, so the shield stays down and the bow / crossbow can fire
 * freely. Once it targets her again the normal rule applies (shield first, then the patience
 * window). Melee mode is unaffected and keeps raising the shield at 8 blocks.
 *
 * <p>0.9.3: a special target within 2.0 blocks may raise the shield even while a ranged weapon is
 * being charged; the charge is interrupted. This only applies to the current {@code ATTACK_TARGET}.
 *
 *
 * <p>There is no cooldown. While a ranged weapon is held, the shield only stays up until the
 * "weapon patience" window opens ({@link ShieldState#shouldYieldToWeapon}); then the shield is
 * lowered so the bow / crossbow / trident / gohei can fire. After firing the shield may raise
 * again. Melee never needs the window.
 */
public final class MaidGuardShieldTask extends Behavior<EntityMaid> {
    private static final double NORMAL_RANGE = 2.0;
    private static final double SPECIAL_RANGE = 8.0;
    private static final double RANGED_MIN = 5.0;
    private static final double RANGED_MAX = 8.0;

    private final ShieldState state;
    private final WeaponMode mode;

    public MaidGuardShieldTask(ShieldState state, WeaponMode mode) {
        super(Map.of(
                MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED), 1200);
        this.state = state;
        this.mode = mode;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        this.state.setForcedWindow(shouldForceWeaponWindow(maid));
        if (this.state.windowOpen(maid.tickCount)) {
            return false;
        }
        if (!maid.canUseShield()) {
            return false;
        }
        boolean emergency = isEmergencySpecial(maid);
        if (maid.isUsingItem() && !maid.isBlocking()) {
            if (!emergency || !isRangedCharge(maid)) {
                return false; // do not steal a bow draw / food / potion
            }
        }
        if (CrossbowItem.isCharged(maid.getMainHandItem()) && !emergency) {
            return false;
        }
        return raiseShield(maid);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        int now = maid.tickCount;
        boolean forceWindow = shouldForceWeaponWindow(maid);
        if (maid.isBlocking() && this.state.withinMinHold(now)) {
            forceWindow = false; // minimum hold first: never drop the shield inside it
        }
        this.state.setForcedWindow(forceWindow);
        if (this.state.windowOpen(now)) {
            return false;
        }
        if (maid.isBlocking()) {
            if (!maid.canUseShield()) {
                return false;
            }
            // 0.9.1 trial: once raised, the shield is NOT lowered by distance (no fallback
            // hysteresis). It stays up until the minimum hold has elapsed and the target is gone
            // or a weapon window opens.
            if (this.state.withinMinHold(now)) {
                return true;
            }
            LivingEntity target = maid.getBrain()
                    .getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
            if (target == null || !target.isAlive()) {
                return false;
            }
            if (this.needsWeaponWindow(maid)
                    && this.state.shouldYieldToWeapon(now,
                    MaidBehaviorConfig.SHIELD_WEAPON_WAIT_TICKS.get(),
                    MaidBehaviorConfig.SHIELD_WEAPON_WAIT_PER_HIT.get())) {
                this.state.openWindow(now, MaidBehaviorConfig.SHIELD_WEAPON_WINDOW_TICKS.get());
                return false;
            }
            return true;
        }
        return checkExtraStartConditions(level, maid);
    }

    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
        if (isEmergencySpecial(maid) && isRangedCharge(maid) && !maid.isBlocking()) {
            maid.stopUsingItem();
            maid.setSwingingArms(false);
        }
        maid.startUsingItem(InteractionHand.OFF_HAND);
        this.state.onRaised(maid.tickCount, MaidBehaviorConfig.SHIELD_MIN_HOLD_TICKS.get());
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid maid, long gameTime) {
        if (maid.isBlocking()) {
            maid.stopUsingItem();
        }
        this.state.setForcedWindow(false);
        this.state.onLowered();
    }

    /**
     * Ranged modes need to lower the shield to fire. Trident melee inside 70% of the current melee
     * reach is handled by the melee task, so the shield can stay up there.
     */
    private boolean needsWeaponWindow(EntityMaid maid) {
        if (this.mode.melee()) {
            return false;
        }
        if (this.mode.id().equals(TridentMode.ID)) {
            LivingEntity target = maid.getBrain()
                    .getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
            return target == null || !TridentMeleeRange.within(maid, maid.distanceTo(target));
        }
        return true;
    }

    private boolean raiseShield(EntityMaid maid) {
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (target == null || !target.isAlive()) {
            return false;
        }
        double distance = maid.distanceTo(target);
        // 1.3.7: the 8-block special-target shield does not care who the mob is attacking. The only
        // reason it stays down is that the maid is busy using a ranged weapon (the using-item gate
        // in checkExtraStartConditions above), a charged crossbow, or an open weapon window.
        if (GeneralTargeting.isSpecialTarget(target) && distance <= SPECIAL_RANGE) {
            return true;
        }
        if (GeneralTargeting.isRangedTarget(target)
                && distance >= RANGED_MIN && distance <= RANGED_MAX) {
            return true;
        }
        return distance <= NORMAL_RANGE;
    }

    /**
     * 1.3.8: in a ranged mode, a special target inside 8 blocks that is not attacking this maid
     * holds the weapon window open, so no shield is raised and the bow / crossbow is free to fire.
     * Melee mode never forces the window (it can shield and hit at the same time).
     */
    private boolean shouldForceWeaponWindow(EntityMaid maid) {
        if (this.mode.melee()) {
            return false;
        }
        LivingEntity target = maid.getBrain()
                .getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (target == null || !target.isAlive()) {
            return false;
        }
        if (!GeneralTargeting.isSpecialTarget(target)) {
            return false;
        }
        if (maid.distanceTo(target) > SPECIAL_RANGE) {
            return false;
        }
        return !isTargetingMaid(target, maid);
    }

    /** The mob's own attack target is this maid ({@code mob.getTarget() == maid}). */
    private static boolean isTargetingMaid(LivingEntity target, EntityMaid maid) {
        return target instanceof Mob mob && mob.getTarget() == maid;
    }

    /** 0.9.3: current special target inside the normal shield area (2.0). */
    private boolean isEmergencySpecial(EntityMaid maid) {
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        return target != null
                && target.isAlive()
                && GeneralTargeting.isSpecialTarget(target)
                && maid.distanceTo(target) <= NORMAL_RANGE;
    }

    /** Bow / crossbow / trident / gohei use action; food and potions are not ranged charges. */
    private boolean isRangedCharge(EntityMaid maid) {
        return GeneralAutoEquip.isRangedCharge(maid);
    }
}
