package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemHakureiGohei;
import com.github.tartaricacid.touhoulittlemaid.util.ItemsUtil;
import java.util.function.Predicate;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * General-combat fill-only equipment helper.
 *
 * <p>General Combat deliberately does <b>not</b> choose weapons tactically. It only fills an empty
 * or unusable main hand, plus one special case: when the main hand is a pickaxe / hoe / shovel, it
 * compares that tool against backpack melee weapons by damage, then attack speed, then type. A real
 * weapon in the main hand is never replaced. Distance switching, upgrades and deliberate type swaps
 * belong to the future Smart Combat task.
 */
public final class GeneralAutoEquip {
    private static final double EPS = 1.0E-4;

    private GeneralAutoEquip() {
    }

    public static void ensure(EntityMaid maid) {
        if (!MaidBehaviorConfig.AUTO_EQUIP_WEAPON.get() || maid.isUsingItem()) {
            return;
        }
        ItemStack main = maid.getMainHandItem();
        if (isProperWeapon(main) || isSuitableRanged(maid, main) || isGohei(main)) {
            return;
        }

        // 1.10.2: one lazy backpack pass feeds every branch below (was up to three passes).
        BackpackWeapons weapons = BackpackWeapons.forMaid(maid);
        if (WeaponRank.isTool(main)) {
            if (!MaidBehaviorConfig.GENERAL_TOOL_COMPARE.get()) {
                return;
            }
            ItemStack best = weapons.melee();
            if (!best.isEmpty() && isBetter(maid, best, main)) {
                WeaponSwap.swapIntoMainHand(maid, best);
            }
            return;
        }

        ItemStack best = weapons.melee();
        if (!best.isEmpty()) {
            WeaponSwap.swapIntoMainHand(maid, best);
            return;
        }
        ItemStack bow = weapons.bow();
        if (!bow.isEmpty()) {
            WeaponSwap.swapIntoMainHand(maid, bow);
            return;
        }
        ItemStack crossbow = weapons.crossbow();
        if (!crossbow.isEmpty()) {
            WeaponSwap.swapIntoMainHand(maid, crossbow);
        }
    }

    /** Real melee weapon: attack damage, not a tool, not a bow/crossbow, not a gohei. */
    public static boolean isProperWeapon(ItemStack stack) {
        return !stack.isEmpty()
                && attackDamage(stack) > 0.0
                && !WeaponRank.isTool(stack)
                && !(stack.getItem() instanceof BowItem)
                && !(stack.getItem() instanceof CrossbowItem)
                && !isGohei(stack);
    }

    /**
     * 1.10.1: the one "can this bow / crossbow be used right now" predicate. General Combat's
     * fill-only equip and Smart Combat's candidate scan both call it.
     */
    public static boolean canUseRanged(EntityMaid maid, ItemStack stack) {
        if (stack.getItem() instanceof BowItem) {
            return hasAmmo(maid, stack);
        }
        if (stack.getItem() instanceof CrossbowItem) {
            return maid.getOffhandItem().getItem() instanceof FireworkRocketItem
                    || hasAmmo(maid, stack);
        }
        return false;
    }

    /** Kept for the existing General Combat call sites. */
    public static boolean isSuitableRanged(EntityMaid maid, ItemStack stack) {
        return canUseRanged(maid, stack);
    }

    /**
     * 1.9.3: the maid is in the middle of a ranged use action (bow draw, crossbow load, trident
     * charge, gohei). Food and potions are not ranged charges. Shared by the shield emergency and
     * the smart-combat close-range cancel so both read the same rule.
     */
    public static boolean isRangedCharge(EntityMaid maid) {
        return maid != null && maid.isUsingItem() && isRangedChargeItem(maid.getUseItem());
    }

    public static boolean isRangedChargeItem(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem
                || stack.getItem() instanceof TridentItem
                || isGohei(stack);
    }

    public static boolean isGohei(ItemStack stack) {
        return ItemHakureiGohei.isGohei(stack);
    }

    public static boolean isMeleeCandidate(ItemStack stack) {
        return attackDamage(stack) > 0.0
                && !(stack.getItem() instanceof BowItem)
                && !(stack.getItem() instanceof CrossbowItem)
                && !isGohei(stack);
    }

    /** Damage first, attack speed second, type rank third (sword &gt; trident &gt; axe &gt; other &gt; tool). */
    public static boolean isBetter(EntityMaid maid, ItemStack candidate, ItemStack current) {
        double damageDiff = attackDamage(candidate) - attackDamage(current);
        if (Math.abs(damageDiff) > EPS) {
            return damageDiff > 0.0;
        }
        double speedDiff = attackSpeed(maid, candidate) - attackSpeed(maid, current);
        if (Math.abs(speedDiff) > EPS) {
            return speedDiff > 0.0;
        }
        return WeaponRank.rank(candidate) < WeaponRank.rank(current);
    }

    public static double attackDamage(ItemStack stack) {
        double sum = 0.0;
        if (stack.isEmpty()) {
            return sum;
        }
        for (ItemAttributeModifiers.Entry entry : stack.getAttributeModifiers().modifiers()) {
            if (entry.attribute().is(Attributes.ATTACK_DAMAGE) && entry.slot().test(EquipmentSlot.MAINHAND)) {
                sum += entry.modifier().amount();
            }
        }
        return sum;
    }

    /**
     * Effective main-hand attack speed for this maid with the candidate in hand.
     * Vanilla uses 4.0 as the base and applies ADD_VALUE, then ADD_MULTIPLIED_BASE,
     * then ADD_MULTIPLIED_TOTAL.
     */
    public static double attackSpeed(EntityMaid maid, ItemStack stack) {
        AttributeInstance attribute = maid.getAttribute(Attributes.ATTACK_SPEED);
        double base = attribute == null ? 4.0 : attribute.getBaseValue();
        double add = 0.0;
        double mulBase = 0.0;
        double mulTotal = 1.0;
        for (ItemAttributeModifiers.Entry entry : stack.getAttributeModifiers().modifiers()) {
            if (!entry.attribute().is(Attributes.ATTACK_SPEED) || !entry.slot().test(EquipmentSlot.MAINHAND)) {
                continue;
            }
            AttributeModifier modifier = entry.modifier();
            switch (modifier.operation()) {
                case ADD_VALUE -> add += modifier.amount();
                case ADD_MULTIPLIED_BASE -> mulBase += modifier.amount();
                case ADD_MULTIPLIED_TOTAL -> mulTotal *= 1.0 + modifier.amount();
            }
        }
        return (base + add + base * mulBase) * mulTotal;
    }

    public static boolean hasAmmo(EntityMaid maid, ItemStack weaponStack) {
        if (MaidBehaviorConfig.hiddenAmmo()) {
            return true;
        }
        if (!(weaponStack.getItem() instanceof ProjectileWeaponItem weapon)) {
            return false;
        }
        Predicate<ItemStack> supported = weapon.getAllSupportedProjectiles();
        CombinedInvWrapper inv = maid.getAvailableInv(true);
        return ItemsUtil.findStackSlot(inv, supported) >= 0;
    }

    /** Take a shield from the backpack into the empty off hand (General Combat only). */
    public static boolean ensureShield(EntityMaid maid) {
        if (!MaidBehaviorConfig.AUTO_EQUIP_SHIELD.get() || !maid.getOffhandItem().isEmpty()) {
            return false;
        }
        CombinedInvWrapper inv = maid.getAvailableBackpackInv();
        int slot = -1;
        for (int i = 0; i < inv.getSlots(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (!stack.isEmpty() && isShield(stack)) {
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
        maid.setItemInHand(InteractionHand.OFF_HAND, taken);
        return true;
    }

    /** Puts a shield back into the backpack (leftovers stay in the off hand). */
    public static void returnShield(EntityMaid maid) {
        ItemStack offHand = maid.getOffhandItem();
        if (offHand.isEmpty() || !isShield(offHand)) {
            return;
        }
        ItemStack remainder = ItemHandlerHelper.insertItemStacked(
                maid.getAvailableBackpackInv(), offHand.copy(), false);
        if (remainder.getCount() == offHand.getCount()) {
            return;
        }
        maid.setItemInHand(InteractionHand.OFF_HAND, remainder);
    }

    public static boolean isShield(ItemStack stack) {
        return !stack.isEmpty() && stack.canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }
}
