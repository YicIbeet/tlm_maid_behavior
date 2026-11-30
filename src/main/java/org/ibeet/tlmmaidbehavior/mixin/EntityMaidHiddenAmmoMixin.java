package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.inventory.handler.MaidInvWrapper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.inventory.HiddenAmmoHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.3.0: appends the hidden ammo slot to {@code EntityMaid#getAvailableInv(true)}.
 *
 * <p>Only the hands-first overload is wrapped -- that is what the bow / crossbow ammo lookups
 * ({@code TaskBowAttack#findArrow}, {@code TaskCrossBowAttack#findArrow},
 * {@code EntityMaid#getProjectile}) use. The wrapper stays a {@link MaidInvWrapper} so
 * {@code ItemsUtil.findStackSlot}'s {@code MaidRequestItemEvent} branch keeps working.
 * The slot is not exposed while the maid is dying, so death drops never see it.
 */
@Mixin(EntityMaid.class)
public abstract class EntityMaidHiddenAmmoMixin {
    @Unique
    private ItemStackHandler tlmMaidBehavior$hiddenAmmo;

    @Inject(
            method = "getAvailableInv(Z)Lnet/neoforged/neoforge/items/wrapper/CombinedInvWrapper;",
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void tlmMaidBehavior$addHiddenAmmo(boolean handsFirst,
                                                CallbackInfoReturnable<CombinedInvWrapper> cir) {
        EntityMaid maid = (EntityMaid) (Object) this;
        if (!handsFirst || !MaidBehaviorConfig.hiddenAmmo() || maid.isDeadOrDying()) {
            return;
        }
        if (this.tlmMaidBehavior$hiddenAmmo == null) {
            this.tlmMaidBehavior$hiddenAmmo = new HiddenAmmoHandler();
            if (MaidBehaviorConfig.HIDDEN_AMMO_LOG.get() && !maid.level().isClientSide()) {
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior] hidden ammo created: maid={} uuid={} entity={} task={} pos={}",
                        maid.getName().getString(),
                        maid.getUUID().toString().substring(0, 8),
                        maid.getId(),
                        maid.getTask().getUid(),
                        maid.blockPosition());
            }
        }
        cir.setReturnValue(new MaidInvWrapper(maid, cir.getReturnValue(), this.tlmMaidBehavior$hiddenAmmo));
    }
}
