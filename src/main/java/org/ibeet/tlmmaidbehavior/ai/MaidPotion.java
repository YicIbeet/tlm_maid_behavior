package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.api.task.meal.IMaidMeal;
import com.github.tartaricacid.touhoulittlemaid.api.task.meal.MaidMealType;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.meal.MaidMealManager;
import com.github.tartaricacid.touhoulittlemaid.event.maid.PotionItemUse;
import com.github.tartaricacid.touhoulittlemaid.util.HandUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

/**
 * 1.5.0 potion classification and inventory scan.
 *
 * <p>1.8.0: the effects that qualify a potion are configurable through
 * {@code [potion].healing_effects} (see {@link HealingEffects}). The item check is unchanged
 * (only {@code minecraft:potion} / {@code splash_potion} / {@code lingering_potion} with
 * {@code POTION_CONTENTS}); the classification is effect-based, so modded / data-pack effects
 * added to the list are covered too. A potion with any harmful effect is always rejected.
 *
 * <p>1.5.0 used potions without deducting them. 1.6.0 consumes them: {@link #consumeDrink} reuses
 * TLM's own {@code PotionItemUse} rule (1 potion -> 1 glass bottle), and the throw path consumes
 * the item in {@code PotionUse#throwPotion} (no bottle). An interrupted drink still returns the
 * potion untouched.
 */
public final class MaidPotion {
    public enum Kind {
        HEALING,
        REGENERATION
    }

    public enum Form {
        DRINK,
        SPLASH,
        LINGERING
    }

    /**
     * 1.7.0: {@code hand} is the potion source when it sits in a real hand ({@code slot = -1});
     * {@code null} means the backpack slot {@code slot}.
     *
     * <p>1.8.0: {@code matched} is the configured effect set that qualified this stack; the
     * REGENERATION "already active" check uses it (instant effects are never persistent, so
     * HEALING has nothing to skip).
     */
    public record Found(int slot, InteractionHand hand, ItemStack stack, Kind kind, Form form,
                        List<Holder<MobEffect>> matched) {
    }

    /** 1.7.0 scan entry: a real hand (slot = -1) or a backpack slot. */
    private record Source(int slot, InteractionHand hand, ItemStack stack) {
    }

    /** 1.8.0 classification result: the role plus the configured effects that matched. */
    private record Classification(Kind kind, List<Holder<MobEffect>> matched) {
    }

    private MaidPotion() {
    }

    public static boolean isPotion(ItemStack stack) {
        return !stack.isEmpty()
                && stack.get(DataComponents.POTION_CONTENTS) != null
                && (stack.is(Items.POTION)
                || stack.is(Items.SPLASH_POTION)
                || stack.is(Items.LINGERING_POTION));
    }

    public static Form form(ItemStack stack) {
        if (stack.is(Items.POTION)) {
            return Form.DRINK;
        }
        if (stack.is(Items.SPLASH_POTION)) {
            return Form.SPLASH;
        }
        if (stack.is(Items.LINGERING_POTION)) {
            return Form.LINGERING;
        }
        return null;
    }

    /** @return the potion kind, or {@code null} when it is not a configured healing potion. */
    public static Kind kind(ItemStack stack) {
        Classification classification = classify(stack);
        return classification == null ? null : classification.kind();
    }

    /**
     * 1.8.0: a stack qualifies when at least one {@code POTION_CONTENTS} effect is in
     * {@code [potion].healing_effects} and no effect is {@code HARMFUL}. Instant matches win over
     * duration matches (same priority as the old HEAL / REGENERATION split).
     */
    private static Classification classify(ItemStack stack) {
        if (!isPotion(stack)) {
            return null;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return null;
        }
        boolean instant = false;
        List<Holder<MobEffect>> matched = new ArrayList<>();
        for (MobEffectInstance effect : contents.getAllEffects()) {
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                return null;
            }
            if (!HealingEffects.matches(effect)) {
                continue;
            }
            matched.add(effect.getEffect());
            if (effect.getEffect().value().isInstantenous()) {
                instant = true;
            }
        }
        if (matched.isEmpty()) {
            return null;
        }
        return new Classification(instant ? Kind.HEALING : Kind.REGENERATION,
                List.copyOf(matched));
    }

    public static boolean isAllowed(ItemStack stack) {
        return kind(stack) != null;
    }

    /** True while the hidden extra hand is drinking a potion (the only potion "use" path). */
    public static boolean isDrinkingPotion(EntityMaid maid) {
        return ExtraHandState.isActive(maid) && isAllowed(maid.getUseItem());
    }

    /**
     * 1.6.0: consume one drink and return the glass bottle by reusing TLM's own
     * {@code PotionItemUse} listener. Only call for {@link Form#DRINK}; splash / lingering are
     * thrown and consumed by {@code PotionUse#throwPotion} (no bottle).
     *
     * <p>The listener shrinks {@code event.getItem()} and hands back the remainder / bottle via
     * {@code event.getResultStack()}; for a count-1 drink that is exactly one glass bottle.
     */
    public static ItemStack consumeDrink(EntityMaid maid, ItemStack stack, int useDuration) {
        LivingEntityUseItemEvent.Finish event =
                new LivingEntityUseItemEvent.Finish(maid, stack, useDuration, stack);
        PotionItemUse.onMaidPotionItemUse(event);
        return event.getResultStack();
    }

    /**
     * Same TLM heal-meal availability check as {@code MaidHealSelfTask}: hands first, then the
     * backpack, with {@code canMaidEat}; {@code enableEating = false} means "no usable meal".
     */
    public static boolean hasUsableHealMeal(EntityMaid maid) {
        if (maid.getTask() == null || !maid.getTask().enableEating(maid)) {
            return false;
        }
        // TLM's MaidHealSelfTask also requires at least 2 missing health.
        if (maid.getMaxHealth() - maid.getHealth() < 2.0F) {
            return false;
        }
        List<IMaidMeal> meals = MaidMealManager.getMaidMeals(MaidMealType.HEAL_MEAL);
        if (meals == null || meals.isEmpty()) {
            return false;
        }
        for (InteractionHand hand : HandUtils.NATIVE_HANDS) {
            ItemStack stack = maid.getItemInHand(hand);
            if (!stack.isEmpty() && canEatAny(meals, maid, stack, hand)) {
                return true;
            }
        }
        CombinedInvWrapper backpack = maid.getAvailableBackpackInv();
        for (int i = 0; i < backpack.getSlots(); i++) {
            ItemStack stack = backpack.getStackInSlot(i);
            if (!stack.isEmpty() && canEatAny(meals, maid, stack, InteractionHand.OFF_HAND)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 1.7.0: main hand -> off hand -> backpack. Hands are only a <b>source</b>: the potion is taken
     * out of the hand and the use itself still runs through the hidden extra hand.
     */
    private static List<Source> sources(EntityMaid maid) {
        List<Source> sources = new ArrayList<>();
        for (InteractionHand hand : HandUtils.NATIVE_HANDS) {
            ItemStack stack = maid.getItemInHand(hand);
            if (!stack.isEmpty()) {
                sources.add(new Source(-1, hand, stack));
            }
        }
        CombinedInvWrapper backpack = maid.getAvailableBackpackInv();
        for (int i = 0; i < backpack.getSlots(); i++) {
            ItemStack stack = backpack.getStackInSlot(i);
            if (!stack.isEmpty()) {
                sources.add(new Source(i, null, stack));
            }
        }
        return sources;
    }

    /**
     * Self scan: healing > regeneration, drink > splash > lingering. Lingering can be disabled by
     * config. Regeneration is skipped when the maid already has all matched effects.
     */
    public static Found findSelfPotion(EntityMaid maid, boolean allowLingering) {
        Found best = null;
        for (Source source : sources(maid)) {
            ItemStack stack = source.stack();
            Classification classification = classify(stack);
            if (classification == null) {
                continue;
            }
            Form form = form(stack);
            if (form == null) {
                continue;
            }
            if (form == Form.LINGERING && !allowLingering) {
                continue;
            }
            if (classification.kind() == Kind.REGENERATION
                    && hasAll(maid, classification.matched())) {
                continue;
            }
            Found candidate = new Found(source.slot(), source.hand(), stack.copy(),
                    classification.kind(), form, classification.matched());
            if (best == null || better(candidate, best)) {
                best = candidate;
            }
        }
        return best;
    }

    /**
     * Friendly scan: only throwable forms; instant healing is skipped for undead targets (it would
     * hurt them), regeneration is skipped when the target already has all matched effects.
     */
    public static Found findThrowable(EntityMaid maid, LivingEntity target,
                                      boolean allowLingering) {
        boolean undead = target.isInvertedHealAndHarm();
        Found best = null;
        for (Source source : sources(maid)) {
            ItemStack stack = source.stack();
            Classification classification = classify(stack);
            if (classification == null) {
                continue;
            }
            Form form = form(stack);
            if (form == null || form == Form.DRINK) {
                continue;
            }
            if (form == Form.LINGERING && !allowLingering) {
                continue;
            }
            if (classification.kind() == Kind.HEALING && undead) {
                continue;
            }
            if (classification.kind() == Kind.REGENERATION
                    && hasAll(target, classification.matched())) {
                continue;
            }
            Found candidate = new Found(source.slot(), source.hand(), stack.copy(),
                    classification.kind(), form, classification.matched());
            if (best == null || better(candidate, best)) {
                best = candidate;
            }
        }
        return best;
    }

    /** 1.8.0: true when the target already has every matched effect of the stack. */
    private static boolean hasAll(LivingEntity target, List<Holder<MobEffect>> effects) {
        if (effects.isEmpty()) {
            return false;
        }
        for (Holder<MobEffect> effect : effects) {
            if (!target.hasEffect(effect)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 1.8.1: true when {@code stack} is a REGENERATION potion whose matched effects the target
     * already has. The trash fallback (1.7.0) intentionally skipped no checks; 1.8.1 applies the
     * same "already active" rule there so a spent regeneration potion is not re-drunk while the
     * effect is still running. HEALING potions are unaffected (instant effects never persist).
     */
    public static boolean isRegenerationWasted(LivingEntity target, ItemStack stack) {
        Classification classification = classify(stack);
        return classification != null
                && classification.kind() == Kind.REGENERATION
                && hasAll(target, classification.matched());
    }

    /** 1.8.0: comma separated effect ids, used by the potion log. */
    public static String effectSummary(ItemStack stack) {
        Classification classification = classify(stack);
        return classification == null ? "" : effectSummary(classification.matched());
    }

    /** 1.8.0: comma separated effect ids, used by the potion log. */
    public static String effectSummary(List<Holder<MobEffect>> effects) {
        StringBuilder builder = new StringBuilder();
        for (Holder<MobEffect> effect : effects) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(id == null ? "unknown" : id);
        }
        return builder.toString();
    }

    private static boolean better(Found candidate, Found current) {
        if (candidate.kind() != current.kind()) {
            return candidate.kind().ordinal() < current.kind().ordinal();
        }
        return candidate.form().ordinal() < current.form().ordinal();
    }

    private static boolean canEatAny(List<IMaidMeal> meals, EntityMaid maid, ItemStack stack,
                                     InteractionHand hand) {
        for (IMaidMeal meal : meals) {
            if (meal.canMaidEat(maid, stack, hand)) {
                return true;
            }
        }
        return false;
    }
}
