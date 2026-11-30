package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.util.ItemsUtil;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.inventory.HiddenAmmoHandler;

/**
 * Ammo selection for maids.
 *
 * <p>1.3.0 moves the hidden-arrow / infinite-arrow rules into the shared ammo paths:
 * {@code TaskBowAttack#getArrow} (bow, including general combat) and
 * {@code EntityMaid#getProjectile} (crossbow). This class only implements the selection order:
 * TLM's slot order (off hand, then backpack index), skipping backpack plain arrows and continuing
 * to the first special arrow / off-hand plain arrow, falling back to the hidden slot. Anything
 * that must not consume a real stack is handed out as a copy.
 */
public final class AutoAmmo {
    private AutoAmmo() {
    }

    /** True for a plain {@code minecraft:arrow} stack (hidden or not). */
    public static boolean isPlainArrow(ItemStack stack) {
        return !stack.isEmpty() && stack.is(Items.ARROW);
    }

    /** True for the single marked arrow kept in the hidden slot. */
    public static boolean isHiddenArrow(ItemStack stack) {
        if (!stack.is(Items.ARROW)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(HiddenAmmoHandler.NBT_KEY);
    }

    /** The hidden slot index, or -1 when the hidden slot is not present. */
    public static int findHiddenSlot(CombinedInvWrapper inv) {
        for (int i = 0; i < inv.getSlots(); i++) {
            if (isHiddenArrow(inv.getStackInSlot(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Ammo for the crossbow charge path. Mirrors the bow rule: a plain arrow selected from a real
     * slot (or the hidden slot) is returned as a copy, so {@code ProjectileWeaponItem.useAmmo}
     * cannot consume the real stack; special arrows are returned as the real stack and consumed.
     */
    public static ItemStack pickAmmo(EntityMaid maid) {
        ItemStack mainHand = maid.getMainHandItem();
        if (!(mainHand.getItem() instanceof ProjectileWeaponItem weapon)) {
            return ItemStack.EMPTY;
        }
        CombinedInvWrapper inv = maid.getAvailableInv(true);
        int slot = findPreferredSlot(maid, inv, weapon.getAllSupportedProjectiles());
        if (slot < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = inv.getStackInSlot(slot);
        if (isHiddenArrow(stack) || (isPlainArrow(stack) && MaidBehaviorConfig.infiniteAmmo())) {
            return stack.copy();
        }
        return stack;
    }

    /**
     * TLM's slot order with one change: plain arrows in backpack slots are skipped and the scan
     * continues, so a later special arrow is still used. Off-hand plain arrows and special arrows
     * are returned directly. Only when no usable real arrow exists does the hidden slot win.
     *
     * <p>When {@code ammo_mode} is not {@code unlimited} (or the hidden slot is absent) this is
     * exactly {@link ItemsUtil#findStackSlot}.
     */
    public static int findPreferredSlot(EntityMaid maid, CombinedInvWrapper inv,
                                        Predicate<ItemStack> supported) {
        int first = ItemsUtil.findStackSlot(inv, supported);
        if (!MaidBehaviorConfig.hiddenAmmo()) {
            return first;
        }
        int hidden = findHiddenSlot(inv);
        if (hidden < 0 || !supported.test(inv.getStackInSlot(hidden))) {
            return first;
        }
        int handSlots = maid.getHandsInvWrapper().getSlots();
        for (int i = 0; i < inv.getSlots(); i++) {
            if (i == hidden) {
                continue;
            }
            ItemStack stack = inv.getStackInSlot(i);
            if (!supported.test(stack)) {
                continue;
            }
            if (i >= handSlots && isPlainArrow(stack)) {
                continue; // skip backpack plain arrows, keep scanning
            }
            return i; // off-hand plain arrow or any special arrow
        }
        return hidden;
    }
}
