package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.mixin.LivingEntityAccessor;

/**
 * 1.4.2: one borrow/return state machine for real-hand meals.
 *
 * <p>Real-hand meals are still started by TLM ({@code startUsingItem} + vanilla
 * {@code completeUsingItem}); this class only records what TLM took and reconciles the hand/hide
 * afterwards.
 *
 * <p>Borrowed quantity is always 1. TLM extracts the whole backpack stack, so {@link #detectHand}
 * immediately shrinks the hand to one and puts the rest back into the backpack. Player-provided
 * hand stacks are never touched because they match the pre-start snapshot.
 *
 * <p>1.6.1: the hidden extra hand is no longer part of this state machine. It owns its own
 * trash-slot settle in {@code ExtraHandState#settleSlot}; {@link #insertOrDrop} is still the shared
 * "give this back to the backpack, or drop it at the feet" helper.
 */
public final class BorrowReturnState {
    private static final Map<UUID, Snapshot> SNAPSHOTS = new ConcurrentHashMap<>();
    private static final Map<UUID, BorrowedStack> BORROWED = new ConcurrentHashMap<>();

    private BorrowReturnState() {
    }

    /** Start HEAD of the work / heal meal task. */
    public static void snapshot(EntityMaid maid) {
        if (maid.level().isClientSide() || !MaidBehaviorConfig.MEAL_RETURN_ENABLED.get()) {
            return;
        }
        // The extra-hand takeover may run after this HEAD injection; never leave a snapshot for it.
        if (ExtraHandState.isActive(maid)) {
            return;
        }
        SNAPSHOTS.put(maid.getUUID(), new Snapshot(
                maid.getMainHandItem().copy(),
                maid.getOffhandItem().copy(),
                maid.getHideInv().getStackInSlot(0).copy()));
    }

    /**
     * Start RETURN of the work / heal meal task.
     *
     * <p>Must run before {@code MealLockState.begin} / {@code HealMealState.begin}: it may shrink
     * the borrowed stack to one, and both states should observe the final count.
     */
    public static void detectHand(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        Snapshot snapshot = SNAPSHOTS.remove(maid.getUUID());
        if (snapshot == null || !MaidBehaviorConfig.MEAL_RETURN_ENABLED.get()) {
            return;
        }
        if (!maid.isUsingItem()) {
            return;
        }

        ItemStack use = maid.getUseItem();
        if (use.isEmpty()) {
            return;
        }

        for (InteractionHand hand : new InteractionHand[]{InteractionHand.MAIN_HAND,
                InteractionHand.OFF_HAND}) {
            ItemStack current = maid.getItemInHand(hand);
            if (current.isEmpty() || !ItemStack.isSameItemSameComponents(current, use)) {
                continue;
            }
            ItemStack before = hand == InteractionHand.MAIN_HAND ? snapshot.main : snapshot.off;
            // Player-placed stack: TLM is eating what was already in the hand, not borrowing.
            if (ItemStack.isSameItemSameComponents(current, before)) {
                continue;
            }

            // 1.4.2: borrow exactly one, not TLM's whole stack.
            if (current.getCount() > 1) {
                ItemStack rest = current.copyWithCount(current.getCount() - 1);
                current.setCount(1);
                // Use the same ItemStack object as useItem, otherwise completeUsingItem would
                // consume a copy and leave the hand item behind.
                ((LivingEntityAccessor) maid).tlmMaidBehavior$setUseItem(current);
                insertOrDrop(maid, rest);
            }

            BorrowedStack.Slot slot = hand == InteractionHand.MAIN_HAND
                    ? BorrowedStack.Slot.MAIN_HAND
                    : BorrowedStack.Slot.OFF_HAND;
            BORROWED.put(maid.getUUID(), new BorrowedStack(
                    slot, current.copy(), before, snapshot.hide));
            return;
        }
    }

    /** MaidAfterEatEvent: the use finished; reconcile on the next tick, after TLM's complete. */
    public static void onConsumed(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        BorrowedStack borrowed = BORROWED.get(maid.getUUID());
        if (borrowed == null) {
            return;
        }
        borrowed.markConsumed(maid.level().getGameTime() + 1);
    }

    /** Per-tick driver. Returns leftovers and restores the previous hand/hide when appropriate. */
    public static void tick(EntityMaid maid) {
        if (maid.level().isClientSide()) {
            return;
        }
        BorrowedStack borrowed = BORROWED.get(maid.getUUID());
        if (borrowed == null) {
            return;
        }
        if (maid.isRemoved() || maid.isDeadOrDying()) {
            forceReturn(maid, "death");
            return;
        }
        if (!borrowed.isReady(maid.level().getGameTime())) {
            return;
        }
        // Still chewing the borrowed stack: wait for the completion event.
        if (maid.isUsingItem()
                && ItemStack.isSameItemSameComponents(maid.getUseItem(), borrowed.borrowed())) {
            return;
        }
        returnBorrowed(maid, borrowed);
    }

    /** Interrupt / death / load / feature-off: return immediately. */
    public static void forceReturn(EntityMaid maid, String reason) {
        if (maid.level().isClientSide()) {
            return;
        }
        BorrowedStack borrowed = BORROWED.remove(maid.getUUID());
        SNAPSHOTS.remove(maid.getUUID());
        if (borrowed == null) {
            return;
        }
        returnHand(maid, borrowed);
    }

    /** Drops our bookkeeping without touching items (caller already returned them). */
    public static void clear(EntityMaid maid) {
        SNAPSHOTS.remove(maid.getUUID());
        BORROWED.remove(maid.getUUID());
    }

    private static void returnBorrowed(EntityMaid maid, BorrowedStack borrowed) {
        BORROWED.remove(maid.getUUID());
        returnHand(maid, borrowed);
    }

    private static void returnHand(EntityMaid maid, BorrowedStack borrowed) {
        InteractionHand hand = borrowed.slot() == BorrowedStack.Slot.MAIN_HAND
                ? InteractionHand.MAIN_HAND
                : InteractionHand.OFF_HAND;

        ItemStack current = maid.getItemInHand(hand);
        if (!current.isEmpty()
                && ItemStack.isSameItemSameComponents(current, borrowed.borrowed())) {
            ItemStack leftover = current.copy();
            maid.setItemInHand(hand, ItemStack.EMPTY);
            insertOrDrop(maid, leftover);
        }

        restorePreviousHand(maid, borrowed, hand);
    }

    private static void restorePreviousHand(EntityMaid maid, BorrowedStack borrowed,
                                            InteractionHand hand) {
        ItemStack toRestore = ItemStack.EMPTY;
        ItemStack hideNow = maid.getHideInv().getStackInSlot(0);
        if (!hideNow.isEmpty()
                && !ItemStack.isSameItemSameComponents(hideNow, borrowed.previousHide())) {
            // TLM moved the previous hand item into hideInv; take it back.
            toRestore = hideNow.copy();
            maid.getHideInv().setStackInSlot(0, ItemStack.EMPTY);
        } else if (!borrowed.previousHand().isEmpty()) {
            toRestore = borrowed.previousHand().copy();
        }
        if (toRestore.isEmpty()) {
            return;
        }

        ItemStack handNow = maid.getItemInHand(hand);
        if (handNow.isEmpty()) {
            maid.setItemInHand(hand, toRestore);
            return;
        }
        if (ItemStack.isSameItemSameComponents(handNow, toRestore)) {
            return;
        }
        insertOrDrop(maid, toRestore);
    }

    /** Shared by the real-hand return paths and the extra-hand settle. */
    public static void insertOrDrop(EntityMaid maid, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack remainder = ItemHandlerHelper.insertItemStacked(
                maid.getAvailableBackpackInv(), stack.copy(), false);
        if (!remainder.isEmpty()) {
            ItemEntity entity = new ItemEntity(maid.level(),
                    maid.getX(), maid.getY() + 0.5, maid.getZ(), remainder.copy());
            entity.setDefaultPickUpDelay();
            maid.level().addFreshEntity(entity);
        }
    }

    private record Snapshot(ItemStack main, ItemStack off, ItemStack hide) {
    }
}
