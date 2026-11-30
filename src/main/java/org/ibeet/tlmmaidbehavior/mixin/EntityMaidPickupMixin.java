package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Defence in depth for the backpack-only rule.
 *
 * <p>The 1.0.1 event handler in {@code PickupRules} already cancels TLM's insertion and redoes it
 * against the backpack. This redirect makes the same guarantee at the call site: even if another
 * listener cancels the pre-event or the handler is bypassed, TLM's own insert can only see the
 * backpack wrapper, so a full backpack cannot fall through into the hands.
 */
@Mixin(EntityMaid.class)
public abstract class EntityMaidPickupMixin {
    @Redirect(
            method = "pickupItem(Lnet/minecraft/world/entity/item/ItemEntity;Z)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;getAvailableInv(Z)Lnet/neoforged/neoforge/items/wrapper/CombinedInvWrapper;"
            ),
            require = 0,
            remap = false
    )
    private CombinedInvWrapper tlm$backpackOnly(EntityMaid maid, boolean handsFirst) {
        return maid.getAvailableBackpackInv();
    }
}
