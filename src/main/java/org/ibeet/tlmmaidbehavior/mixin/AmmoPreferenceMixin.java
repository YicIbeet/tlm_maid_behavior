package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskBowAttack;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskCrossBowAttack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.ibeet.tlmmaidbehavior.ai.AutoAmmo;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.3.0 ammo order: keep TLM's slot order, but skip plain arrows in the backpack and continue
 * scanning; the first special arrow (or an off-hand plain arrow) is used, otherwise the hidden
 * slot. Delegates to {@link AutoAmmo#findPreferredSlot} so the bow and crossbow paths agree.
 */
@Mixin({TaskBowAttack.class, TaskCrossBowAttack.class})
public abstract class AmmoPreferenceMixin {
    @Inject(method = "findArrow", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void tlmMaidBehavior$prefer(EntityMaid maid, CallbackInfoReturnable<Integer> cir) {
        if (!MaidBehaviorConfig.hiddenAmmo()) {
            return;
        }
        ItemStack mainHand = maid.getMainHandItem();
        if (!(mainHand.getItem() instanceof ProjectileWeaponItem weapon)) {
            return;
        }
        CombinedInvWrapper inv = maid.getAvailableInv(true);
        cir.setReturnValue(AutoAmmo.findPreferredSlot(maid, inv, weapon.getAllSupportedProjectiles()));
    }
}
