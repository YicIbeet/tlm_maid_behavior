package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidWorkMealTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import org.ibeet.tlmmaidbehavior.ai.BorrowReturnState;
import org.ibeet.tlmmaidbehavior.ai.MealLockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Captures the "food was taken out of the backpack" moment of the work meal so leftovers and the
 * previous hand item can be returned after completion or interruption.
 *
 * <p>1.3.2 also starts the uninterruptible meal lock and refuses to start a meal while a non-food
 * use item is still active (the bow / shield case that leaves food in the hand).
 *
 * <p>1.3.3: RETURN injection instead of TAIL (TAIL only matches the last
 * return of the method, and TLM returns early right after {@code onMaidEat}), and one eating
 * animation may only settle once: no new meal starts while a use item is active.
 */
@Mixin(MaidWorkMealTask.class)
public abstract class MaidWorkMealTaskMixin {
    @Inject(
            method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void maidBehavior$gateMealStart(ServerLevel level, EntityMaid maid,
                                            CallbackInfoReturnable<Boolean> cir) {
        if (maid.isUsingItem()) {
            MealLockState.logGateSuppressed(maid);
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "start(Lnet/minecraft/server/level/ServerLevel;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;J)V",
            at = @At("HEAD"),
            require = 0,
            remap = false
    )
    private void maidBehavior$beforeMeal(ServerLevel level, EntityMaid maid, long gameTime,
                                         CallbackInfo ci) {
        BorrowReturnState.snapshot(maid);
    }

    @Inject(
            method = "start(Lnet/minecraft/server/level/ServerLevel;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;J)V",
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private void maidBehavior$afterMeal(ServerLevel level, EntityMaid maid, long gameTime,
                                        CallbackInfo ci) {
        BorrowReturnState.detectHand(maid);
        MealLockState.begin(maid);
    }
}
