package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

/**
 * 1.10.2: one backpack walk collecting every weapon candidate the combat tasks may need.
 *
 * <p>General Combat's fill-only equip used to walk the backpack up to three times per rescan
 * (best melee, then the first usable bow, then the first usable crossbow) and every walk read item
 * attribute modifiers. This class keeps the same winners - the damage-ranked best melee and the
 * first usable bow / crossbow in backpack order - from a single pass.
 *
 * <p>The main hand is deliberately excluded: General Combat only fills an empty / unusable main
 * hand, and its tool comparison measures the backpack against the held tool. Smart Combat seeds its
 * own candidates from the main hand and uses this class for the backpack part only.
 *
 * <p>Lazy on purpose: the fields are filled on the first accessor call, so a caller that only needs
 * one category still pays exactly one scan.
 */
public final class BackpackWeapons {
    private final EntityMaid maid;
    private boolean scanned;
    private ItemStack melee = ItemStack.EMPTY;
    private ItemStack trident = ItemStack.EMPTY;
    private ItemStack bow = ItemStack.EMPTY;
    private ItemStack crossbow = ItemStack.EMPTY;

    private BackpackWeapons(EntityMaid maid) {
        this.maid = maid;
    }

    public static BackpackWeapons forMaid(EntityMaid maid) {
        return new BackpackWeapons(maid);
    }

    /** Best melee candidate in the backpack (tools ranked last, tridents included). */
    public ItemStack melee() {
        this.scan();
        return this.melee;
    }

    /** Best trident in the backpack (Smart Combat prefers a trident already in the main hand). */
    public ItemStack trident() {
        this.scan();
        return this.trident;
    }

    /** First usable bow in backpack order, or {@link ItemStack#EMPTY}. */
    public ItemStack bow() {
        this.scan();
        return this.bow;
    }

    /** First usable crossbow in backpack order, or {@link ItemStack#EMPTY}. */
    public ItemStack crossbow() {
        this.scan();
        return this.crossbow;
    }

    private void scan() {
        if (this.scanned) {
            return;
        }
        this.scanned = true;
        CombinedInvWrapper inv = this.maid.getAvailableBackpackInv();
        for (int i = 0; i < inv.getSlots(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (GeneralAutoEquip.isMeleeCandidate(stack)
                    && (this.melee.isEmpty()
                        || GeneralAutoEquip.isBetter(this.maid, stack, this.melee))) {
                this.melee = stack;
            }
            if (stack.getItem() instanceof TridentItem
                    && (this.trident.isEmpty()
                        || GeneralAutoEquip.isBetter(this.maid, stack, this.trident))) {
                this.trident = stack;
            }
            if (this.bow.isEmpty()
                    && stack.getItem() instanceof BowItem
                    && GeneralAutoEquip.canUseRanged(this.maid, stack)) {
                this.bow = stack;
            }
            if (this.crossbow.isEmpty()
                    && stack.getItem() instanceof CrossbowItem
                    && GeneralAutoEquip.canUseRanged(this.maid, stack)) {
                this.crossbow = stack;
            }
        }
    }
}
