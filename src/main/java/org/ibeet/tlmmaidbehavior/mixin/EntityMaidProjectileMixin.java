package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.AutoAmmo;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Crossbow charging pulls its projectile from {@code EntityMaid#getProjectile}; taking over here is
 * what makes the 1.3.0 ammo rules work for every crossbow-using maid (not only General Combat).
 *
 * <p>The returned stack is the one {@code ProjectileWeaponItem.useAmmo} splits: plain / hidden
 * arrows are returned as copies (not consumed), special arrows as the real stack (consumed normally).
 * An off-hand firework is left to the vanilla method so crossbow fireworks still work.
 */
@Mixin(EntityMaid.class)
public abstract class EntityMaidProjectileMixin {
    @Inject(
            method = "getProjectile(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void maidBehavior$autoAmmo(ItemStack weapon, CallbackInfoReturnable<ItemStack> cir) {
        EntityMaid maid = (EntityMaid) (Object) this;
        if (maid.getOffhandItem().getItem() instanceof FireworkRocketItem) {
            return;
        }
        if (MaidBehaviorConfig.AMMO_MODE.get() == MaidBehaviorConfig.AmmoMode.VANILLA) {
            return;
        }
        ItemStack ammo = AutoAmmo.pickAmmo(maid);
        if (MaidBehaviorConfig.HIDDEN_AMMO_LOG.get() && AutoAmmo.isHiddenArrow(ammo)) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] hidden ammo used: maid={} uuid={} entity={} task={} source=crossbow",
                    maid.getName().getString(),
                    maid.getUUID().toString().substring(0, 8),
                    maid.getId(),
                    maid.getTask().getUid());
        }
        cir.setReturnValue(ammo);
    }
}
