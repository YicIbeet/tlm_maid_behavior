package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.AbstractCombatTargetTask;

/**
 * Smart Combat target manager.
 *
 * <p>Priority:
 * <ol>
 *   <li>attacking the maid;</li>
 *   <li>attacking the owner;</li>
 *   <li>configured special target;</li>
 *   <li>the target the maid last actually damaged (200 ticks / 32 blocks) - same as General
 *       Combat's step 4;</li>
 *   <li>what the owner attacked;</li>
 *   <li>nearest visible threat.</li>
 * </ol>
 *
 * <p>Re-evaluated every {@code [smart_combat].target_recheck_ticks} ticks and written straight into
 * {@code ATTACK_TARGET}. The current target has no separate priority level: it stays only through
 * step 4, i.e. only when the maid recently damaged it (same behaviour as General Combat).
 *
 * <p>1.10.2: the write-back / helper layer lives in {@link AbstractCombatTargetTask}; this class is
 * only the six-step order, the wider self-defence scan and the per-maid recheck phase.
 */
public final class SmartCombatTargetTask extends AbstractCombatTargetTask {
    private boolean phased;

    @Override
    protected String tag() {
        return "smart";
    }

    @Override
    protected boolean debug() {
        return MaidBehaviorConfig.SMART_DEBUG_LOG.get();
    }

    @Override
    protected int nextCooldown(EntityMaid maid) {
        int recheck = Math.max(1, MaidBehaviorConfig.SMART_TARGET_RECHECK_TICKS.get());
        if (this.phased) {
            return recheck;
        }
        // 1.9.3: the first evaluation is immediate; the following ones start at a per-maid
        // phase, so N maids do not all rescan the visible-entity list on the same tick.
        this.phased = true;
        return Math.max(1, Math.floorMod(maid.getId(), recheck));
    }

    @Override
    protected LivingEntity pick(EntityMaid maid, ServerLevel level, LivingEntity current) {
        LivingEntity picked = selfDefence(maid);
        if (picked != null) {
            return picked;
        }
        picked = ownerHurtBy(maid, level, true);
        if (picked != null) {
            return picked;
        }
        picked = nearestSpecial(maid);
        if (picked != null) {
            return picked;
        }
        picked = maidLastHurt(maid, level, true);
        if (picked != null) {
            return picked;
        }
        picked = ownerDealt(maid, level, true);
        if (picked != null) {
            return picked;
        }
        return nearest(maid);
    }

    /** Step 1: a mob whose attack target is the maid, or who hit her within 100 ticks. */
    private LivingEntity selfDefence(EntityMaid maid) {
        LivingEntity last = maid.getLastHurtByMob();
        if (SmartCombatTargeting.isValidSelfDefence(maid, last)) {
            return last;
        }
        return maid.getBrain()
                .getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES)
                .flatMap(list -> list.findClosest(target ->
                        SmartCombatTargeting.isValidSelfDefence(maid, target)))
                .orElse(null);
    }
}
