package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.api.task.IAttackTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * Follow-gate radius helpers.
 *
 * <p>1.0.0 keeps only the pieces the CORE follow-gate still needs. Task targeting moved to
 * General Combat, so the old range checks used by the five overrides are gone.
 */
public final class CombatRadius {
    /** 1.3.9: how long after a hit the maid still counts as "engaged" for the follow gate. */
    private static final int RECENT_COMBAT_TICKS = 100;

    private CombatRadius() {
    }

    /**
     * True when the maid should ignore the follow task: attack task, work period, and a live
     * target she is actually engaged with. Used by the follow-gate mixin.
     *
     * <p>1.3.9: the target must be an <b>engagement</b> — close to the maid, recently fought, or
     * the entity she is walking to. 1.3.12 removes the old {@code AbandonRule} filter, so a far
     * target that was hit in the last 100 ticks keeps the gate closed instead of handing the maid
     * back to TLM's follow task.
     */
    public static boolean shouldPrioritizeAttackOverFollow(EntityMaid maid) {
        return suppressionReason(maid) != null;
    }

    /**
     * Why (if at all) follow is suppressed right now. Returns {@code near} / {@code recent} /
     * {@code walking}, or {@code null} when follow is allowed. Used by the follow gate and the
     * pickup gate; the string is kept for diagnostics.
     */
    public static String suppressionReason(EntityMaid maid) {
        if (!(maid.getTask() instanceof IAttackTask)) {
            return null;
        }
        if (maid.getScheduleDetail() != Activity.WORK) {
            return null;
        }
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET)
                .filter(t -> t.isAlive() && maid.canAttack(t))
                .orElse(null);
        if (target == null) {
            return null;
        }
        if (maid.distanceTo(target) <= MaidBehaviorConfig.COMBAT_RADIUS.get()) {
            return "near";
        }
        int now = maid.tickCount;
        if (now - maid.getLastHurtMobTimestamp() <= RECENT_COMBAT_TICKS
                || now - maid.getLastHurtByMobTimestamp() <= RECENT_COMBAT_TICKS) {
            return "recent";
        }
        if (maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                .map(walk -> walk.getTarget() instanceof EntityTracker tracker
                        && tracker.getEntity() == target)
                .orElse(false)) {
            return "walking";
        }
        return null;
    }

    /**
     * 1.2.1: true when the follow-mode maid should not start a new pickup walk while fighting.
     *
     * <p>Only the active pickup behaviour ({@code MaidPickupEntitiesTask}) is gated. Contact
     * pickup ({@code EntityMaid#pushEntities}) is deliberately left alone: walking past an item
     * still absorbs it, by user decision. Home mode is excluded — the gate targets follow mode
     * only.
     */
    public static boolean shouldSuppressPickup(EntityMaid maid) {
        return !maid.isHomeModeEnable() && shouldPrioritizeAttackOverFollow(maid);
    }
}
