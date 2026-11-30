package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidFollowOwnerTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.CombatRadius;
import org.ibeet.tlmmaidbehavior.ai.HealMealKiteState;
import org.ibeet.tlmmaidbehavior.ai.HealMealState;
import org.ibeet.tlmmaidbehavior.ai.PickupChainState;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.CombatRetreatState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Combat follow gate: while the maid is fighting (attack task + work period + live target) the
 * vanilla follow task must not start, otherwise she is dragged back at "restrict radius - 2"
 * and teleported at "+4" in the middle of a chase.
 *
 * <p>1.2.0 removes the 1.1.0 pickup yield ({@code NavigationPriority}) and the 1.1.2 follow-start
 * diagnostic: pickup and follow are back to TLM's vanilla arbitration and will be redesigned
 * together with combat.
 *
 * <p>The injection uses {@code require = 0}: a TLM signature change degrades to "gate off"
 * instead of crashing the mod.
 *
 * <p>1.3.12: a combat retreat always suppresses follow / teleport, independent of
 * {@code follow_gate}. This covers the heal-meal phase too (the 1.3.12 team run showed that
 * releasing follow while eating teleported the maid back to the owner mid-retreat); the meal
 * itself is still protected by the meal lock, and the heal-meal behaviour moves to 1.3.13.
 */
@Mixin(MaidFollowOwnerTask.class)
public abstract class MaidFollowOwnerTaskMixin {
    @Unique
    private static boolean maidBehavior$gateLogged;

    @Inject(
            method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void maidBehavior$suppressFollow(ServerLevel level, EntityMaid maid,
                                             CallbackInfoReturnable<Boolean> cir) {
        // 1.3.13: a heal meal must not block TLM's teleport. Let the vanilla method run to its
        // RETURN (teleport lives inside it); the RETURN injection below only suppresses the
        // follow start itself while a target / attacker exists.
        if (HealMealState.isActive(maid)) {
            return;
        }
        // 1.3.12: retreat blocks follow / teleport regardless of the follow_gate switch, for the
        // whole retreat (running and eating).
        if (CombatRetreatState.isActive(maid)) {
            cir.setReturnValue(false);
            return;
        }
        if (MaidBehaviorConfig.FOLLOW_GATE.get() != MaidBehaviorConfig.FollowGate.MIXIN) {
            return;
        }
        if (CombatRadius.shouldPrioritizeAttackOverFollow(maid)) {
            if (!maidBehavior$gateLogged) {
                maidBehavior$gateLogged = true;
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior] follow-gate mixin active: follow suppressed while fighting");
            }
            cir.setReturnValue(false);
            return;
        }
        // 1.2.2: while a chain pickup session is active (walking to the first item, chaining, or the
        // final 8-tick window) the maid must neither follow nor teleport — same mechanism as combat.
        if (!maid.isHomeModeEnable() && PickupChainState.isEnabled() && PickupChainState.isActive(maid)) {
            if (PickupChainState.markGateLogged(maid)) {
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior] pickup follow-gate active: follow suppressed while chaining (maid={})",
                        maid.getUUID().toString().substring(0, 8));
            }
            cir.setReturnValue(false);
        }
    }

    /**
     * 1.3.13: the teleport call lives inside {@code checkExtraStartConditions}, so we cannot cancel
     * the method at HEAD for a heal meal. Let it run to RETURN (teleport performs normally), then
     * force the follow start to false only while a target / attacker exists. No danger means the
     * original return value is kept and TLM's follow / teleport behaves exactly as before.
     */
    @Inject(
            method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;"
                    + "Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;)Z",
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void maidBehavior$suppressFollowStartWhileKiting(ServerLevel level, EntityMaid maid,
                                                             CallbackInfoReturnable<Boolean> cir) {
        if (HealMealKiteState.isKiting(maid)) {
            cir.setReturnValue(false);
        }
    }
}
