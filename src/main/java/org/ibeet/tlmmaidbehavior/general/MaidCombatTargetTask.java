package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * Guard-style target manager (0.9.1 priority).
 *
 * <p>Priority: attacking the maid -&gt; what the owner attacked -&gt; who attacked the owner -&gt;
 * what the maid last attacked -&gt; configured special target -&gt; current target -&gt; nearest
 * visible threat. Re-evaluated every {@code general_combat.target_recheck_ticks} ticks and written
 * straight into {@code ATTACK_TARGET}.
 *
 * <p>This intentionally replaces {@code StartAttacking}: the vanilla behaviour only calls its
 * finder while {@code ATTACK_TARGET} is absent, so owner assist could never override an existing
 * target. Writing the memory here is the guard-like equivalent.
 *
 * <p>1.10.2: the write-back / helper layer lives in {@link AbstractCombatTargetTask}; this class is
 * only the seven-step order.
 */
public final class MaidCombatTargetTask extends AbstractCombatTargetTask {
    @Override
    protected String tag() {
        return "general";
    }

    @Override
    protected boolean debug() {
        return MaidBehaviorConfig.DEBUG_TARGET_LOG.get();
    }

    @Override
    protected int nextCooldown(EntityMaid maid) {
        return MaidBehaviorConfig.GENERAL_TARGET_RECHECK_TICKS.get();
    }

    @Override
    protected LivingEntity pick(EntityMaid maid, ServerLevel level, LivingEntity current) {
        LivingEntity picked = selfDefence(maid);
        if (picked != null) {
            return picked;
        }
        picked = ownerDealt(maid, level, false);
        if (picked != null) {
            return picked;
        }
        picked = ownerHurtBy(maid, level, false);
        if (picked != null) {
            return picked;
        }
        picked = maidLastHurt(maid, level, false);
        if (picked != null) {
            return picked;
        }
        picked = nearestSpecial(maid);
        if (picked != null) {
            return picked;
        }
        if (GeneralTargeting.isValidCurrent(maid, current)) {
            return current;
        }
        return nearest(maid);
    }

    /** Step 1: the mob that hit the maid. Maid-anchored, needs sight, ignores the home restriction. */
    private LivingEntity selfDefence(EntityMaid maid) {
        LivingEntity attacker = maid.getLastHurtByMob();
        return GeneralTargeting.isValidSelfDefence(maid, attacker) ? attacker : null;
    }
}
