package org.ibeet.tlmmaidbehavior.ai;

import java.util.List;
import java.util.Map;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.MaidPathFindingBFS;
import com.github.tartaricacid.touhoulittlemaid.init.InitEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

/**
 * 1.2.2 chain pickup behaviour, registered at CORE priority 1 (ahead of follow at 3).
 *
 * <p>One-tick behaviour on purpose: {@link Behavior} keeps a started behaviour running for its
 * duration (TLM's {@code MaidPickupEntitiesTask} uses the default 60 ticks), so a pickup copy that
 * inherits that duration could not restart on the next tick. Duration 1 means "set the next walk
 * target and stop", which is exactly the "retry every tick while the chain window is open" contract.
 * It also calls {@link #doStop} at the end of {@code start}: Brain's start phase runs <em>before</em>
 * its tick/stop phase, so a behaviour that only ends in the tick phase is still RUNNING when the
 * next tick's start phase runs and could only re-fire at T+2.
 *
 * <p>Selection follows TLM's own task: the sensor already sorted {@code VISIBLE_PICKUP_ENTITIES} by
 * maid distance; the first alive, not-in-water, within-restriction and path-reachable entity wins.
 * When nothing qualifies the attempt is reported as an empty attempt (the only thing that may
 * extend the chain window, and only once per pickup).
 */
public final class MaidChainPickupTask extends Behavior<EntityMaid> {
    private static final float SPEED = 0.6F;

    public MaidChainPickupTask() {
        super(Map.of(
                InitEntities.VISIBLE_PICKUP_ENTITIES.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT), 1);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return PickupChainState.isEnabled()
                && maid.isTame()
                && maid.canBrainMoving()
                && maid.isPickup()
                && !maid.isHomeModeEnable()
                && PickupChainState.isWindowOpen(maid)
                && !CombatRadius.shouldSuppressPickup(maid);
    }

    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
        List<Entity> visible = maid.getBrain()
                .getMemory(InitEntities.VISIBLE_PICKUP_ENTITIES.get())
                .orElse(List.of());
        MaidPathFindingBFS pathFinding = null;
        boolean found = false;
        for (Entity entity : visible) {
            if (entity == null || !entity.isAlive() || entity.isInWater()) {
                continue;
            }
            BlockPos pos = entity.blockPosition();
            if (!maid.isWithinRestriction(pos)) {
                continue;
            }
            if (pathFinding == null) {
                pathFinding = new MaidPathFindingBFS(
                        maid.getNavigation().getNodeEvaluator(), level, maid);
            }
            if (!pathFinding.canPathReach(pos)) {
                continue;
            }
            BehaviorUtils.setWalkAndLookTargetMemories(maid, entity, SPEED, 0);
            PickupChainState.onWalkStart(maid, entity, "chain");
            found = true;
            break;
        }
        if (pathFinding != null) {
            pathFinding.finish();
        }
        if (!found) {
            PickupChainState.onEmptyAttempt(maid);
        }
        // Stop immediately: Brain.tick runs its start phase before its tick/stop phase, so a
        // behaviour that only ends in the tick phase is still RUNNING during the next tick's start
        // phase (re-firing at T+2). Stopping here makes the retry possible on the very next tick.
        this.doStop(level, maid, gameTime);
    }
}
