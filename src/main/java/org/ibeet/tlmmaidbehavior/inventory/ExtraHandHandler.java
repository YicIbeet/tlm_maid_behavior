package org.ibeet.tlmmaidbehavior.inventory;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.meal.DefaultMaidHealSelfMeal;
import com.github.tartaricacid.touhoulittlemaid.entity.task.meal.MaidMealManager;
import com.github.tartaricacid.touhoulittlemaid.api.task.meal.IMaidMeal;
import com.github.tartaricacid.touhoulittlemaid.api.task.meal.MaidMealType;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * 1.4.0: one hidden extra-hand slot per maid.
 *
 * <p>The slot is private to this mod: it is not added to {@code getAvailableInv},
 * {@code getAvailableBackpackInv}, the maid GUI or the tombstone wrapper. Pickup, arrows and other
 * mods therefore never see it. The only writer is {@code ExtraHandMeal}, which takes exactly one
 * whitelisted item from the backpack.
 *
 * <p>1.4.0 whitelist = TLM heal meals. Potions are a later extension: keep the whitelist in
 * {@link #isAllowed(EntityMaid, ItemStack)} so only this one place changes.
 *
 * <p>1.6.1 trash-slot model (modelled on TrashSlot's non-instant mode): a stack that has already
 * been used once carries {@link #USED_KEY} in {@code CUSTOM_DATA}. A tagged stack is trash and is
 * only ever deleted; an untagged stack is an unused leftover and goes back to the backpack. The
 * marker never leaves this slot because tagged stacks are never returned, and {@link #clearUsed}
 * strips it defensively when an item is taken from the backpack.
 */
public final class ExtraHandHandler extends ItemStackHandler {
    /** NBT key used by {@code EntityMaidExtraHandMixin}. */
    public static final String NBT_KEY = "MaidExtraHand";

    /** 1.6.1: {@code CUSTOM_DATA} marker for "this stack has already been used once". */
    public static final String USED_KEY = "tlm_maid_behavior:extra_hand_used";

    public ExtraHandHandler() {
        super(1);
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        // Callers only inspect / use the stack; hand out a copy so a finish or container result
        // cannot mutate the stored item behind our back.
        return super.getStackInSlot(slot).copy();
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        ItemStack one = stack.copy();
        if (one.getCount() > 1) {
            one.setCount(1);
        }
        super.setStackInSlot(slot, one);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        // There is no external insertion path. This guard only keeps an accidental internal insert
        // from putting a non-heal-meal item into the extra hand.
        return !stack.isEmpty() && DefaultMaidHealSelfMeal.isHealMeal(stack);
    }

    /**
     * 1.6.1: true when the stack has already been used once inside the extra hand. Such a stack is
     * trash: it is deleted on the next fill / death / load and is never returned to the backpack.
     */
    public static boolean isUsed(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(USED_KEY);
    }

    /** 1.6.1: returns a copy of {@code stack} carrying the used marker. */
    public static ItemStack markUsed(ItemStack stack) {
        ItemStack copy = stack.copy();
        CustomData data = copy.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        tag.putBoolean(USED_KEY, true);
        copy.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return copy;
    }

    /** 1.6.1: strips the used marker from an item taken out of the backpack (defensive). */
    public static ItemStack clearUsed(ItemStack stack) {
        if (!isUsed(stack)) {
            return stack;
        }
        ItemStack copy = stack.copy();
        CustomData data = copy.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return copy;
        }
        CompoundTag tag = data.copyTag();
        tag.remove(USED_KEY);
        if (tag.isEmpty()) {
            copy.remove(DataComponents.CUSTOM_DATA);
        } else {
            copy.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return copy;
    }

    /**
     * 1.4.0 whitelist: TLM's HEAL_MEAL list, evaluated with the same {@code canMaidEat} call TLM
     * uses for a real hand. The virtual hand is the off hand, so that is the hand passed here.
     */
    public static boolean isAllowed(EntityMaid maid, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        List<IMaidMeal> meals = MaidMealManager.getMaidMeals(MaidMealType.HEAL_MEAL);
        if (meals == null) {
            return false;
        }
        for (IMaidMeal meal : meals) {
            if (meal.canMaidEat(maid, stack, InteractionHand.OFF_HAND)) {
                return true;
            }
        }
        return false;
    }
}
