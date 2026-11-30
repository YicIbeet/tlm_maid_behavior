package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Reuses TLM's private arrow-to-stack conversion so 1.0.1 does not reimplement its special
 * arrow handling. Only the insertion target changes (backpack instead of hands + backpack).
 *
 * <p>Standard Mixin invoker form: a non-static interface method. Use it by casting the maid:
 * {@code ((EntityMaidArrowInvoker) maid).tlm$getArrowFromEntity(arrow)}.
 */
@Mixin(EntityMaid.class)
public interface EntityMaidArrowInvoker {
    @Invoker(value = "getArrowFromEntity", remap = false)
    ItemStack tlm$getArrowFromEntity(AbstractArrow arrow);
}
