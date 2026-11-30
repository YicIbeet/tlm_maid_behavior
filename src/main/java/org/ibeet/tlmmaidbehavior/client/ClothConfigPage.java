package org.ibeet.tlmmaidbehavior.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * 1.10.4: Cloth Config page used when {@code cloth_config} is installed.
 *
 * <p>The page is generated from the same {@link ModConfigSpec.ConfigValue} fields the NeoForge
 * auto screen uses, so both screens share one set of translation keys:
 * {@code config.tlm_maid_behavior.<section>.<key>} plus {@code .tooltip}.
 */
public final class ClothConfigPage {
    private static final List<ModConfigSpec.ConfigValue<?>> GENERAL = List.of(
            MaidBehaviorConfig.COMBAT_RADIUS,
            MaidBehaviorConfig.STALE_TICKS,
            MaidBehaviorConfig.RESCAN_TICKS,
            MaidBehaviorConfig.MEAL_RETURN_ENABLED,
            MaidBehaviorConfig.FOLLOW_GATE,
            MaidBehaviorConfig.AUTO_EQUIP_WEAPON,
            MaidBehaviorConfig.AUTO_EQUIP_SHIELD,
            MaidBehaviorConfig.OWNER_ASSIST_RADIUS,
            MaidBehaviorConfig.MAID_LAST_ATTACK_RADIUS,
            MaidBehaviorConfig.AMMO_MODE,
            MaidBehaviorConfig.IMMUNE_FALL_DAMAGE,
            MaidBehaviorConfig.FIXED_PROJECTILE_SPEED,
            MaidBehaviorConfig.TRIDENT_CHARGE_TICKS);

    private static final List<ModConfigSpec.ConfigValue<?>> PICKUP = List.of(
            MaidBehaviorConfig.PICKUP_CHAIN_ENABLED,
            MaidBehaviorConfig.PICKUP_CHAIN_WINDOW_TICKS);

    private static final List<ModConfigSpec.ConfigValue<?>> GENERAL_COMBAT = List.of(
            MaidBehaviorConfig.GENERAL_TARGET_RECHECK_TICKS,
            MaidBehaviorConfig.GENERAL_SPECIAL_TARGETS,
            MaidBehaviorConfig.GENERAL_RANGED_TARGETS,
            MaidBehaviorConfig.GENERAL_FRIENDLY_FIRE_CHECK,
            MaidBehaviorConfig.GENERAL_MELEE_STOP_CAP,
            MaidBehaviorConfig.GENERAL_MELEE_BACKOFF_RANGE,
            MaidBehaviorConfig.GENERAL_RANGED_MIN_RANGE,
            MaidBehaviorConfig.GENERAL_RANGED_MAX_RANGE,
            MaidBehaviorConfig.GENERAL_RANGED_STOP_BUFFER,
            MaidBehaviorConfig.GENERAL_RANGED_REPATH_TICKS,
            MaidBehaviorConfig.GENERAL_TRIDENT_MELEE,
            MaidBehaviorConfig.SHIELD_MIN_HOLD_TICKS,
            MaidBehaviorConfig.SHIELD_WEAPON_WAIT_TICKS,
            MaidBehaviorConfig.SHIELD_WEAPON_WAIT_PER_HIT,
            MaidBehaviorConfig.SHIELD_WEAPON_WINDOW_TICKS,
            MaidBehaviorConfig.GENERAL_SHIELD_RETURN_TICKS,
            MaidBehaviorConfig.GENERAL_TOOL_COMPARE,
            MaidBehaviorConfig.GENERAL_ALLOW_EATING,
            MaidBehaviorConfig.GENERAL_ALLOW_PANIC);

    private static final List<ModConfigSpec.ConfigValue<?>> SMART_COMBAT = List.of(
            MaidBehaviorConfig.SMART_TARGET_RECHECK_TICKS,
            MaidBehaviorConfig.SMART_MELEE_SWITCH_RANGE,
            MaidBehaviorConfig.SMART_RANGED_SWITCH_RANGE,
            MaidBehaviorConfig.SMART_WEAPON_RECHECK_TICKS,
            MaidBehaviorConfig.SMART_TRIDENT_WATER_ONLY,
            MaidBehaviorConfig.SMART_PREFER_CROSSBOW,
            MaidBehaviorConfig.SMART_CHARGED_CROSSBOW_WAIT_TICKS,
            MaidBehaviorConfig.SMART_LOWER_SHIELD_FOR_RANGED,
            MaidBehaviorConfig.SMART_CANCEL_RANGED_DRAW_RANGE,
            MaidBehaviorConfig.SMART_ALLOW_EATING,
            MaidBehaviorConfig.SMART_ALLOW_PANIC);

    private static final List<ModConfigSpec.ConfigValue<?>> COMBAT_RETREAT = List.of(
            MaidBehaviorConfig.COMBAT_RETREAT_ENABLED,
            MaidBehaviorConfig.COMBAT_RETREAT_HEALTH,
            MaidBehaviorConfig.COMBAT_RETREAT_RESUME_HEALTH,
            MaidBehaviorConfig.COMBAT_RETREAT_SAFE_DISTANCE,
            MaidBehaviorConfig.COMBAT_RETREAT_SPEED,
            MaidBehaviorConfig.COMBAT_RETREAT_EAT,
            MaidBehaviorConfig.COMBAT_RETREAT_COOLDOWN_TICKS);

    private static final List<ModConfigSpec.ConfigValue<?>> MEAL = List.of(
            MaidBehaviorConfig.MEAL_UNINTERRUPTIBLE,
            MaidBehaviorConfig.MEAL_KITE_DISTANCE,
            MaidBehaviorConfig.MEAL_KITE_SPEED,
            MaidBehaviorConfig.MEAL_EXTRA_HAND,
            MaidBehaviorConfig.MEAL_TRASH_FALLBACK,
            MaidBehaviorConfig.MEAL_EXTRA_HAND_RENDER,
            MaidBehaviorConfig.MEAL_EXTRA_HAND_HIDE_OFFHAND);

    private static final List<ModConfigSpec.ConfigValue<?>> POTION = List.of(
            MaidBehaviorConfig.POTION_ENABLED,
            MaidBehaviorConfig.POTION_HEALTH,
            MaidBehaviorConfig.POTION_HEALING_EFFECTS,
            MaidBehaviorConfig.POTION_SELF_ENABLED,
            MaidBehaviorConfig.POTION_FRIENDLY_ENABLED,
            MaidBehaviorConfig.POTION_ASSIST_SEARCH_RANGE,
            MaidBehaviorConfig.POTION_ASSIST_USE_RANGE,
            MaidBehaviorConfig.POTION_ASSIST_SPEED,
            MaidBehaviorConfig.POTION_ASSIST_TIMEOUT_TICKS,
            MaidBehaviorConfig.POTION_COOLDOWN_TICKS,
            MaidBehaviorConfig.POTION_FRIENDLY_COOLDOWN_TICKS,
            MaidBehaviorConfig.POTION_ALLOW_LINGERING,
            MaidBehaviorConfig.POTION_CONSUME_DRINK,
            MaidBehaviorConfig.POTION_CONSUME_THROW);

    private static final List<ModConfigSpec.ConfigValue<?>> DEBUG = List.of(
            MaidBehaviorConfig.DEBUG_TARGET_LOG,
            MaidBehaviorConfig.HIDDEN_AMMO_LOG,
            MaidBehaviorConfig.FIXED_SPEED_LOG,
            MaidBehaviorConfig.TRIDENT_DIAG_LOG,
            MaidBehaviorConfig.PICKUP_DEBUG_LOG,
            MaidBehaviorConfig.SMART_DEBUG_LOG,
            MaidBehaviorConfig.COMBAT_RETREAT_LOG,
            MaidBehaviorConfig.MEAL_LOCK_LOG,
            MaidBehaviorConfig.MEAL_KITE_LOG,
            MaidBehaviorConfig.MEAL_EXTRA_HAND_LOG,
            MaidBehaviorConfig.POTION_LOG);

    private ClothConfigPage() {
    }

    public static Screen create(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable("config.tlm_maid_behavior.title"));
        builder.setGlobalized(true);
        builder.setGlobalizedExpanded(false);
        ConfigEntryBuilder entries = builder.entryBuilder();

        add(builder, entries, "general", GENERAL);
        add(builder, entries, "pickup", PICKUP);
        add(builder, entries, "general_combat", GENERAL_COMBAT);
        add(builder, entries, "smart_combat", SMART_COMBAT);
        add(builder, entries, "combat_retreat", COMBAT_RETREAT);
        add(builder, entries, "meal", MEAL);
        add(builder, entries, "potion", POTION);
        add(builder, entries, "debug", DEBUG);

        builder.setSavingRunnable(MaidBehaviorConfig.SPEC::save);
        return builder.build();
    }

    private static void add(ConfigBuilder builder, ConfigEntryBuilder entries,
                            String section, List<ModConfigSpec.ConfigValue<?>> values) {
        ConfigCategory category = builder.getOrCreateCategory(
                Component.translatable("config.tlm_maid_behavior." + section));
        category.addEntry(entries.startTextDescription(
                Component.translatable("config.tlm_maid_behavior." + section + ".tooltip")).build());
        for (ModConfigSpec.ConfigValue<?> value : values) {
            addValue(category, entries, value);
        }
    }

    private static void addValue(ConfigCategory category, ConfigEntryBuilder entries,
                                 ModConfigSpec.ConfigValue<?> value) {
        String key = "config.tlm_maid_behavior." + String.join(".", value.getPath());
        Component label = Component.translatable(key);
        Component tooltip = tooltip(key, value);
        ModConfigSpec.ValueSpec spec = value.getSpec();
        Object defaultValue = value.getDefault();

        if (value instanceof ModConfigSpec.BooleanValue bool) {
            category.addEntry(entries.startBooleanToggle(label, bool.get())
                    .setDefaultValue((Boolean) defaultValue)
                    .setTooltip(tooltip)
                    .setSaveConsumer(bool::set)
                    .build());
            return;
        }
        if (value instanceof ModConfigSpec.IntValue integer) {
            ModConfigSpec.Range<?> range = spec.getRange();
            if (range != null && range.getMin() instanceof Integer min
                    && range.getMax() instanceof Integer max) {
                category.addEntry(entries.startIntSlider(label, integer.get(), min, max)
                        .setDefaultValue((Integer) defaultValue)
                        .setTooltip(tooltip)
                        .setSaveConsumer(integer::set)
                        .build());
            } else {
                category.addEntry(entries.startIntField(label, integer.get())
                        .setDefaultValue((Integer) defaultValue)
                        .setTooltip(tooltip)
                        .setSaveConsumer(integer::set)
                        .build());
            }
            return;
        }
        if (value instanceof ModConfigSpec.DoubleValue number) {
            ModConfigSpec.Range<?> range = spec.getRange();
            var entry = entries.startDoubleField(label, number.get());
            if (range != null && range.getMin() instanceof Double min
                    && range.getMax() instanceof Double max) {
                entry.setMin(min).setMax(max);
            }
            category.addEntry(entry
                    .setDefaultValue((Double) defaultValue)
                    .setTooltip(tooltip)
                    .setSaveConsumer(number::set)
                    .build());
            return;
        }
        if (value instanceof ModConfigSpec.EnumValue<?> enumValue) {
            addEnum(category, entries, value, label, tooltip, spec, defaultValue, enumValue);
            return;
        }
        if (defaultValue instanceof List<?> defaults) {
            List<String> current = strings(value.get());
            var entry = entries.startStrList(label, current)
                    .setDefaultValue(strings(defaults))
                    .setTooltip(tooltip)
                    .setSaveConsumer(list -> setRaw(value, new ArrayList<>(list)));
            if (spec instanceof ModConfigSpec.ListValueSpec listSpec) {
                entry.setCellErrorSupplier(cell -> listSpec.testElement(cell)
                        ? Optional.empty()
                        : Optional.of(Component.translatable(
                                "config.tlm_maid_behavior.error.invalid_entry")));
            }
            category.addEntry(entry.build());
            return;
        }
        if (defaultValue instanceof String text) {
            category.addEntry(entries.startStrField(label, (String) value.get())
                    .setDefaultValue(text)
                    .setTooltip(tooltip)
                    .setSaveConsumer(v -> setRaw(value, v))
                    .build());
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addEnum(ConfigCategory category, ConfigEntryBuilder entries,
                                ModConfigSpec.ConfigValue<?> value, Component label,
                                Component tooltip, ModConfigSpec.ValueSpec spec,
                                Object defaultValue, ModConfigSpec.EnumValue<?> enumValue) {
        Class<Enum> clazz = (Class<Enum>) spec.getClazz();
        Enum current = (Enum) enumValue.get();
        Enum fallback = (Enum) defaultValue;
        var entry = entries.startEnumSelector(label, clazz, current)
                .setDefaultValue(fallback)
                .setTooltip(tooltip)
                .setSaveConsumer(v -> setRaw(value, v));
        entry.setEnumNameProvider(name -> name instanceof TranslatableEnum translatable
                ? translatable.getTranslatedName()
                : Component.literal(String.valueOf(name)));
        category.addEntry(entry.build());
    }

    private static Component tooltip(String key, ModConfigSpec.ConfigValue<?> value) {
        String tooltipKey = key + ".tooltip";
        if (I18n.exists(tooltipKey)) {
            return Component.translatable(tooltipKey);
        }
        String comment = value.getSpec().getComment();
        return comment == null || comment.isBlank() ? Component.empty() : Component.literal(comment);
    }

    private static List<String> strings(Object value) {
        List<String> list = new ArrayList<>();
        if (value instanceof List<?> raw) {
            for (Object element : raw) {
                if (element != null) {
                    list.add(String.valueOf(element));
                }
            }
        }
        return list;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setRaw(ModConfigSpec.ConfigValue value, Object newValue) {
        value.set(newValue);
    }
}
