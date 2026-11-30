package org.ibeet.tlmmaidbehavior.general.mode;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.TridentItem;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.GatedTridentMeleeTask;
import org.ibeet.tlmmaidbehavior.general.GatedTridentTargetTask;
import org.ibeet.tlmmaidbehavior.general.MaidModePositionTask;
import org.ibeet.tlmmaidbehavior.general.WeaponMode;

public final class TridentMode implements WeaponMode {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "mode/trident");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public boolean matches(EntityMaid maid) {
        return maid.getMainHandItem().getItem() instanceof TridentItem;
    }

    @Override
    public boolean melee() {
        return false;
    }

    @Override
    public BehaviorControl<? super EntityMaid> positionTask(EntityMaid maid) {
        return MaidBehaviorConfig.GENERAL_TRIDENT_MELEE.get()
                ? MaidModePositionTask.trident(maid)
                : MaidModePositionTask.ranged(
                        (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MIN_RANGE.get(),
                        (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MAX_RANGE.get());
    }

    @Override
    public List<BehaviorControl<? super EntityMaid>> attackTasks(EntityMaid maid) {
        if (!MaidBehaviorConfig.GENERAL_TRIDENT_MELEE.get()) {
            return List.of(new GatedTridentTargetTask());
        }
        return List.of(
                new GatedTridentMeleeTask(),
                new GatedTridentTargetTask());
    }
}
