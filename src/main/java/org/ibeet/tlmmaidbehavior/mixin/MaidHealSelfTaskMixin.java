package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidHealSelfTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import org.ibeet.tlmmaidbehavior.ai.BorrowReturnState;
import org.ibeet.tlmmaidbehavior.ai.ExtraHandMeal;
import org.ibeet.tlmmaidbehavior.ai.HealMealState;
import org.ibeet.tlmmaidbehavior.ai.MealLockState;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.CombatRetreatState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Food borrow/return capture and the uninterruptible meal lock, for the heal meal.
 *
 * <p>1.3.3 fixes two field defects found in the 1.3.2 team run:
 * <ul>
 *   <li>TAIL only matches the <b>last</b> RETURN of a method. TLM's
 *       {@code MaidHealSelfTask#start} returns early right after {@code onMaidEat} on both the
 *       hand and the backpack path, so the lock and the borrow snapshot were never taken. The
 *       injection now uses RETURN, which matches every return.</li>
 *   <li>One eating animation must settle only once. A second {@code start} while the same meal is
 *       still being eaten calls {@code onMaidEat} again (heal again) and resets the 32 tick use
 *       timer, so the gate now refuses to start a meal while any use item is active. How many
 *       meals a retreat may eat after the animation finishes is deliberately not limited.</li>
 * </ul>
 */
@Mixin(value = MaidHealSelfTask.class, priority = 2000)
public abstract class MaidHealSelfTaskMixin {
    /**
     * While a General Combat retreat is active the heal meal is held back until the maid is far
     * enough from the attacker; then the normal 50 +/- 50 tick check is bypassed so the meal can
     * start on the move.
     *
     * <p>The meal is not allowed to start while any use item is active: food would settle
     * {@code onMaidEat} a second time for the same animation, and a non-food item would silently
     * ignore {@code startUsingItem}, leaving the food in the hand (problem 5).
     */
    @Inject(
            method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void maidBehavior$retreatMealGate(ServerLevel level, EntityMaid maid,
                                              CallbackInfoReturnable<Boolean> cir) {
        if (maid.isUsingItem()) {
            MealLockState.logGateSuppressed(maid);
            cir.setReturnValue(false);
            return;
        }
        if (!CombatRetreatState.isActive(maid)) {
            return;
        }
        if (!MaidBehaviorConfig.COMBAT_RETREAT_EAT.get()
                || !maid.getTask().enableEating(maid)) {
            cir.setReturnValue(false);
            return;
        }
        if (!CombatRetreatState.canEat(maid)) {
            cir.setReturnValue(false);
            return;
        }
        if (maid.getHealth() >= maid.getMaxHealth()) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(true);
    }

    /**
     * 1.4.0 extra hand: hands first (TLM keeps the real-hand meal), otherwise one heal meal from
     * the backpack is used through the hidden extra hand. Returning {@code true} cancels TLM's
     * {@code start}, so {@code ExtraHandMeal} performs the RETURN work itself.
     */
    @Inject(
            method = "start(Lnet/minecraft/server/level/ServerLevel;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;J)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void maidBehavior$extraHandStart(ServerLevel level, EntityMaid maid, long gameTime,
                                             CallbackInfo ci) {
        if (ExtraHandMeal.tryStart(level, maid)) {
            ci.cancel();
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
        HealMealState.begin(maid);
    }
}
