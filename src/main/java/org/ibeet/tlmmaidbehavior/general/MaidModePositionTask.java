package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.function.DoubleSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.util.Mth;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * Guard-style standoff / approach for one weapon mode.
 *
 * <p>Melee: walk in until {@code stopRange}, back off below {@code backoffRange}, then stop and
 * look. Ranged: walk in beyond {@code max}, back off below {@code min}, otherwise stop and circle
 * strafe. This replaces TLM's owner-relative ranged approach for General Combat only.
 */
public final class MaidModePositionTask extends Behavior<EntityMaid> {
    private final float minRange;
    private final float maxRange;
    private final float stopRange;
    private final int repathTicks;
    private final float stopCap;
    private final float backoffRange;
    private final boolean melee;
    private final double speed;
    private final boolean tridentMelee;
    private final DoubleSupplier meleeEnter;
    private final boolean chaseWithoutSight;
    private boolean strafeClockwise;
    private int strafeTime = -1;
    private int moveCooldown;
    private boolean chasing;

    public static MaidModePositionTask melee(float stopCap, float backoffRange) {
        return new MaidModePositionTask(backoffRange, stopCap, stopCap, backoffRange, true, 0.6);
    }

    public static MaidModePositionTask ranged(float minRange, float maxRange) {
        return new MaidModePositionTask(minRange, maxRange, minRange, maxRange, false, 0.6);
    }

    /**
     * Smart Combat variant: while the target is not visible, walk toward it instead of stopping /
     * strafing inside the standoff band. The weapon is not changed; this only moves the maid until
     * a line of sight exists again.
     */
    public static MaidModePositionTask rangedNoSight(float minRange, float maxRange) {
        return new MaidModePositionTask(minRange, maxRange, minRange, maxRange, false, 0.6,
                false, () -> 0.0, true);
    }

    /**
     * Trident hybrid: melee positioning while the target is inside the shared 85% melee threshold
     * (1.3.17; the old 70% config key is gone), the 8~12 ranged standoff otherwise. The same
     * threshold is used by the charge gate and the melee trigger (see {@link TridentMeleeRange}).
     */
    public static MaidModePositionTask trident(EntityMaid maid) {
        return new MaidModePositionTask(
                (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MIN_RANGE.get(),
                (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MAX_RANGE.get(),
                (float) (double) MaidBehaviorConfig.GENERAL_MELEE_STOP_CAP.get(),
                (float) (double) MaidBehaviorConfig.GENERAL_MELEE_BACKOFF_RANGE.get(),
                false, 0.6, true, () -> TridentMeleeRange.enter(maid), false);
    }

    private MaidModePositionTask(float minRange, float maxRange, float stopCap, float backoffRange,
                                 boolean melee, double speed) {
        this(minRange, maxRange, stopCap, backoffRange, melee, speed, false, () -> 0.0, false);
    }

    private MaidModePositionTask(float minRange, float maxRange, float stopCap, float backoffRange,
                                 boolean melee, double speed, boolean tridentMelee,
                                 DoubleSupplier meleeEnter, boolean chaseWithoutSight) {
        super(Map.of(
                MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT,
                MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED,
                MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED), 1200);
        this.minRange = minRange;
        this.maxRange = Math.max(maxRange, minRange + 1.0F);
        this.stopRange = Math.max(this.minRange,
                this.maxRange - (float) (double) MaidBehaviorConfig.GENERAL_RANGED_STOP_BUFFER.get());
        this.repathTicks = Math.max(1, MaidBehaviorConfig.GENERAL_RANGED_REPATH_TICKS.get());
        this.stopCap = stopCap;
        this.backoffRange = Math.min(backoffRange, stopCap);
        this.melee = melee;
        this.speed = speed;
        this.tridentMelee = tridentMelee;
        this.meleeEnter = meleeEnter;
        this.chaseWithoutSight = chaseWithoutSight;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return maid.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return checkExtraStartConditions(level, maid);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (target == null) {
            return;
        }
        double distance = maid.distanceTo(target);
        boolean useMelee = this.melee
                || (this.tridentMelee && distance <= this.meleeEnter.getAsDouble());
        if (useMelee) {
            tickMelee(maid, target, distance, gameTime);
        } else {
            tickRanged(maid, target, distance, gameTime);
        }
        BehaviorUtils.lookAtEntity(maid, target);
    }

    /**
     * 1.3.9: report a failed path so {@code MaidGeneralClearStaleTarget} can drop a target the maid
     * cannot reach. The direct {@link #moveTo} calls bypass vanilla's {@code MoveToTargetSink},
     * which used to be the only writer of {@code CANT_REACH_WALK_TARGET_SINCE}; without this a
     * valid-looking but unreachable target kept the follow gate closed forever.
     */
    private void moveToTarget(EntityMaid maid, LivingEntity target, long gameTime) {
        if (!maid.getNavigation().moveTo(target, this.speed)) {
            maid.getBrain().setMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, gameTime);
        } else {
            // 1.3.12: a successful path must not leave an old failure timestamp behind; otherwise
            // MaidGeneralClearStaleTarget clears the current (reachable) target 100 ticks later.
            maid.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        }
    }

    private void tickMelee(EntityMaid maid, LivingEntity target, double distance, long gameTime) {
        // TLM's real melee reach: ENTITY_INTERACTION_RANGE (2.0) + favorability bonus
        // (0/1/3/5 -> 2.0/3.0/5.0/7.0). Stop 0.2 inside it (isWithinMeleeAttackRange is a strict
        // "<"), and optionally cap the visual standoff.
        double attackRange = meleeAttackRange(maid);
        double stopDistance = Math.min(attackRange - 0.2, this.stopCap);
        if (maid.isWithinMeleeAttackRange(target) && distance <= stopDistance) {
            maid.getNavigation().stop();
            // 1.3.12: in position = reachable; drop any stale path-failure timestamp.
            maid.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
            this.moveCooldown = 0;
            this.strafeTime = -1;
            if (distance < this.backoffRange) {
                maid.getMoveControl().strafe(-0.4F, 0.0F);
            } else {
                maid.getMoveControl().strafe(0.0F, 0.0F);
            }
            maid.setYRot(Mth.rotateIfNecessary(maid.getYRot(), maid.yHeadRot, 0.0F));
            return;
        }
        if (--this.moveCooldown <= 0) {
            this.moveCooldown = 5;
            this.moveToTarget(maid, target, gameTime);
        }
        this.strafeTime = -1;
    }

    private static double meleeAttackRange(EntityMaid maid) {
        return TridentMeleeRange.attackRange(maid);
    }

    private void tickRanged(EntityMaid maid, LivingEntity target, double distance, long gameTime) {
        boolean noSightChase = this.chaseWithoutSight && !maid.canSee(target);
        if (noSightChase || distance > this.maxRange) {
            this.chasing = true;
        }
        if (this.chasing && !noSightChase && distance <= this.stopRange) {
            this.chasing = false;
        }
        if (this.chasing) {
            if (--this.moveCooldown <= 0) {
                this.moveCooldown = this.repathTicks;
                this.moveToTarget(maid, target, gameTime);
            }
            this.strafeTime = -1;
            return;
        }
        maid.getNavigation().stop();
        // 1.3.12: in position (not chasing) = reachable; drop any stale path-failure timestamp.
        maid.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        this.moveCooldown = 0;
        if (distance < this.minRange) {
            maid.getMoveControl().strafe(-0.5F, 0.0F);
            this.strafeTime = -1;
            return;
        }
        this.strafeTime++;
        if (this.strafeTime >= 20) {
            if (maid.getRandom().nextFloat() < 0.3F) {
                this.strafeClockwise = !this.strafeClockwise;
            }
            this.strafeTime = 0;
        }
        maid.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.5F : -0.5F);
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid maid, long gameTime) {
        maid.getNavigation().stop();
        this.strafeTime = -1;
        this.moveCooldown = 0;
        this.chasing = false;
    }
}
