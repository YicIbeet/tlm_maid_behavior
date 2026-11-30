package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.TargetGiveUpMemory;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * General-combat stale-target cleaner.
 *
 * <p>The override-layer cleaner was removed in 1.0.0 together with the five task overrides.
 * This is the only stale cleaner now; it uses {@link GeneralTargeting#isValidCurrent}
 * (owner-assist OR combat range) so an owner-assist target 20 blocks away is not cleared
 * and re-picked every tick.
 */
public final class MaidGeneralClearStaleTarget extends Behavior<EntityMaid> {
    private final BiPredicate<EntityMaid, LivingEntity> valid;

    public MaidGeneralClearStaleTarget() {
        this(GeneralTargeting::isValidCurrent);
    }

    /**
     * @param valid target validity used by this cleaner. The no-arg constructor keeps General
     *              Combat's 16-block / owner-assist rule; Smart Combat passes a wider rule so a
     *              recently-hit 32-block target is not cleared every recheck.
     */
    public MaidGeneralClearStaleTarget(BiPredicate<EntityMaid, LivingEntity> valid) {
        super(Map.of(
                MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED,
                MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryStatus.REGISTERED,
                MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED), 1200);
        this.valid = valid;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return maid.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return true;
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        Brain<EntityMaid> brain = maid.getBrain();
        Optional<LivingEntity> target = brain.getMemory(MemoryModuleType.ATTACK_TARGET);
        if (target.isEmpty()) {
            eraseTarget(brain);
            return;
        }
        int staleTicks = MaidBehaviorConfig.STALE_TICKS.get();
        long unreachableSince = brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(gameTime);
        boolean tooLong = gameTime - unreachableSince > staleTicks;
        boolean invalid = !this.valid.test(maid, target.get());
        if (tooLong) {
            // Smart Combat's "last target" step must not immediately re-pick a target that was just
            // dropped as unreachable; General Combat ignores this memory.
            TargetGiveUpMemory.giveUp(maid, target.get(), TargetGiveUpMemory.DEFAULT_TICKS);
        }
        if (tooLong || invalid) {
            if (MaidBehaviorConfig.DEBUG_TARGET_LOG.get()) {
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior] general stale clear: target={} tooLong={} invalid={} dist={}",
                        target.get().getName().getString(), tooLong, invalid,
                        String.format("%.1f", maid.distanceTo(target.get())));
            }
            eraseTarget(brain);
        }
    }

    private static void eraseTarget(Brain<EntityMaid> brain) {
        brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
    }
}
