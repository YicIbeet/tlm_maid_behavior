package org.ibeet.tlmmaidbehavior.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.layer.LayerMaidHeldItem;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.client.ExtraHandRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.4.3: draw the hidden extra-hand item at the off hand for the legacy bedrock models.
 *
 * <p>Those models go through {@code EntityMaidRenderer}'s {@code MobRenderer} path and
 * {@code LayerMaidHeldItem#renderArmWithItem}, not through {@code GeckoLayerMaidHeld}. At the end
 * of {@code render} the original private {@code renderArmWithItem} is called a second time with
 * the extra stack; a redirect on its single {@code ItemInHandRenderer#renderItem} call applies the
 * shrink / offset only for that second pass. The real main / off-hand passes see the flag as
 * {@code false} and are untouched.
 */
@Mixin(LayerMaidHeldItem.class)
public abstract class LayerMaidHeldItemMixin {
    @Shadow
    private void renderArmWithItem(Mob entity, ItemStack stack, ItemDisplayContext context,
                                   HumanoidArm arm, PoseStack pose, MultiBufferSource buffer,
                                   int light) {
        throw new AssertionError();
    }

    @Unique
    private boolean tlmMaidBehavior$extraHandPass;

    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/MultiBufferSource;"
                    + "ILnet/minecraft/world/entity/Mob;FFFFFF)V",
            at = @At("TAIL"),
            require = 0)
    private void tlmMaidBehavior$renderExtraHand(PoseStack pose, MultiBufferSource buffer, int light,
                                                 Mob entity, float limbSwing, float limbSwingAmount,
                                                 float partialTick, float ageInTicks, float netHeadYaw,
                                                 float headPitch, CallbackInfo ci) {
        if (!(entity instanceof EntityMaid maid)) {
            return;
        }
        ItemStack extra = ExtraHandRender.stack(maid);
        if (extra.isEmpty()) {
            return;
        }
        boolean previous = tlmMaidBehavior$extraHandPass;
        tlmMaidBehavior$extraHandPass = true;
        try {
            renderArmWithItem(maid, extra, ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                    HumanoidArm.LEFT, pose, buffer, light);
        } finally {
            tlmMaidBehavior$extraHandPass = previous;
        }
    }

    @Redirect(
            method = "renderArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem("
                            + "Lnet/minecraft/world/entity/LivingEntity;"
                            + "Lnet/minecraft/world/item/ItemStack;"
                            + "Lnet/minecraft/world/item/ItemDisplayContext;Z"
                            + "Lcom/mojang/blaze3d/vertex/PoseStack;"
                            + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V"),
            require = 0)
    private void tlmMaidBehavior$renderExtraScaled(ItemInHandRenderer renderer,
                                                   LivingEntity entity, ItemStack stack,
                                                   ItemDisplayContext context, boolean leftHand,
                                                   PoseStack pose, MultiBufferSource buffer,
                                                   int light) {
        if (tlmMaidBehavior$extraHandPass) {
            ExtraHandRender.applyTransform(pose);
        }
        renderer.renderItem(entity, stack, context, leftHand, pose, buffer, light);
    }

    /**
     * 1.4.5: hide the real off-hand item while the extra-hand item is drawn in the same place.
     * Same trick as the gecko mixin: TLM reads {@code getOffhandItem()} once in {@code render} and
     * skips the off-hand branch on an empty stack; the extra pass at TAIL calls
     * {@code renderArmWithItem} directly, so it is not affected.
     */
    @Redirect(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/MultiBufferSource;"
                    + "ILnet/minecraft/world/entity/Mob;FFFFFF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Mob;getOffhandItem()"
                            + "Lnet/minecraft/world/item/ItemStack;"),
            require = 0)
    private ItemStack tlmMaidBehavior$hideRealOffhand(Mob mob) {
        if (mob instanceof EntityMaid maid && ExtraHandRender.hideRealOffhand(maid)) {
            return ItemStack.EMPTY;
        }
        return mob.getOffhandItem();
    }
}
