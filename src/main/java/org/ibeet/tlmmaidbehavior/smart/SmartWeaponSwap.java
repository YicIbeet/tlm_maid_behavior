package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.item.CrossbowItem;
import org.ibeet.tlmmaidbehavior.ai.AmmoCache;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.WeaponSwap;

/**
 * Safe main-hand switching for Smart Combat.
 *
 * <p>Never swap while an item is in use (bow draw, crossbow charge, trident charge, shield, food,
 * potion). A charged crossbow is also kept until it fires, up to
 * {@code charged_crossbow_wait_ticks}; after that the swap is allowed and the charge stays on the
 * stack in the backpack.
 */
public final class SmartWeaponSwap {
    private SmartWeaponSwap() {
    }

    public static boolean ensure(EntityMaid maid, SmartWeaponPlan plan, int chargedSince) {
        if (plan == null || plan.category() == WeaponCategory.NONE || plan.stack().isEmpty()) {
            return false;
        }
        if (WeaponSwap.matchesMainHand(maid, plan.stack())) {
            return false;
        }
        if (!canSwap(maid, chargedSince)) {
            return false;
        }
        boolean swapped = WeaponSwap.swapIntoMainHand(maid, plan.stack());
        if (swapped) {
            AmmoCache.invalidate(maid);
        }
        return swapped;
    }

    public static boolean canSwap(EntityMaid maid, int chargedSince) {
        if (maid == null || !maid.isAlive()) {
            return false;
        }
        if (maid.isUsingItem() || maid.isBlocking()) {
            return false;
        }
        if (CrossbowItem.isCharged(maid.getMainHandItem())) {
            int wait = MaidBehaviorConfig.SMART_CHARGED_CROSSBOW_WAIT_TICKS.get();
            if (chargedSince < 0 || maid.tickCount - chargedSince < wait) {
                return false;
            }
        }
        return true;
    }
}
