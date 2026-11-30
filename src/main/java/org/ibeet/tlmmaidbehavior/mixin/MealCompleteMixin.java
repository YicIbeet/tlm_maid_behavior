package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import org.ibeet.tlmmaidbehavior.ai.MealLockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the one legitimate {@code stopUsingItem} path: TLM's own
 * {@code EntityMaid#completeUsingItem}. The guard in {@link MealStopGuardMixin} lets this call
 * through and the lock is removed after the vanilla finish / {@code MaidAfterEatEvent} work.
 */
@Mixin(EntityMaid.class)
public abstract class MealCompleteMixin {
    @Inject(method = "completeUsingItem", at = @At("HEAD"), require = 0, remap = false)
    private void maidBehavior$beforeComplete(CallbackInfo ci) {
        MealLockState.markCompleting((EntityMaid) (Object) this);
    }

    @Inject(method = "completeUsingItem", at = @At("TAIL"), require = 0, remap = false)
    private void maidBehavior$afterComplete(CallbackInfo ci) {
        MealLockState.end((EntityMaid) (Object) this);
    }
}
