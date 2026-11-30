package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.GeneralAutoEquip;
import org.ibeet.tlmmaidbehavior.general.WeaponSwap;

/**
 * Smart Combat weapon planner.
 *
 * <p>Switch thresholds:
 * <ul>
 *   <li>at or inside {@code melee_switch_range} (default 4): melee;</li>
 *   <li>above {@code ranged_switch_range} (default 8): bow / crossbow;</li>
 *   <li>between them: keep the current category (the 1.9.0 "always melee at 8" behaviour is gone);</li>
 *   <li>no line of sight: keep the current weapon and walk in (no swap);</li>
 *   <li>a trident still switches to melee at {@code ranged_switch_range}, because it is only
 *       thrown outside that distance;</li>
 *   <li>beyond {@code ranged_switch_range} and in water: trident (unless
 *       {@code trident_water_only} is off).</li>
 * </ul>
 *
 * <p>A suitable in-hand weapon is kept. The planner only switches categories, plus the one case of
 * replacing a held tool with a real melee weapon.
 *
 * <p>1.9.3: the backpack is scanned once through {@link SmartWeaponCandidates} instead of once per
 * candidate type, and the scan only happens when the plan actually needs a backpack candidate.
 */
public final class SmartWeaponPlanner {
    private SmartWeaponPlanner() {
    }

    public static SmartWeaponPlan plan(EntityMaid maid, LivingEntity target, WeaponCategory current) {
        if (target == null || !target.isAlive()) {
            return SmartWeaponPlan.NONE;
        }

        double distance = maid.distanceTo(target);
        double meleeAt = MaidBehaviorConfig.SMART_MELEE_SWITCH_RANGE.get();
        double rangedAt = Math.max(meleeAt + 0.01,
                MaidBehaviorConfig.SMART_RANGED_SWITCH_RANGE.get());
        SmartWeaponCandidates candidates = SmartWeaponCandidates.forMaid(maid);

        boolean melee;
        if (current == null || current == WeaponCategory.NONE) {
            if (distance <= meleeAt) {
                melee = true;
            } else if (distance > rangedAt) {
                melee = false;
            } else {
                // No current category in the 4~8 band: prefer ranged if one is actually usable,
                // otherwise close in. The normal case (a live mode) never reaches this branch.
                melee = !candidates.hasRanged(MaidBehaviorConfig.SMART_PREFER_CROSSBOW.get());
            }
        } else if (current == WeaponCategory.MELEE || current == WeaponCategory.TRIDENT) {
            // A trident cannot throw inside ranged_switch_range, so it switches to melee there.
            melee = distance <= rangedAt;
        } else {
            // Bow / crossbow / gohei stay ranged until the target is really close.
            melee = distance <= meleeAt;
        }
        if (melee) {
            return meleePlan(maid, candidates);
        }

        // No line of sight: keep the current weapon and walk in. The position task for ranged modes
        // uses rangedNoSight, so no main-hand swap happens just because LOS was briefly lost.
        if (!maid.canSee(target)) {
            return SmartWeaponPlan.NO_SIGHT;
        }

        boolean tridentAllowed = distance > rangedAt
                && (!MaidBehaviorConfig.SMART_TRIDENT_WATER_ONLY.get()
                    || target.isInWaterOrBubble());
        if (tridentAllowed) {
            ItemStack trident = candidates.trident();
            if (!trident.isEmpty()) {
                return WeaponSwap.matchesMainHand(maid, trident)
                        ? keep(WeaponCategory.TRIDENT, trident, "keep-trident")
                        : swap(WeaponCategory.TRIDENT, trident, "water-trident");
            }
        }

        // A gohei is never auto-equipped, but one already in the main hand is kept at range.
        ItemStack main = maid.getMainHandItem();
        if (GeneralAutoEquip.isGohei(main)) {
            return keep(WeaponCategory.DANMAKU, main, "keep-danmaku");
        }

        SmartWeaponPlan ranged = rangedPlan(maid, candidates);
        if (ranged != null) {
            return ranged;
        }
        return meleePlan(maid, candidates);
    }

    private static SmartWeaponPlan meleePlan(EntityMaid maid, SmartWeaponCandidates candidates) {
        ItemStack main = maid.getMainHandItem();
        if (GeneralAutoEquip.isProperWeapon(main)) {
            return keep(WeaponCategory.MELEE, main, "keep-melee");
        }
        ItemStack best = candidates.melee();
        if (!best.isEmpty()) {
            return WeaponSwap.matchesMainHand(maid, best)
                    ? keep(WeaponCategory.MELEE, best, "keep-melee")
                    : swap(WeaponCategory.MELEE, best, "best-melee");
        }
        SmartWeaponPlan ranged = rangedPlan(maid, candidates);
        if (ranged != null) {
            return ranged;
        }
        if (GeneralAutoEquip.isGohei(main)) {
            return keep(WeaponCategory.DANMAKU, main, "keep-danmaku-fallback");
        }
        return SmartWeaponPlan.NONE;
    }

    private static SmartWeaponPlan rangedPlan(EntityMaid maid, SmartWeaponCandidates candidates) {
        ItemStack main = maid.getMainHandItem();
        if (isRangedHand(main) && canUseRanged(maid, main)) {
            return keep(WeaponCategory.RANGED, main, "keep-ranged");
        }
        ItemStack best = candidates.ranged(MaidBehaviorConfig.SMART_PREFER_CROSSBOW.get());
        if (!best.isEmpty()) {
            return swap(WeaponCategory.RANGED, best, "best-ranged");
        }
        return null;
    }

    private static boolean isRangedHand(ItemStack stack) {
        return stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem;
    }

    private static boolean canUseRanged(EntityMaid maid, ItemStack stack) {
        return SmartWeaponCandidates.canUseRanged(maid, stack);
    }

    private static SmartWeaponPlan keep(WeaponCategory category, ItemStack stack, String reason) {
        return new SmartWeaponPlan(category, stack, true, reason);
    }

    private static SmartWeaponPlan swap(WeaponCategory category, ItemStack stack, String reason) {
        return new SmartWeaponPlan(category, stack, false, reason);
    }
}
