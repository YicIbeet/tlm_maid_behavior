package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * One shared definition of "trident melee range" for the charge gate, the position behaviour and
 * the melee trigger. All three must use exactly the same number, otherwise the gate can decide
 * "melee" while the position task is still backing off.
 *
 * <p>Melee range = ENTITY_INTERACTION_RANGE (2.0) + favorability bonus (0/1/3/5 -> 2/3/5/7),
 * multiplied by the fixed {@link #FRACTION} (1.3.17: 0.85, the old 0.70 config key is gone).
 */
public final class TridentMeleeRange {
    /** 1.3.17: fixed, non-configurable fraction of the current melee reach. */
    public static final double FRACTION = 0.85;

    private TridentMeleeRange() {
    }

    public static double attackRange(EntityMaid maid) {
        double base = maid.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
        int bonus = maid.getFavorabilityManager().getAttackDistancePlusByPoint(maid.getFavorability());
        return base + bonus;
    }

    public static double enter(EntityMaid maid) {
        return attackRange(maid) * FRACTION;
    }

    public static boolean within(EntityMaid maid, double distance) {
        return distance <= enter(maid);
    }
}
