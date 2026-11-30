package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.ibeet.tlmmaidbehavior.ai.TargetGiveUpMemory;
import org.ibeet.tlmmaidbehavior.general.GeneralTargeting;

/**
 * Smart Combat target predicates.
 *
 * <p>Most validity checks stay in {@link GeneralTargeting}; this class only adds the direction
 * split that General Combat does not use (a mob actively targeting the maid, not merely a stale
 * {@code lastHurtBy}), and the wider "keep this target" rule for the stale cleaner.
 */
public final class SmartCombatTargeting {
    /** How long a "mob targeted / hit the maid" fact counts for priority 1. */
    private static final int SELF_DEFENCE_TTL = 100;

    private SmartCombatTargeting() {
    }

    /**
     * The mob is attacking the maid: its own attack target is her, or it hit her within the TTL.
     * The {@code getTarget()} branch catches a mob that is approaching but has not hit yet.
     */
    public static boolean isAttackingMaid(EntityMaid maid, LivingEntity target) {
        if (target == null) {
            return false;
        }
        if (target instanceof Mob mob && mob.getTarget() == maid) {
            return true;
        }
        return target == maid.getLastHurtByMob()
                && maid.tickCount - maid.getLastHurtByMobTimestamp() <= SELF_DEFENCE_TTL;
    }

    /** Priority 1: attacking the maid, visible, inside the maid-centred combat radius. */
    public static boolean isValidSelfDefence(EntityMaid maid, LivingEntity target) {
        return isAttackingMaid(maid, target) && GeneralTargeting.isValidSelfDefence(maid, target);
    }

    /**
     * Kept-current rule used by the stale cleaner and {@code restoreTarget}. It must be at least as
     * wide as every target the target task can keep, otherwise a 20-block "last hit" target is
     * cleared and re-picked every recheck.
     */
    public static boolean isValidCurrent(EntityMaid maid, LivingEntity target) {
        return GeneralTargeting.isValidCurrent(maid, target)
                || GeneralTargeting.isValidMaidLastHurt(maid, target)
                || isValidSelfDefence(maid, target);
    }

    /** Priority 3: configured special target, same rules as General Combat. */
    public static boolean isValidSpecial(EntityMaid maid, LivingEntity target) {
        return GeneralTargeting.isValidSpecial(maid, target);
    }

    /** Priority 5: owner-anchored assist target (no line of sight). */
    public static boolean isValidOwnerAssist(EntityMaid maid, LivingEntity target) {
        return GeneralTargeting.isValid(maid, target, true, false);
    }

    /** Priority 6: nearest visible valid target. */
    public static boolean isValidNearest(EntityMaid maid, LivingEntity target) {
        return GeneralTargeting.isValid(maid, target, false, true);
    }

    public static boolean isGivenUp(EntityMaid maid, LivingEntity target) {
        return TargetGiveUpMemory.isGivenUp(maid, target);
    }
}
