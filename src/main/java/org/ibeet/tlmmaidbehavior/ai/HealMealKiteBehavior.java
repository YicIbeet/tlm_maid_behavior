package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.phys.Vec3;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * 1.3.13 CORE behaviour: while a heal meal is being eaten and a target / attacker exists, keep a
 * walk target away from it. Registered at CORE priority 98 — after follow (3), pickup (10), work /
 * idle random walk (20) and General Combat's dispatch (4) — so it owns the final
 * {@code WALK_TARGET} write for that tick.
 *
 * <p>It does not touch the follow task: {@code MaidFollowOwnerTaskMixin} lets the follow task run
 * its {@code checkExtraStartConditions} (which contains TLM's teleport) and only forces the return
 * value to false when {@link HealMealKiteState#isKiting} is true. No target / no attacker means this
 * behaviour never starts and follow / teleport stay exactly TLM's.
 */
public final class HealMealKiteBehavior extends Behavior<EntityMaid> {
    public HealMealKiteBehavior() {
        super(Map.of(
                MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED), 1200);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return HealMealKiteState.isKiting(maid);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return HealMealKiteState.isKiting(maid);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        LivingEntity threat = HealMealKiteState.threat(maid);
        if (threat == null) {
            return;
        }
        setWalkAway(maid, threat);
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid maid, long gameTime) {
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }

    private static void setWalkAway(EntityMaid maid, LivingEntity threat) {
        double distance = MaidBehaviorConfig.MEAL_KITE_DISTANCE.get();
        Vec3 away = maid.position().subtract(threat.position());
        if (away.lengthSqr() < 1.0E-4) {
            away = new Vec3(1.0, 0.0, 0.0);
        }
        Vec3 pos = maid.position().add(away.normalize().scale(distance + 4.0));
        float speed = MaidBehaviorConfig.MEAL_KITE_SPEED.get().floatValue();
        maid.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(pos, speed, 0));
    }
}
