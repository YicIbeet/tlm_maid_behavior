package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.LivingEntity;
import org.ibeet.tlmmaidbehavior.ai.ExtraHandState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.4.0: the vanilla use-item update would overwrite {@code useItem} with the real off-hand stack
 * every tick. While the extra hand is active, skip it.
 *
 * <p>On the server {@code ExtraHandState#tick} drives the countdown from the maid tick event; on
 * the client {@link ExtraHandState#clientSync} mirrors the synced item / remaining into the vanilla
 * fields so the off-hand animation and food particles still run.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityUpdatingUsingItemMixin {
    @Inject(method = "updatingUsingItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void tlmMaidBehavior$skipExtraHandUse(CallbackInfo ci) {
        if (!((Object) this instanceof EntityMaid maid)) {
            return;
        }
        if (!ExtraHandState.isActive(maid)) {
            return;
        }
        if (maid.level().isClientSide()) {
            ExtraHandState.clientSync(maid);
            ExtraHandState.clientTick(maid);
        }
        ci.cancel();
    }
}
