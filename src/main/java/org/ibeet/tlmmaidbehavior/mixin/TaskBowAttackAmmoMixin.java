package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskBowAttack;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.AutoAmmo;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.3.0 bow ammo rules on TLM's own {@code TaskBowAttack}.
 *
 * <ul>
 *   <li>{@code ammo_mode} infinite / unlimited: plain arrows are not shrunk (the hidden slot's
 *       copy is unaffected either way).</li>
 *   <li>Free plain arrows are not pickable; consumed special arrows stay pickable via TLM's own
 *       {@code Pickup.ALLOWED}.</li>
 *   <li>Hidden-arrow shots are logged when {@code hidden_ammo_log} is on.</li>
 * </ul>
 */
@Mixin(TaskBowAttack.class)
public abstract class TaskBowAttackAmmoMixin {
    @Redirect(
            method = "getArrow",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"),
            require = 0,
            remap = false
    )
    private void tlmMaidBehavior$keepPlainArrow(ItemStack stack, int amount) {
        if (MaidBehaviorConfig.infiniteAmmo() && AutoAmmo.isPlainArrow(stack)) {
            return;
        }
        stack.shrink(amount);
    }

    @Inject(method = "getArrow", at = @At("RETURN"), require = 0, remap = false)
    private void tlmMaidBehavior$freeArrowNotPickable(EntityMaid maid, float power,
                                                       CallbackInfoReturnable<AbstractArrow> cir) {
        AbstractArrow arrow = cir.getReturnValue();
        if (arrow == null) {
            return;
        }
        ItemStack pickup = arrow.getPickupItemStackOrigin();
        boolean hidden = AutoAmmo.isHiddenArrow(pickup);
        if (hidden && MaidBehaviorConfig.HIDDEN_AMMO_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] hidden ammo used: maid={} uuid={} entity={} task={} source=bow",
                    maid.getName().getString(),
                    maid.getUUID().toString().substring(0, 8),
                    maid.getId(),
                    maid.getTask().getUid());
        }
        if (hidden || (AutoAmmo.isPlainArrow(pickup)
                && MaidBehaviorConfig.infiniteAmmo())) {
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        }
    }
}
