package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidPickupEntitiesTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.CombatRadius;
import org.ibeet.tlmmaidbehavior.ai.PickupChainState;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.CombatRetreatState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.2.1 combat pickup gate: a follow-mode maid does not start a new pickup walk while fighting.
 *
 * <p>Only the active pickup behaviour ({@code MaidPickupEntitiesTask}) is suppressed. Contact
 * pickup ({@code EntityMaid#pushEntities}) is deliberately untouched: the maid still absorbs an
 * item she walks over, by user decision ("接触吸收不拦，只拦主动去捡").
 *
 * <p>The trigger is the same combat predicate as the follow gate
 * ({@code CombatRadius.shouldPrioritizeAttackOverFollow}: attack task + WORK + live target) plus
 * {@code !isHomeModeEnable()} — follow mode only. Controlled by the existing
 * {@code follow_gate = MIXIN} switch, so one setting covers "no follow" and "no pickup walk".
 *
 * <p>{@code require = 0}: a TLM signature change degrades to "gate off" instead of crashing.
 */
@Mixin(MaidPickupEntitiesTask.class)
public abstract class MaidPickupEntitiesTaskMixin {
    @Unique
    private static boolean maidBehavior$pickupGateLogged;

    @Inject(
            method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void maidBehavior$suppressPickup(ServerLevel level, EntityMaid maid,
                                             CallbackInfoReturnable<Boolean> cir) {
        // 1.3.2: during a combat retreat the maid must not start a pickup walk. WALK_TARGET is
        // cleared at the end of each retreat step; without this gate TLM's pickup task can set a
        // target on an item near the attacker — which looks like walking toward the monster.
        if (CombatRetreatState.isActive(maid)) {
            cir.setReturnValue(false);
            return;
        }
        if (MaidBehaviorConfig.FOLLOW_GATE.get() != MaidBehaviorConfig.FollowGate.MIXIN) {
            return;
        }
        if (!CombatRadius.shouldSuppressPickup(maid)) {
            return;
        }
        if (!maidBehavior$pickupGateLogged) {
            maidBehavior$pickupGateLogged = true;
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] combat pickup-gate mixin active: pickup walks suppressed while fighting (follow mode)");
        }
        cir.setReturnValue(false);
    }

    /**
     * 1.2.2: remember which entity TLM's own pickup task is walking to. The chain state only
     * refreshes on a pickup of <em>that</em> entity, so items absorbed while passing by do not
     * open a chain window ("吸进背包不算").
     */
    @Inject(
            method = "start(Lnet/minecraft/server/level/ServerLevel;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;J)V",
            at = @At("TAIL"),
            require = 0,
            remap = false
    )
    private void maidBehavior$recordPickupWalk(ServerLevel level, EntityMaid maid, long gameTime,
                                               CallbackInfo ci) {
        if (!PickupChainState.isEnabled() || maid.isHomeModeEnable()) {
            return;
        }
        maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET).ifPresent(target -> {
            if (target.getTarget() instanceof EntityTracker tracker) {
                Entity entity = tracker.getEntity();
                if (entity != null && entity.isAlive()) {
                    PickupChainState.onWalkStart(maid, entity, "tlm");
                }
            }
        });
    }
}
