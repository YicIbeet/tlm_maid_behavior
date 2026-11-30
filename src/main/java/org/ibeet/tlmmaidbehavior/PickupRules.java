package org.ibeet.tlmmaidbehavior;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidPickupEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.ibeet.tlmmaidbehavior.ai.PickupChainState;
import org.ibeet.tlmmaidbehavior.mixin.EntityMaidArrowInvoker;

/**
 * 1.0.1 pickup destination: the backpack only, never the hands.
 *
 * <p>TLM's default {@code EntityMaid#pickupItem} inserts into {@code getAvailableInv(false)},
 * whose wrapper order is backpack first and hands second. That is why a full backpack still gets
 * the empty hand filled. We cancel TLM's insertion and redo it against {@code
 * getAvailableBackpackInv()} while preserving TLM's stacking semantics:
 * <ul>
 *   <li>item entities: insert as much as fits, leave the remainder on the ground;</li>
 *   <li>arrows: only when the complete stack fits (TLM's original all-or-nothing rule).</li>
 * </ul>
 *
 * <p>The same event is also used by {@code MaidPickupEntitiesSensor} in simulate mode, so a full
 * backpack makes the item invisible to the pickup task and the maid does not walk towards it.
 */
public final class PickupRules {
    private PickupRules() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onItemPickupPre(MaidPickupEvent.ItemResultPre event) {
        if (event.isCanceled()) {
            return; // another mod already decided
        }
        EntityMaid maid = event.getMaid();
        if (maid.level().isClientSide()) {
            return;
        }
        ItemEntity item = event.getEntityItem();
        if (item == null || !item.isAlive() || item.hasPickUpDelay()) {
            finish(event, false);
            return;
        }
        ItemStack stack = item.getItem();
        if (stack.isEmpty()) {
            finish(event, false);
            return;
        }
        // 1.3.12: TLM's own pickupItem rejects the backpack blacklist / items that cannot fit in
        // a container (e.g. shulker boxes). Our replacement insert must apply the same rule.
        if (!EntityMaid.canInsertItem(stack)) {
            finish(event, false);
            return;
        }
        ItemStack remainder = insertBackpack(maid, stack, event.isSimulate());
        int moved = stack.getCount() - remainder.getCount();
        if (moved <= 0) {
            finish(event, false);
            return;
        }
        if (event.isSimulate()) {
            finish(event, true);
            return;
        }

        // 1.2.2: chain only counts pickups of the entity the maid was walking to.
        PickupChainState.onPickedUp(maid, item);

        ItemStack left = stack.copy();
        left.shrink(moved);
        if (left.isEmpty()) {
            item.discard();
        } else {
            item.setItem(left);
        }
        maid.tryPlayMaidPickupSound();
        // TLM posts this itself in the normal path; our path cancelled it, so post the same event.
        NeoForge.EVENT_BUS.post(new MaidPickupEvent.ItemResultPost(maid, stack.copyWithCount(moved)));
        finish(event, true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onArrowPickup(MaidPickupEvent.ArrowResult event) {
        if (event.isCanceled()) {
            return;
        }
        EntityMaid maid = event.getMaid();
        if (maid.level().isClientSide()) {
            return;
        }
        AbstractArrow arrow = event.getArrow();
        if (arrow == null || !arrow.isAlive() || arrow.shakeTime > 0
                || arrow.pickup != AbstractArrow.Pickup.ALLOWED) {
            finish(event, false);
            return;
        }
        ItemStack stack = ((EntityMaidArrowInvoker) maid).tlm$getArrowFromEntity(arrow);
        if (stack.isEmpty()) {
            finish(event, false);
            return;
        }
        // Preserve TLM's arrow rule: the whole stack must fit, otherwise no pickup.
        ItemStack remainder = insertBackpack(maid, stack, true);
        if (!remainder.isEmpty()) {
            finish(event, false);
            return;
        }
        if (event.isSimulate()) {
            finish(event, true);
            return;
        }
        ItemStack actualRemainder = insertBackpack(maid, stack, false);
        if (!actualRemainder.isEmpty()) {
            finish(event, false);
            return;
        }
        PickupChainState.onPickedUp(maid, arrow);
        maid.take(arrow, 1);
        arrow.discard();
        maid.tryPlayMaidPickupSound();
        finish(event, true);
    }

    private static ItemStack insertBackpack(EntityMaid maid, ItemStack stack, boolean simulate) {
        return ItemHandlerHelper.insertItemStacked(
                maid.getAvailableBackpackInv(), stack.copy(), simulate);
    }

    private static void finish(MaidPickupEvent event, boolean allow) {
        event.setCanPickup(allow);
        event.setCanceled(true);
    }
}
