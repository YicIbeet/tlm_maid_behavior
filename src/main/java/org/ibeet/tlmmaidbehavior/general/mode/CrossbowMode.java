package org.ibeet.tlmmaidbehavior.general.mode;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FireworkRocketItem;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.AmmoCache;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.MaidModePositionTask;
import org.ibeet.tlmmaidbehavior.general.ShieldAwareCrossbowAttack;
import org.ibeet.tlmmaidbehavior.general.WeaponMode;

public final class CrossbowMode implements WeaponMode {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "mode/crossbow");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public boolean matches(EntityMaid maid) {
        if (!(maid.getMainHandItem().getItem() instanceof CrossbowItem)) {
            return false;
        }
        return maid.getOffhandItem().getItem() instanceof FireworkRocketItem
                || MaidBehaviorConfig.hiddenAmmo()
                || AmmoCache.hasArrow(maid);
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
        return List.of(new ShieldAwareCrossbowAttack());
    }
}
