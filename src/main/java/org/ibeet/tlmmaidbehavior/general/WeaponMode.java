package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;

/**
 * One self-contained weapon mode: its own match predicate, movement and attack list.
 *
 * <p>Adding a weapon should mean adding a mode, not editing a central {@code detectMode} switch.
 */
public interface WeaponMode {
    ResourceLocation id();

    boolean matches(EntityMaid maid);

    boolean melee();

    BehaviorControl<? super EntityMaid> positionTask(EntityMaid maid);

    List<BehaviorControl<? super EntityMaid>> attackTasks(EntityMaid maid);
}
