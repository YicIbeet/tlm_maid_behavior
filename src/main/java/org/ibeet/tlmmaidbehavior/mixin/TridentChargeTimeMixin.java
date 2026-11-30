package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidTridentTargetTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.LivingEntity;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.3.14: TLM charges a trident for 30 ticks before {@code performRangedAttack}. Replace that one
 * constant with the configured charge length (default 15 ticks / 0.75 s). The post-throw cooldown
 * ({@code MAID_TRIDENT_COOLDOWN} / fallback 20) is untouched.
 *
 * <p>Applies to every maid and every trident task because {@code MaidTridentTargetTask} is TLM's
 * shared charge behaviour (our {@code GatedTridentTargetTask} extends it).
 */
@Mixin(MaidTridentTargetTask.class)
public abstract class TridentChargeTimeMixin {
    @ModifyConstant(
            method = "lambda$tick$0",
            constant = @Constant(intValue = 30),
            require = 0,
            remap = false
    )
    private int tlmMaidBehavior$tridentChargeTicks(int original) {
        return MaidBehaviorConfig.TRIDENT_CHARGE_TICKS.get();
    }

    /**
     * 1.3.16 diagnostic: the second {@code stopUsingItem} in the same lambda is the throw; log the
     * actual use ticks right before it. This proves whether the 30 -> configured replacement applied.
     */
    @Inject(
            method = "lambda$tick$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;"
                            + "stopUsingItem()V",
                    ordinal = 1),
            require = 0,
            remap = false
    )
    private void tlmMaidBehavior$tridentChargeLog(EntityMaid maid, LivingEntity target,
                                                   CallbackInfo ci) {
        if (!MaidBehaviorConfig.TRIDENT_DIAG_LOG.get()) {
            return;
        }
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] trident-charge ticks={} configured={} maid={}",
                maid.getTicksUsingItem(), MaidBehaviorConfig.TRIDENT_CHARGE_TICKS.get(),
                maid.getUUID().toString().substring(0, 8));
    }
}
