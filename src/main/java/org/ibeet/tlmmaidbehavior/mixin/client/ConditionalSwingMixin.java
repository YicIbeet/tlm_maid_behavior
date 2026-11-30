package org.ibeet.tlmmaidbehavior.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.api.entity.IMaid;
import com.github.tartaricacid.touhoulittlemaid.client.animation.gecko.condition.ConditionalSwing;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ThrowablePotionItem;
import org.ibeet.tlmmaidbehavior.client.ExtraHandRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.5.1: make TLM's swing condition see the hidden extra-hand potion.
 *
 * <p>{@code ConditionalSwing#doTest} first checks the real hand and returns an empty string when it
 * is empty; the extra hand is virtual, so the built-in {@code swing_offhand:throwable_potion}
 * animation was never selected. During the short {@link org.ibeet.tlmmaidbehavior.ai.ExtraHandState}
 * throw window this returns the dedicated off-hand potion throw animation directly.
 *
 * <p>Client-only. If the model does not define the animation, TLM's base
 * {@code maid.animation.json} still provides it; if that is absent the controller falls back to its
 * normal behaviour.
 */
@Mixin(ConditionalSwing.class)
public abstract class ConditionalSwingMixin {
    @Inject(method = "doTest", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void tlmMaidBehavior$potionThrow(IMaid maid, InteractionHand hand,
                                             CallbackInfoReturnable<String> cir) {
        if (hand != InteractionHand.OFF_HAND) {
            return;
        }
        if (!(maid.asEntity() instanceof EntityMaid entity)) {
            return;
        }
        ItemStack extra = ExtraHandRender.throwStack(entity);
        if (extra.isEmpty() || !(extra.getItem() instanceof ThrowablePotionItem)) {
            return;
        }
        cir.setReturnValue("swing_offhand:throwable_potion");
    }
}
