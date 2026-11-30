package org.ibeet.tlmmaidbehavior.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.client.animation.gecko.condition.InnerClassify;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.client.ExtraHandRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 1.4.4: make the gecko inner item classification see the hidden extra-hand item.
 *
 * <p>{@code ConditionalUse.doExtraTest} first calls
 * {@code InnerClassify.doClassifyTest(prefix, maid, hand)}, which reads
 * {@code maid.asEntity().getItemInHand(hand)} again. With a real shield in the off hand it returns
 * {@code use_offhand:shield} and the default {@code maid.animation.json} has that inner condition,
 * so the shield animation won before the {@code UseAnim} check (1.4.3 only redirected
 * {@code ConditionalUse}'s own call sites). Redirecting {@code InnerClassify}'s read makes it
 * classify the virtual item instead: bread falls through to {@code getUseAnimation()} and the
 * animation becomes {@code use_offhand:eat}. Model packs that define an inner condition for the
 * extra item still get it, because the item seen here is the real synced stack.
 */
@Mixin(InnerClassify.class)
public abstract class InnerClassifyMixin {
    @Redirect(
            method = "doClassifyTest",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Mob;getItemInHand("
                            + "Lnet/minecraft/world/InteractionHand;)"
                            + "Lnet/minecraft/world/item/ItemStack;"),
            require = 0)
    private static ItemStack tlmMaidBehavior$virtualOffhand(Mob entity, InteractionHand hand) {
        if (hand == InteractionHand.OFF_HAND && entity instanceof EntityMaid maid) {
            ItemStack extra = ExtraHandRender.virtualUseStack(maid);
            if (!extra.isEmpty()) {
                return extra;
            }
        }
        return entity.getItemInHand(hand);
    }
}
