package org.ibeet.tlmmaidbehavior.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.geckolayer.GeckoLayerMaidHeld;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.GeoLayerRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.animated.ILocationModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.client.ExtraHandRender;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.4.3: draw the hidden extra-hand item at the off hand for gecko models.
 *
 * <p>TLM's own layer draws the real off-hand item with {@code translateToHand(LEFT)} +
 * {@code ItemInHandRenderer#renderItem(..., THIRD_PERSON_LEFT_HAND, true, ...)}. This mixin repeats
 * that transform for {@link ExtraHandRender#stack} after the original render, so the extra item
 * follows the off-hand eating animation and sits on top of (or next to) the real off-hand item.
 * The original {@code renderArmWithItem} is deliberately not reused: it also draws the model's
 * {@code extraLeftHandBones}, which would duplicate the item on dual-wield models.
 *
 * <p>YSM's renderer receives copies of this same layer class ({@code copy()} creates a new
 * {@code GeckoLayerMaidHeld}), so the mixin applies there too. The team instance has no YSM, so
 * that path is untested.
 */
@Mixin(GeckoLayerMaidHeld.class)
public abstract class GeckoLayerMaidHeldMixin {
    @Shadow
    @Final
    private ItemInHandRenderer itemInHandRenderer;

    @Shadow
    protected abstract boolean translateToHand(HumanoidArm arm, PoseStack pose, ILocationModel model);

    /**
     * {@code getLocationModel} is protected and inherited from {@code GeoLayerRenderer}; Mixin
     * resolves {@code @Shadow} only against the target class (it failed with {@code @Shadow method
     * getLocationModel ... was not located in the target class}). The merged object is a
     * {@code GeckoLayerMaidHeld}, i.e. a {@code GeoLayerRenderer}, so call the public
     * {@code getGeoEntity} through that view.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private ILocationModel tlmMaidBehavior$locationModel(EntityMaid maid) {
        return ((GeoLayerRenderer) (Object) this).getGeoEntity(maid).getGeoModel();
    }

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
        ILocationModel model = tlmMaidBehavior$locationModel(maid);
        if (model == null || model.leftHandBones().isEmpty()) {
            // TLM itself skips the off-hand item when the model has no off-hand locator.
            return;
        }

        pose.pushPose();
        try {
            if (!translateToHand(HumanoidArm.LEFT, pose, model)) {
                // Same fallback as TLM's renderArmWithItem.
                pose.translate(0.0D, -0.0625D, -0.1D);
                pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
            }
            ExtraHandRender.applyTransform(pose);
            itemInHandRenderer.renderItem(maid, extra,
                    ItemDisplayContext.THIRD_PERSON_LEFT_HAND, true, pose, buffer, light);
        } finally {
            pose.popPose();
        }
    }

    /**
     * 1.4.5: hide the real off-hand item (shield / weapon) while the extra-hand item is drawn in
     * the same place. TLM reads {@code getOffhandItem()} into a local and skips the whole off-hand
     * branch when the stack is empty; the extra pass above does not go through that branch, so it
     * keeps drawing. Pure rendering: the stack itself, {@code getOffhandItem()}, blocking, pickup
     * and the GUI are untouched.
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
