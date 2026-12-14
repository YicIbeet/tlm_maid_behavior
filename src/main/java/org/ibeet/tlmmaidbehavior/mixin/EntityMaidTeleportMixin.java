package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.LivingEntity;
import org.ibeet.tlmmaidbehavior.smart.SmartCombatRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.10.11: a successful TLM follow teleport can change the distance to the monster; ask Smart
 * Combat for one weapon re-plan. Only {@code teleportToOwner} is covered (not commands, portals
 * or waystones). {@code require = 0} keeps a TLM signature change from crashing the mod.
 */
@Mixin(EntityMaid.class)
public abstract class EntityMaidTeleportMixin {
    @Inject(
            method = "teleportToOwner(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private void maidBehavior$replanAfterTeleport(LivingEntity owner,
                                                  CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        EntityMaid maid = (EntityMaid) (Object) this;
        if (maid.level().isClientSide()) {
            return;
        }
        SmartCombatRegistry.onMaidTeleport(maid);
    }
}
