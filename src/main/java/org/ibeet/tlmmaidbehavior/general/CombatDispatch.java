package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;

/**
 * Common surface of the two combat dispatchers (1.10.1).
 *
 * <p>Only what the shared registry needs: the ride flag (a dispatcher is never reused across
 * riding / walking) and the two event forwards. The lifecycle and the sub-brain stay in each
 * dispatcher.
 */
public interface CombatDispatch {
    boolean isRide();

    void onRangedAttack(EntityMaid maid);

    void onMaidHurt(int now);
}
