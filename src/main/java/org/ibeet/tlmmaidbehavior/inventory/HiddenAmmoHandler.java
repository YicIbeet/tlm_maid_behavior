package org.ibeet.tlmmaidbehavior.inventory;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * 1.3.0 hidden ammo slot.
 *
 * <p>Holds exactly one special plain arrow. The stack is unstackable ({@code MAX_STACK_SIZE = 1})
 * and carries a {@code CUSTOM_DATA} marker so the ammo code can recognise it. The handler returns
 * copies from {@link #getStackInSlot(int)}, rejects insertion / extraction and ignores
 * {@link #setStackInSlot(int, ItemStack)}, so every consumer (bow shrink, crossbow split, write-back)
 * works on a copy and the real hidden arrow is never consumed.
 */
public final class HiddenAmmoHandler extends ItemStackHandler {
    public static final String NBT_KEY = "tlm_maid_behavior:hidden_arrow";

    public HiddenAmmoHandler() {
        super(1);
        super.setStackInSlot(0, createHiddenArrow());
    }

    /** The marked, unstackable plain arrow kept in the hidden slot. */
    public static ItemStack createHiddenArrow() {
        ItemStack stack = new ItemStack(Items.ARROW);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(NBT_KEY, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return super.getStackInSlot(slot).copy();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        // Keep the hidden arrow; this is the write-back after TaskBowAttack#getArrow shrinks its copy.
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return false;
    }
}
