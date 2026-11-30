package org.ibeet.tlmmaidbehavior.ai;

import java.util.List;

import com.github.tartaricacid.touhoulittlemaid.api.entity.ai.IExtraMaidBrain;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.datafixers.util.Pair;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;

/**
 * 1.2.2: registers the chain pickup behaviour as an extra CORE behaviour.
 *
 * <p>Priority 1 deliberately outranks follow (3) and TLM's own pickup (10) in the same activity,
 * so on the tick after a pickup the chain can plant the next walk target before the follow task
 * gets a chance to start (or teleport). The follow task itself is additionally blocked while the
 * chain session is active, because it does not require WALK_TARGET to be absent.
 */
public final class PickupChainBrain implements IExtraMaidBrain {
    public static final int PRIORITY = 1;

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> getCoreBehaviors() {
        return List.of(Pair.of(PRIORITY, new MaidChainPickupTask()));
    }
}
