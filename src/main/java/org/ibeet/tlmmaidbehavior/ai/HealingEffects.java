package org.ibeet.tlmmaidbehavior.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * 1.8.0: which effects make a potion count as a healing potion.
 *
 * <p>The list lives in {@code [potion].healing_effects} and accepts {@code namespace:path} and
 * {@code #namespace:tag} entries. An entry is resolved against {@code BuiltInRegistries.MOB_EFFECT}
 * lazily; an unknown id (mod not installed / typo) is ignored with one WARN per config load instead
 * of failing the config. A potion is usable when at least one of its {@code POTION_CONTENTS}
 * effects matches and none of them is {@code HARMFUL} (that rule stays in {@code MaidPotion}).
 *
 * <p>The snapshot is rebuilt when the config list instance changes (config load / reload). The
 * default list is {@code minecraft:instant_health} + {@code minecraft:regeneration}, i.e. exactly
 * the 1.7.1 behaviour.
 */
public final class HealingEffects {
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static volatile Snapshot snapshot;

    private HealingEffects() {
    }

    /** True when this effect instance is listed in {@code [potion].healing_effects}. */
    public static boolean matches(MobEffectInstance instance) {
        return matches(instance.getEffect());
    }

    /** True when this effect is listed by id or by one of the configured tags. */
    public static boolean matches(Holder<MobEffect> effect) {
        Snapshot current = snapshot();
        for (Holder<MobEffect> allowed : current.ids()) {
            if (effect.is(allowed)) {
                return true;
            }
        }
        for (TagKey<MobEffect> tag : current.tags()) {
            if (effect.is(tag)) {
                return true;
            }
        }
        return false;
    }

    private static Snapshot snapshot() {
        List<? extends String> raw = MaidBehaviorConfig.POTION_HEALING_EFFECTS.get();
        int revision = MaidBehaviorConfig.revision();
        Snapshot current = snapshot;
        if (current != null && current.revision() == revision && current.raw() == raw) {
            return current;
        }
        Snapshot built = parse(raw, revision);
        snapshot = built;
        return built;
    }

    private static Snapshot parse(List<? extends String> raw, int revision) {
        List<Holder<MobEffect>> ids = new ArrayList<>();
        List<TagKey<MobEffect>> tags = new ArrayList<>();
        if (raw != null) {
            for (String value : raw) {
                if (value == null) {
                    continue;
                }
                String text = value.trim();
                if (text.isEmpty()) {
                    continue;
                }
                boolean tag = text.startsWith("#");
                ResourceLocation location =
                        ResourceLocation.tryParse(tag ? text.substring(1) : text);
                if (location == null) {
                    warnOnce(text, "not a valid resource location");
                    continue;
                }
                if (tag) {
                    tags.add(TagKey.create(Registries.MOB_EFFECT, location));
                    continue;
                }
                MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(location);
                if (effect == null) {
                    warnOnce(text, "unknown effect id (mod not installed?)");
                    continue;
                }
                ids.add(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect));
            }
        }
        return new Snapshot(revision, raw, List.copyOf(ids), List.copyOf(tags));
    }

    private static void warnOnce(String entry, String reason) {
        if (WARNED.add(entry)) {
            MaidBehaviorMod.LOGGER.warn(
                    "[tlm_maid_behavior] [potion].healing_effects entry '{}' ignored: {}",
                    entry, reason);
        }
    }

    private record Snapshot(int revision, List<? extends String> raw, List<Holder<MobEffect>> ids,
                            List<TagKey<MobEffect>> tags) {
    }
}
