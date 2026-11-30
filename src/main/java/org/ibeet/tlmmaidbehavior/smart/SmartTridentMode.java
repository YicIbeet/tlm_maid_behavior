package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.TridentItem;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.MaidModePositionTask;
import org.ibeet.tlmmaidbehavior.general.WeaponMode;

/**
 * Ranged trident mode for Smart Combat: 8~12 standoff and a water / distance-gated throw.
 *
 * <p>At melee range Smart Combat switches to {@code MeleeMode} instead (a trident can be used as a
 * melee weapon). This mode therefore only has the throw task.
 */
public final class SmartTridentMode implements WeaponMode {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "mode/smart_trident");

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
        return MaidModePositionTask.ranged(
                (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MIN_RANGE.get(),
                (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MAX_RANGE.get());
    }

    @Override
    public List<BehaviorControl<? super EntityMaid>> attackTasks(EntityMaid maid) {
        return List.of(new WaterGatedTridentTargetTask());
    }
}
