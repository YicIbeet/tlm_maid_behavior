package org.ibeet.tlmmaidbehavior.task;

import com.github.tartaricacid.touhoulittlemaid.api.task.IRangedAttackTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskAttack;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import org.ibeet.tlmmaidbehavior.general.CombatRetreatBehavior;

/**
 * Shared shell for the two combat tasks (1.10.1).
 *
 * <p>Both tasks use the same brain layout: the retreat at priority 0 (walking only) and the
 * dispatcher at priority 4, also on the ride variant; both disable random walk. What differs stays
 * in the subclasses: UID, icon, dispatch type, the two config switches and the action summary.
 */
public abstract class AbstractCombatTask extends TaskAttack
        implements IRangedAttackTask, ICombatTask {
    /** Creates (or reuses) the dispatcher for this maid. */
    protected abstract BehaviorControl<? super EntityMaid> dispatch(EntityMaid maid, boolean ride);

    protected abstract boolean allowEating();

    protected abstract boolean allowPanic();

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createBrainTasks(EntityMaid maid) {
        return combatBrain(maid, false);
    }

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createRideBrainTasks(EntityMaid maid) {
        return combatBrain(maid, true);
    }

    private List<Pair<Integer, BehaviorControl<? super EntityMaid>>> combatBrain(
            EntityMaid maid, boolean ride) {
        List<Pair<Integer, BehaviorControl<? super EntityMaid>>> behaviors = new ArrayList<>();
        if (!ride) {
            // 1.3.1: priority 0, so the retreat can gate the dispatch before it scans / attacks.
            behaviors.add(Pair.of(0, new CombatRetreatBehavior()));
        }
        behaviors.add(Pair.of(4, dispatch(maid, ride)));
        return behaviors;
    }

    @Override
    public boolean enableEating(EntityMaid maid) {
        return allowEating();
    }

    @Override
    public boolean enablePanic(EntityMaid maid) {
        return allowPanic();
    }

    @Override
    public boolean enableLookAndRandomWalk(EntityMaid maid) {
        return false;
    }
}
