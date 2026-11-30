package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

/**
 * Main-hand swap transaction shared by General Combat's fill logic and Smart Combat's deliberate
 * weapon switching.
 *
 * <p>The old stack goes back into the exact slot the new stack came from. The stack is moved as a
 * whole (count, components, enchantments, durability), so nothing is copied or lost. Callers are
 * responsible for the safety gate (do not call while {@code isUsingItem()}).
 */
public final class WeaponSwap {
    private WeaponSwap() {
    }

    public static boolean matchesMainHand(EntityMaid maid, ItemStack stack) {
        return !stack.isEmpty() && ItemStack.matches(maid.getMainHandItem(), stack);
    }

    /**
     * Moves {@code stack} from the backpack into the main hand and puts the previous main-hand stack
     * into the same backpack slot.
     *
     * @return true when the main hand actually changed
     */
    public static boolean swapIntoMainHand(EntityMaid maid, ItemStack stack) {
        if (stack.isEmpty() || matchesMainHand(maid, stack)) {
            return false;
        }
        CombinedInvWrapper inv = maid.getAvailableBackpackInv();
        int slot = -1;
        for (int i = 0; i < inv.getSlots(); i++) {
            ItemStack inSlot = inv.getStackInSlot(i);
            if (inSlot == stack || ItemStack.matches(inSlot, stack)) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            return false;
        }
        ItemStack taken = inv.extractItem(slot, inv.getStackInSlot(slot).getCount(), false);
        if (taken.isEmpty()) {
            return false;
        }
        ItemStack previous = maid.getMainHandItem();
        maid.setItemInHand(InteractionHand.MAIN_HAND, taken);
        if (!previous.isEmpty()) {
            inv.setStackInSlot(slot, previous);
        }
        return true;
    }
}
