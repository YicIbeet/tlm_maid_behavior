package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.LivingEntity;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.MealLockState;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.3.2: while a work / heal meal is in progress the maid must finish the eating use duration.
 *
 * <p>{@code LivingEntity#stopUsingItem} is the single choke point used by TLM's shoot / shield /
 * panic tasks, our General Combat tasks and the passive shield tick. Only the maid and only an
 * active {@link MealLockState} are affected; normal completion, death and the player taking the
 * food away are allowed.
 *
 * <p>1.3.5: server side only. The lock table is a JVM-wide static, so a client-side maid (same
 * UUID, unsynchronised use-item state) used to hit this hook and clear the server lock one tick
 * after the meal started (issue 11 in the 1.3.4 run).
 */
@Mixin(LivingEntity.class)
public abstract class MealStopGuardMixin {
    @Inject(method = "stopUsingItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void maidBehavior$guardMealStop(CallbackInfo ci) {
        if (!((Object) this instanceof EntityMaid maid)) {
            return;
        }
        if (maid.level().isClientSide()) {
            return;
        }
        if (!MealLockState.shouldBlockStop(maid)) {
            return;
        }
        if (MaidBehaviorConfig.MEAL_LOCK_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] meal-lock blocked stopUsingItem: maid={} tick={}",
                    maid.getUUID().toString().substring(0, 8), maid.tickCount);
        }
        ci.cancel();
    }
}
