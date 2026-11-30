package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.api.entity.ai.IExtraMaidBrain;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;

/**
 * 1.3.13: registers the heal-meal kiting behaviour as an always-active CORE behaviour.
 *
 * <p>Priority 98 is deliberate: it runs after every movement behaviour (follow 3, pickup 10,
 * idle / work random walk 20, and the General Combat dispatch 4), so its walk target is the final
 * write of the tick. 99 is TLM's schedule / clear-sleep bookkeeping, which does not write a walk
 * target.
 */
public final class HealMealBrain implements IExtraMaidBrain {
    public static final int PRIORITY = 98;

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> getCoreBehaviors() {
        return List.of(Pair.of(PRIORITY, new HealMealKiteBehavior()));
    }
}
