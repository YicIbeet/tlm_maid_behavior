package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import org.ibeet.tlmmaidbehavior.general.BackpackWeapons;
import org.ibeet.tlmmaidbehavior.general.GeneralAutoEquip;

/**
 * 1.9.3: one backpack walk collecting every weapon candidate the planner may need.
 *
 * <p>The planner used to walk the backpack up to four times per re-evaluation (best melee,
 * trident, crossbow, bow), and every walk read item attribute modifiers. This class keeps the same
 * winners - damage-ranked best melee / trident, and the first usable bow / crossbow in
 * main-hand-then-backpack order (the old {@code findRanged} returned the first match, not the
 * best) - from a single pass.
 *
 * <p>1.10.2: the main hand is seeded here and the backpack part is delegated to the shared
 * {@link BackpackWeapons} (General Combat's fill-only equip uses the same pass).
 *
 * <p>It is lazy on purpose: a melee maid whose main hand is already a proper weapon keeps it
 * without touching the backpack at all, so the common case stays as cheap as before 1.9.3.
 */
public final class SmartWeaponCandidates {
    private final EntityMaid maid;
    private boolean scanned;
    private ItemStack melee = ItemStack.EMPTY;
    private ItemStack trident = ItemStack.EMPTY;
    private ItemStack bow = ItemStack.EMPTY;
    private ItemStack crossbow = ItemStack.EMPTY;

    private SmartWeaponCandidates(EntityMaid maid) {
        this.maid = maid;
    }

    public static SmartWeaponCandidates forMaid(EntityMaid maid) {
        return new SmartWeaponCandidates(maid);
    }

    /** Best melee candidate in the main hand + backpack (tools included, ranked last). */
    public ItemStack melee() {
        this.scan();
        return this.melee;
    }

    /** Best trident; a trident in the main hand wins without comparing the backpack. */
    public ItemStack trident() {
        this.scan();
        return this.trident;
    }

    /**
     * First usable bow / crossbow in main-hand-then-backpack order, crossbow first when asked
     * ({@code [smart_combat].prefer_crossbow}, default true).
     */
    public ItemStack ranged(boolean crossbowFirst) {
        this.scan();
        ItemStack first = crossbowFirst ? this.crossbow : this.bow;
        if (!first.isEmpty()) {
            return first;
        }
        return crossbowFirst ? this.bow : this.crossbow;
    }

    public boolean hasRanged(boolean crossbowFirst) {
        return !ranged(crossbowFirst).isEmpty();
    }

    public static boolean canUseRanged(EntityMaid maid, ItemStack stack) {
        return GeneralAutoEquip.canUseRanged(maid, stack);
    }

    private void scan() {
        if (this.scanned) {
            return;
        }
        this.scanned = true;

        ItemStack main = this.maid.getMainHandItem();
        if (GeneralAutoEquip.isMeleeCandidate(main)) {
            this.melee = main;
        }
        boolean tridentInMain = main.getItem() instanceof TridentItem;
        if (tridentInMain) {
            this.trident = main;
        }
        if (main.getItem() instanceof BowItem && canUseRanged(this.maid, main)) {
            this.bow = main;
        }
        if (main.getItem() instanceof CrossbowItem && canUseRanged(this.maid, main)) {
            this.crossbow = main;
        }

        // 1.10.2: the backpack is walked once by the shared helper; the main hand is already seeded.
        BackpackWeapons backpack = BackpackWeapons.forMaid(this.maid);
        ItemStack bestMelee = backpack.melee();
        if (this.melee.isEmpty()) {
            this.melee = bestMelee;
        } else if (!bestMelee.isEmpty()
                && GeneralAutoEquip.isBetter(this.maid, bestMelee, this.melee)) {
            this.melee = bestMelee;
        }
        if (!tridentInMain) {
            this.trident = backpack.trident();
        }
        if (this.bow.isEmpty()) {
            this.bow = backpack.bow();
        }
        if (this.crossbow.isEmpty()) {
            this.crossbow = backpack.crossbow();
        }
    }
}
