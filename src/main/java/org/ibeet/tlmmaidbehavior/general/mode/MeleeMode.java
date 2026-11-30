package org.ibeet.tlmmaidbehavior.general.mode;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidMeleeAttack;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.MaidModePositionTask;
import org.ibeet.tlmmaidbehavior.general.WeaponMode;

public final class MeleeMode implements WeaponMode {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "mode/melee");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public boolean matches(EntityMaid maid) {
        return true;
    }

    @Override
    public boolean melee() {
        return true;
    }

    @Override
    public BehaviorControl<? super EntityMaid> positionTask(EntityMaid maid) {
        return MaidModePositionTask.melee(
                (float) (double) MaidBehaviorConfig.GENERAL_MELEE_STOP_CAP.get(),
                (float) (double) MaidBehaviorConfig.GENERAL_MELEE_BACKOFF_RANGE.get());
    }

    @Override
    public List<BehaviorControl<? super EntityMaid>> attackTasks(EntityMaid maid) {
        return List.of(MaidMeleeAttack.create(20));
    }
}
