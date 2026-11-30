package org.ibeet.tlmmaidbehavior.general;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

/**
 * Melee weapon ordering for the general-combat fill logic.
 *
 * <p>Damage and attack speed are compared first; this rank is only the third key.
 * Order: sword &gt; trident &gt; axe &gt; other melee &gt; pickaxe / hoe / shovel.
 * Bows, crossbows and gohei are not part of this ranking.
 */
public final class WeaponRank {
    public static final int SWORD = 0;
    public static final int TRIDENT = 1;
    public static final int AXE = 2;
    public static final int OTHER = 3;
    public static final int TOOL = 4;

    private WeaponRank() {
    }

    public static boolean isTool(ItemStack stack) {
        return stack.is(ItemTags.PICKAXES)
                || stack.is(ItemTags.HOES)
                || stack.is(ItemTags.SHOVELS)
                || stack.getItem() instanceof PickaxeItem
                || stack.getItem() instanceof HoeItem
                || stack.getItem() instanceof ShovelItem;
    }

    public static boolean isSword(ItemStack stack) {
        return stack.is(ItemTags.SWORDS) || stack.getItem() instanceof SwordItem;
    }

    public static boolean isTrident(ItemStack stack) {
        return stack.getItem() instanceof TridentItem;
    }

    public static boolean isAxe(ItemStack stack) {
        return stack.is(ItemTags.AXES) || stack.getItem() instanceof AxeItem;
    }

    public static int rank(ItemStack stack) {
        if (isSword(stack)) {
            return SWORD;
        }
        if (isTrident(stack)) {
            return TRIDENT;
        }
        if (isAxe(stack)) {
            return AXE;
        }
        if (isTool(stack)) {
            return TOOL;
        }
        return OTHER;
    }
}
