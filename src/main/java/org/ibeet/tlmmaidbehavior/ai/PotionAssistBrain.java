package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.api.entity.ai.IExtraMaidBrain;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import org.ibeet.tlmmaidbehavior.general.PotionAssistBehavior;

/**
 * 1.5.0: registers the friendly potion assist movement as a CORE behaviour.
 *
 * <p>1.5.3 priority 2: runs before TLM's follow (3) and the General Combat dispatch (4), so the
 * assist walk target is written first. {@code GeneralCombatDispatch} yields while the assist state
 * is active; otherwise its position task would directly overwrite the navigation with
 * {@code moveTo} on priority 4.
 */
public final class PotionAssistBrain implements IExtraMaidBrain {
    public static final int PRIORITY = 2;

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> getCoreBehaviors() {
        return List.of(Pair.of(PRIORITY, new PotionAssistBehavior()));
    }
}
