package org.ibeet.tlmmaidbehavior.smart;

import net.minecraft.world.item.ItemStack;

/**
 * One weapon decision.
 *
 * @param category desired category
 * @param stack    the stack that should be in the main hand ({@link ItemStack#EMPTY} for NONE)
 * @param keep     true when the current main hand is already the right stack / no swap is needed
 * @param reason   short diagnostic reason
 */
public record SmartWeaponPlan(WeaponCategory category, ItemStack stack, boolean keep, String reason) {
    public static final SmartWeaponPlan NONE =
            new SmartWeaponPlan(WeaponCategory.NONE, ItemStack.EMPTY, true, "none");

    /**
     * No line of sight: keep the current weapon / mode and let the no-sight position task walk in.
     * This is deliberately a NONE plan so no main-hand swap happens.
     */
    public static final SmartWeaponPlan NO_SIGHT =
            new SmartWeaponPlan(WeaponCategory.NONE, ItemStack.EMPTY, true, "no-sight");
}
