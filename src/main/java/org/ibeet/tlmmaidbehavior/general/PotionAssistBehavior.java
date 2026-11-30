package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import org.ibeet.tlmmaidbehavior.ai.PotionAssistState;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * 1.5.0: walks the maid to the friendly target selected by {@link org.ibeet.tlmmaidbehavior.ai.PotionUse}.
 *
 * <p>1.5.3 CORE priority 2: runs before TLM's follow (3) and the General Combat dispatch (4), so
 * this is the first {@code WALK_TARGET} write of the tick. {@code GeneralCombatDispatch} yields
 * while the assist state is active; otherwise its position task would directly overwrite navigation
 * with {@code moveTo}. The actual throw is handled by {@code PotionUse} when the distance is within
 * 4 blocks.
 */
public final class PotionAssistBehavior extends Behavior<EntityMaid> {
    public PotionAssistBehavior() {
        super(Map.of(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED), 1200);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return PotionAssistState.isActive(maid);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return PotionAssistState.isActive(maid);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        LivingEntity target = PotionAssistState.target(maid);
        if (target == null) {
            return;
        }
        double useRange = MaidBehaviorConfig.POTION_ASSIST_USE_RANGE.get();
        if (maid.distanceToSqr(target) <= useRange * useRange && maid.hasLineOfSight(target)) {
            return; // in range and visible; PotionUse will throw this tick / next tick
        }
        float speed = MaidBehaviorConfig.POTION_ASSIST_SPEED.get().floatValue();
        maid.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                new WalkTarget(target.position(), speed, 0));
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid maid, long gameTime) {
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }
}
