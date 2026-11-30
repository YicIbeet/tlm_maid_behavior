package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.item.EntityPowerPoint;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.ExperienceOrb;
import org.ibeet.tlmmaidbehavior.ai.PickupChainState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.2.2: XP orbs and power points have no pickup result event, so the chain trigger hooks the end
 * of {@code EntityMaid#pickupXPOrb} / {@code pickupPowerPoint}. A discarded (= absorbed) entity
 * means the pickup succeeded; the call is ignored by the chain state unless it was the entity the
 * maid was walking to.
 *
 * <p>{@code require = 0}: a TLM signature change degrades to "no chain from XP" instead of crashing.
 */
@Mixin(EntityMaid.class)
public abstract class EntityMaidXpPickupMixin {
    @Inject(
            method = "pickupXPOrb(Lnet/minecraft/world/entity/ExperienceOrb;)V",
            at = @At("TAIL"),
            require = 0,
            remap = false
    )
    private void maidBehavior$chainOnXpOrb(ExperienceOrb orb, CallbackInfo ci) {
        EntityMaid maid = (EntityMaid) (Object) this;
        if (orb != null && !orb.isAlive() && !maid.level().isClientSide()) {
            PickupChainState.onPickedUp(maid, orb);
        }
    }

    @Inject(
            method = "pickupPowerPoint(Lcom/github/tartaricacid/touhoulittlemaid/entity/item/EntityPowerPoint;)V",
            at = @At("TAIL"),
            require = 0,
            remap = false
    )
    private void maidBehavior$chainOnPowerPoint(EntityPowerPoint powerPoint, CallbackInfo ci) {
        EntityMaid maid = (EntityMaid) (Object) this;
        if (powerPoint != null && !powerPoint.isAlive() && !maid.level().isClientSide()) {
            PickupChainState.onPickedUp(maid, powerPoint);
        }
    }
}
