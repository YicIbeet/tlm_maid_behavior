package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.api.bauble.IMaidBauble;
import com.github.tartaricacid.touhoulittlemaid.api.task.meal.IMaidMeal;
import com.github.tartaricacid.touhoulittlemaid.api.task.meal.MaidMealType;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.meal.MaidMealManager;
import com.github.tartaricacid.touhoulittlemaid.network.NetworkHandler;
import com.github.tartaricacid.touhoulittlemaid.network.message.SpawnParticlePackage;
import com.github.tartaricacid.touhoulittlemaid.util.HandUtils;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.inventory.ExtraHandHandler;

/**
 * 1.4.0: heal-meal takeover using the hidden extra hand.
 *
 * <p>Priority (user 2026-11-05): a heal meal in the main / off hand always wins and stays with
 * TLM's original real-hand path. Only when neither hand has one is exactly one heal meal taken
 * from the backpack into the extra hand and used with the virtual off-hand use.
 *
 * <p>A leftover item in the extra hand is never reused directly: 1.6.3 settles it — a used
 * (tagged) leftover is trash and is deleted, an untouched one goes back to the backpack — but only
 * once a replacement has actually been taken from the backpack. A real-hand meal (skip-hands) and
 * an empty backpack (no replacement) are not uses, so they leave the trash alone. 1.7.0 adds the
 * last resort: when nothing else is usable, the trash itself is eaten (not consumed, no container)
 * while {@code [meal] trash_fallback} is on. 1.7.1 throttles the {@code empty} line (one per
 * consecutive "nothing to eat" streak, the streak length is appended to the next success line).
 * Work / home meals never touch the extra hand.
 */
public final class ExtraHandMeal {
    /** 1.7.1: consecutive "nothing to eat" attempts, only to keep the log from spamming. */
    private static final Map<UUID, Integer> EMPTY_STREAK = new ConcurrentHashMap<>();

    private ExtraHandMeal() {
    }

    /**
     * Called at {@code MaidHealSelfTask#start} HEAD.
     *
     * @return {@code true} when the extra-hand path took over and TLM's start must be cancelled
     */
    public static boolean tryStart(ServerLevel level, EntityMaid maid) {
        if (!MaidBehaviorConfig.MEAL_EXTRA_HAND.get() || maid.level().isClientSide()) {
            return false;
        }
        if (maid.isUsingItem()) {
            return false;
        }

        ExtraHandHandler handler = ExtraHandState.handler(maid);

        // 1) Real hands win. This is TLM's own HEAL_MEAL list and canMaidEat call. A real-hand meal
        //    is not an extra-hand use, so the 1.6.3 rule leaves the extra-hand trash untouched.
        if (hasHealMealInHands(maid)) {
            log(maid, "skip-hands" + emptySuffix(maid));
            return false;
        }

        // 2) Neither hand: take exactly one item from the backpack first. The previous leftover is
        //    settled only once the replacement is in hand (1.6.3), so a failed attempt (nothing
        //    edible in the backpack) keeps the trash instead of deleting it for nothing.
        //    1.7.0: if the backpack has nothing either, the tagged trash is the last resort and is
        //    used as-is (no settle, no fill, no consume, no container).
        Fill fill = takeOneFromBackpack(maid);
        ItemStack item;
        boolean trash = false;
        if (fill != null) {
            ExtraHandState.settleSlot(maid, "stale");
            handler.setStackInSlot(0, fill.stack());
            log(maid, "fill slot=" + fill.slot() + " item=" + fill.stack().getItem()
                    + " count=1" + emptySuffix(maid));
            item = fill.stack();
        } else if (MaidBehaviorConfig.MEAL_TRASH_FALLBACK.get()
                && isUsableTrash(maid, handler.getStackInSlot(0))) {
            item = handler.getStackInSlot(0);
            trash = true;
            log(maid, "trash-use item=" + item.getItem() + emptySuffix(maid));
        } else {
            // 1.7.1: only the first "nothing to eat" attempt of a streak is logged; the count is
            // reported on the next success line (see emptySuffix).
            if (EMPTY_STREAK.merge(maid.getUUID(), 1, Integer::sum) == 1) {
                log(maid, "empty");
            }
            return false;
        }

        // 3) Match TLM's onMaidEat order: bauble event, then start use, then heal roll + particle.
        fireMaidBaubleEat(maid, item);
        ExtraHandState.begin(maid, item, trash);
        applyHeal(maid, item);

        // The takeover cancels TLM's RETURN injections, so do their work here.
        MealLockState.beginVirtual(maid);
        HealMealState.begin(maid);
        log(maid, "start item=" + item.getItem() + " ticks=" + item.getUseDuration(maid));
        return true;
    }

    /** TLM's heal-meal hand check, in the same MAIN -> OFF order and with the same call. */
    private static boolean hasHealMealInHands(EntityMaid maid) {
        List<IMaidMeal> meals = MaidMealManager.getMaidMeals(MaidMealType.HEAL_MEAL);
        if (meals == null || meals.isEmpty()) {
            return false;
        }
        for (InteractionHand hand : HandUtils.NATIVE_HANDS) {
            ItemStack stack = maid.getItemInHand(hand);
            if (stack.isEmpty()) {
                continue;
            }
            for (IMaidMeal meal : meals) {
                if (meal.canMaidEat(maid, stack, hand)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 1.6.3: take one allowed item from the backpack and return it; the extra-hand slot is not
     * touched here, so a failed attempt can leave the previous trash in place.
     *
     * @return the extracted item plus its backpack slot, or {@code null} when nothing is edible
     */
    private static Fill takeOneFromBackpack(EntityMaid maid) {
        CombinedInvWrapper backpack = maid.getAvailableBackpackInv();
        for (int i = 0; i < backpack.getSlots(); i++) {
            ItemStack candidate = backpack.getStackInSlot(i);
            if (candidate.isEmpty() || !ExtraHandHandler.isAllowed(maid, candidate)) {
                continue;
            }
            ItemStack extracted = backpack.extractItem(i, 1, false);
            if (extracted.isEmpty()) {
                continue;
            }
            return new Fill(i, ExtraHandHandler.clearUsed(extracted));
        }
        return null;
    }

    private record Fill(int slot, ItemStack stack) {
    }

    /**
     * 1.7.0: the tagged stack may be used as the meal only when it is still a heal meal for this
     * maid. Anything else (untagged leftover, potion trash) is not a meal.
     */
    private static boolean isUsableTrash(EntityMaid maid, ItemStack stack) {
        return !stack.isEmpty()
                && ExtraHandHandler.isUsed(stack)
                && ExtraHandHandler.isAllowed(maid, stack);
    }

    /**
     * 1.7.1: clear the "nothing to eat" streak, returning it as a log suffix for the next success
     * line ({@code " (after N empty)"}) or an empty string when there was no streak.
     */
    private static String emptySuffix(EntityMaid maid) {
        Integer count = EMPTY_STREAK.remove(maid.getUUID());
        return count == null || count <= 0 ? "" : " (after " + count + " empty)";
    }

    /** 1.7.1: drop the streak counter on death / load so it cannot leak or carry over. */
    public static void clearLogState(EntityMaid maid) {
        EMPTY_STREAK.remove(maid.getUUID());
    }

    private static void fireMaidBaubleEat(EntityMaid maid, ItemStack food) {
        maid.getMaidBauble().fireEvent((IMaidBauble bauble, ItemStack baubleStack) -> {
            bauble.onMaidEat(maid, baubleStack, food, MaidMealType.HEAL_MEAL);
            return false;
        });
    }

    /** Mirrors {@code DefaultMaidHealSelfMeal#onMaidEat} (heal roll + HEAL particle). */
    private static void applyHeal(EntityMaid maid, ItemStack food) {
        FoodProperties properties = food.getFoodProperties(maid);
        if (properties == null) {
            return;
        }
        int nutrition = properties.nutrition();
        float saturation = properties.saturation();
        float total = nutrition + saturation;
        if (maid.getRandom().nextInt(5) < total) {
            float heal = Math.max(total / 5.0F, 1.0F);
            maid.heal(heal);
            NetworkHandler.sendToNearby(maid, new SpawnParticlePackage(
                    maid.getId(),
                    SpawnParticlePackage.Type.HEAL,
                    food.getUseDuration(maid)));
        }
    }

    private static void log(EntityMaid maid, String message) {
        if (!MaidBehaviorConfig.MEAL_EXTRA_HAND_LOG.get()) {
            return;
        }
        MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] extra-hand {}: maid={} tick={}",
                message, maid.getUUID().toString().substring(0, 8), maid.tickCount);
    }
}
