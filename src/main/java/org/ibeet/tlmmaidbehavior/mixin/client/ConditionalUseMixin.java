package org.ibeet.tlmmaidbehavior.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.client.animation.gecko.condition.ConditionalUse;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.client.ExtraHandRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 1.4.3: make the gecko animation condition see the hidden extra-hand item.
 *
 * <p>{@code ConditionalUse.doTest} reads {@code maid.asEntity().getItemInHand(hand)} and then
 * {@code ItemStack#getUseAnimation()} to choose {@code use_offhand:eat} / {@code :drink} /
 * etc. The extra hand is a virtual off-hand use: the real off-hand stack is unchanged (and may be
 * empty), so the gecko model used to fall back to a non-eating animation. The bedrock model reads
 * {@code isUsingItem()} / {@code getUsedItemHand()} and already played the eat animation.
 *
 * <p>Only the animation condition is redirected; {@code getOffhandItem()} and all rendering stay
 * untouched, so the real off-hand item (or the extra item drawn by
 * {@code GeckoLayerMaidHeldMixin}) still renders normally.
 *
 * <p>When the virtual use is inactive, {@link ExtraHandRender#virtualUseStack} returns
 * {@code EMPTY} and the original hand item is used.
 */
@Mixin(ConditionalUse.class)
public abstract class ConditionalUseMixin {
    @Redirect(
            method = {"doTest", "doIdTest", "doTagTest", "doExtraTest"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Mob;getItemInHand("
                            + "Lnet/minecraft/world/InteractionHand;)"
                            + "Lnet/minecraft/world/item/ItemStack;"),
            require = 0)
    private ItemStack tlmMaidBehavior$virtualOffhandStack(Mob entity, InteractionHand hand) {
        if (hand == InteractionHand.OFF_HAND && entity instanceof EntityMaid maid) {
            ItemStack extra = ExtraHandRender.virtualUseStack(maid);
            if (!extra.isEmpty()) {
                return extra;
            }
        }
        return entity.getItemInHand(hand);
    }
}
