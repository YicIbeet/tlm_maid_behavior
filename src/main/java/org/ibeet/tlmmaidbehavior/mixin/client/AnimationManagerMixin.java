package org.ibeet.tlmmaidbehavior.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.api.entity.IMaid;
import com.github.tartaricacid.touhoulittlemaid.client.animation.gecko.AnimationManager;
import com.github.tartaricacid.touhoulittlemaid.client.entity.GeckoMaidEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.PlayState;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.event.predicate.AnimationEvent;
import net.minecraft.world.InteractionHand;
import org.ibeet.tlmmaidbehavior.ai.ExtraHandState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.4.4: do not let the main-hand hold animation pre-empt the virtual off-hand eat.
 *
 * <p>{@code AnimationManager#predicateMainhandHold} is a separate controller that runs before
 * {@code use}. {@code checkSwingAndUse(MAIN_HAND)} returns {@code true} while the maid is using
 * the off hand (the used hand is not the main hand), so a sword / shield in the main hand could
 * play {@code hold_mainhand:<item>} instead of {@code use_offhand:eat}. Returning
 * {@code PlayState.STOP} at the head only while the hidden extra hand is actually using the
 * off hand keeps the two hand animations from fighting; after the 32-tick use the normal
 * main-hand hold returns.
 *
 * <p>This does not affect real off-hand eating (a real food stack in the off hand): the condition
 * requires {@link ExtraHandState#isActive}.
 */
@Mixin(AnimationManager.class)
public abstract class AnimationManagerMixin {
    @Inject(method = "predicateMainhandHold", at = @At("HEAD"), cancellable = true, require = 0)
    private void tlmMaidBehavior$skipMainhandHold(AnimationEvent<?> event,
                                                  CallbackInfoReturnable<PlayState> cir) {
        Object animatable = event.getAnimatableEntity();
        if (!(animatable instanceof GeckoMaidEntity<?> gecko)) {
            return;
        }
        IMaid maid = gecko.getMaid();
        if (maid == null || !(maid.asEntity() instanceof EntityMaid entityMaid)) {
            return;
        }
        if (entityMaid.getUsedItemHand() == InteractionHand.OFF_HAND
                && ExtraHandState.isActive(entityMaid)) {
            cir.setReturnValue(PlayState.STOP);
        }
    }
}
