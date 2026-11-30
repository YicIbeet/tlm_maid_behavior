package org.ibeet.tlmmaidbehavior.general.mode;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemHakureiGohei;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.MaidModePositionTask;
import org.ibeet.tlmmaidbehavior.general.ShieldAwareShootTask;
import org.ibeet.tlmmaidbehavior.general.WeaponMode;

public final class DanmakuMode implements WeaponMode {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "mode/danmaku");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public boolean matches(EntityMaid maid) {
        return ItemHakureiGohei.isGohei(maid.getMainHandItem());
    }

    @Override
    public boolean melee() {
        return false;
    }

    @Override
    public BehaviorControl<? super EntityMaid> positionTask(EntityMaid maid) {
        return MaidModePositionTask.ranged(
                (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MIN_RANGE.get(),
                (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MAX_RANGE.get());
    }

    @Override
    public List<BehaviorControl<? super EntityMaid>> attackTasks(EntityMaid maid) {
        return List.of(new ShieldAwareShootTask());
    }
}
