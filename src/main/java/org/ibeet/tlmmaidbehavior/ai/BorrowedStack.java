package org.ibeet.tlmmaidbehavior.ai;

import net.minecraft.world.item.ItemStack;

/**
 * One borrowed stack for one maid.
 *
 * <p>Quantity is always 1: a real-hand borrow is normalised right after TLM starts the meal.
 * {@code borrowed} is what the return logic is allowed to take out of the container -- it is never
 * a whole backup stack.
 *
 * <p>1.6.1: only the two real hands are tracked here; the hidden extra hand owns its own
 * trash-slot settle in {@code ExtraHandState}.
 */
public final class BorrowedStack {
    public enum Slot {
        MAIN_HAND,
        OFF_HAND
    }

    private final Slot slot;
    private final ItemStack borrowed;
    private final ItemStack previousHand;
    private final ItemStack previousHide;
    private long readyAt;

    public BorrowedStack(Slot slot, ItemStack borrowed, ItemStack previousHand,
                         ItemStack previousHide) {
        this.slot = slot;
        this.borrowed = borrowed.copyWithCount(1);
        this.previousHand = previousHand.copy();
        this.previousHide = previousHide.copy();
    }

    public Slot slot() {
        return slot;
    }

    public ItemStack borrowed() {
        return borrowed;
    }

    public ItemStack previousHand() {
        return previousHand;
    }

    public ItemStack previousHide() {
        return previousHide;
    }

    public long readyAt() {
        return readyAt;
    }

    public void markConsumed(long readyAt) {
        this.readyAt = readyAt;
    }

    public boolean isReady(long gameTime) {
        return gameTime >= readyAt;
    }
}
