package org.ibeet.tlmmaidbehavior.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

/**
 * Common-side config (server authoritative).
 *
 * <p>1.0.0 keeps the General Combat settings, the follow gate and the ammo/equip switches.
 * The five-override settings (the takeover switch, owner-priority toggles and the old
 * bow/crossbow standoff keys) were removed together with the override layer.
 */
public final class MaidBehaviorConfig {
    public static final ModConfigSpec SPEC;

    /**
     * 1.10.4: bumped on every config reload / save so hot-path caches can refresh without a
     * restart. Read-only outside this class.
     */
    private static final AtomicInteger REVISION = new AtomicInteger();

    public static int revision() {
        return REVISION.get();
    }

    public static void bumpRevision() {
        REVISION.incrementAndGet();
    }

    /** Combat assist radius. Measured owner-to-target when not in home mode. */
    public static final ModConfigSpec.IntValue COMBAT_RADIUS;
    /** Ticks a target may be unreachable before it is dropped. */
    public static final ModConfigSpec.IntValue STALE_TICKS;
    /** General-combat rescan interval in ticks (0 = only on enter / mode change). */
    public static final ModConfigSpec.IntValue RESCAN_TICKS;
    /** Return borrowed food/containers to the backpack after eating or interruption. */
    public static final ModConfigSpec.BooleanValue MEAL_RETURN_ENABLED;
    /** 1.3.2: keep the eating duration but block AI stopUsingItem until it finishes. */
    public static final ModConfigSpec.BooleanValue MEAL_UNINTERRUPTIBLE;
    public static final ModConfigSpec.BooleanValue MEAL_LOCK_LOG;
    /** 1.3.13: heal-meal kiting distance / speed / log. */
    public static final ModConfigSpec.DoubleValue MEAL_KITE_DISTANCE;
    public static final ModConfigSpec.DoubleValue MEAL_KITE_SPEED;
    public static final ModConfigSpec.BooleanValue MEAL_KITE_LOG;
    /** 1.4.0: heal meals fall back to the hidden extra hand when neither hand has one. */
    public static final ModConfigSpec.BooleanValue MEAL_EXTRA_HAND;
    /** 1.4.0: log extra-hand fill / start / finish / return (diagnostic). */
    public static final ModConfigSpec.BooleanValue MEAL_EXTRA_HAND_LOG;
    /** 1.4.3: draw the hidden extra-hand item at the off hand (scaled + offset). */
    public static final ModConfigSpec.BooleanValue MEAL_EXTRA_HAND_RENDER;
    /** 1.4.5: hide the real off-hand item while the extra-hand item is drawn. */
    public static final ModConfigSpec.BooleanValue MEAL_EXTRA_HAND_HIDE_OFFHAND;
    /** 1.7.0: use the used stack (trash) in the extra hand when nothing else is usable. */
    public static final ModConfigSpec.BooleanValue MEAL_TRASH_FALLBACK;
    /** Follow-gate mode: MIXIN suppresses follow/teleport while fighting; OFF leaves TLM's follow untouched. */
    public static final ModConfigSpec.EnumValue<FollowGate> FOLLOW_GATE;
    /** Log every target switch. */
    public static final ModConfigSpec.BooleanValue DEBUG_TARGET_LOG;
    /** General combat only: pull a weapon out of the backpack when the main hand is not usable. */
    public static final ModConfigSpec.BooleanValue AUTO_EQUIP_WEAPON;
    /** General combat only: take a shield into the off hand while there is a target (all modes). */
    public static final ModConfigSpec.BooleanValue AUTO_EQUIP_SHIELD;
    /** Radius (owner-anchored) inside which an owner-priority target is accepted. */
    public static final ModConfigSpec.IntValue OWNER_ASSIST_RADIUS;
    /** 1.3.10: radius around the maid for the mob she last attacked (priority step 4). */
    public static final ModConfigSpec.IntValue MAID_LAST_ATTACK_RADIUS;
    /** 1.10.2: one three-state ammo rule shared by every maid / task (see {@link AmmoMode}). */
    public static final ModConfigSpec.EnumValue<AmmoMode> AMMO_MODE;
    /** All maids: log hidden-arrow creation / use (diagnostic). */
    public static final ModConfigSpec.BooleanValue HIDDEN_AMMO_LOG;
    /** All maids: immune to fall damage. */
    public static final ModConfigSpec.BooleanValue IMMUNE_FALL_DAMAGE;
    /** 1.3.13: fixed launch speed for maid bow / trident / General Combat crossbow (0 = TLM formula). */
    public static final ModConfigSpec.DoubleValue FIXED_PROJECTILE_SPEED;
    /** 1.3.13: log each fixed-speed shot (diagnostic). */
    public static final ModConfigSpec.BooleanValue FIXED_SPEED_LOG;
    /** 1.3.14: trident charge ticks before the throw (TLM base 30). */
    public static final ModConfigSpec.IntValue TRIDENT_CHARGE_TICKS;
    /** 1.3.16: diagnostic logs for trident melee gate / hits / charge ticks. */
    public static final ModConfigSpec.BooleanValue TRIDENT_DIAG_LOG;

    // Potions (1.5.0) -- General Combat: retreat self-use + friendly assist.
    /** Master switch for potion use. */
    public static final ModConfigSpec.BooleanValue POTION_ENABLED;
    /** Health fraction at or below which a potion is considered (0.50 = half). */
    public static final ModConfigSpec.DoubleValue POTION_HEALTH;
    /** 1.8.0: effects that make a potion count as a healing potion (id or #tag). */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> POTION_HEALING_EFFECTS;
    /** Allow self potion use inside a combat retreat. */
    public static final ModConfigSpec.BooleanValue POTION_SELF_ENABLED;
    /** Allow running to a friendly below half health and throwing a potion. */
    public static final ModConfigSpec.BooleanValue POTION_FRIENDLY_ENABLED;
    /** Friendly assist search radius (blocks). */
    public static final ModConfigSpec.DoubleValue POTION_ASSIST_SEARCH_RANGE;
    /** Friendly assist throw range (blocks). */
    public static final ModConfigSpec.DoubleValue POTION_ASSIST_USE_RANGE;
    /** Friendly assist walk speed. */
    public static final ModConfigSpec.DoubleValue POTION_ASSIST_SPEED;
    /** Friendly assist timeout before returning to combat. */
    public static final ModConfigSpec.IntValue POTION_ASSIST_TIMEOUT_TICKS;
    /** Cooldown after any potion use (ticks). */
    public static final ModConfigSpec.IntValue POTION_COOLDOWN_TICKS;
    /** Per-friendly cooldown after a potion throw (ticks). */
    public static final ModConfigSpec.IntValue POTION_FRIENDLY_COOLDOWN_TICKS;
    /** Allow lingering potions (otherwise only splash). */
    public static final ModConfigSpec.BooleanValue POTION_ALLOW_LINGERING;
    /** 1.6.0: drink consumes 1 potion and returns a glass bottle (TLM PotionItemUse rule). */
    public static final ModConfigSpec.BooleanValue POTION_CONSUME_DRINK;
    /** 1.6.0: throwing a splash / lingering potion consumes 1; no bottle. */
    public static final ModConfigSpec.BooleanValue POTION_CONSUME_THROW;
    /** Diagnostic potion log. */
    public static final ModConfigSpec.BooleanValue POTION_LOG;

    // Pickup (1.2.2) -- follow-mode chain pickup.
    /** Chain pickup master switch: retry the active pickup every tick after a successful pickup. */
    public static final ModConfigSpec.BooleanValue PICKUP_CHAIN_ENABLED;
    /** Ticks the chain keeps retrying after a retry found no target. */
    public static final ModConfigSpec.IntValue PICKUP_CHAIN_WINDOW_TICKS;
    /** Log chain pickup events (pickup-walk / chain-open / chain-empty / chain-end). */
    public static final ModConfigSpec.BooleanValue PICKUP_DEBUG_LOG;

    // General Combat -- guard-style target/position/friendly-fire/fill-only equip.
    /** How often the general-combat target manager re-evaluates priorities. */
    public static final ModConfigSpec.IntValue GENERAL_TARGET_RECHECK_TICKS;
    /** 0.9.1: special targets (entity id or #tag); priority step 5 + shield within 8 blocks. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GENERAL_SPECIAL_TARGETS;
    /** 0.9.1: ranged targets (entity id or #tag); shield between 5 and 8 blocks. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GENERAL_RANGED_TARGETS;
    /** Stop firing when a friendly entity is in the projectile line. */
    public static final ModConfigSpec.BooleanValue GENERAL_FRIENDLY_FIRE_CHECK;
    /** General combat: melee stop cap / back-off distances. */
    public static final ModConfigSpec.DoubleValue GENERAL_MELEE_STOP_CAP;
    public static final ModConfigSpec.DoubleValue GENERAL_MELEE_BACKOFF_RANGE;
    /** 1.10.2: one standoff band shared by every ranged mode (bow / crossbow / trident / danmaku). */
    public static final ModConfigSpec.DoubleValue GENERAL_RANGED_MIN_RANGE;
    public static final ModConfigSpec.DoubleValue GENERAL_RANGED_MAX_RANGE;
    public static final ModConfigSpec.DoubleValue GENERAL_RANGED_STOP_BUFFER;
    public static final ModConfigSpec.IntValue GENERAL_RANGED_REPATH_TICKS;
    /** General combat (0.9.0): trident melee inside 85% of the current melee reach. */
    public static final ModConfigSpec.BooleanValue GENERAL_TRIDENT_MELEE;
    /** General combat (0.9.1): weapon patience window / minimum shield hold / return delay. */
    public static final ModConfigSpec.IntValue SHIELD_MIN_HOLD_TICKS;
    public static final ModConfigSpec.IntValue SHIELD_WEAPON_WAIT_TICKS;
    public static final ModConfigSpec.IntValue SHIELD_WEAPON_WAIT_PER_HIT;
    public static final ModConfigSpec.IntValue SHIELD_WEAPON_WINDOW_TICKS;
    public static final ModConfigSpec.IntValue GENERAL_SHIELD_RETURN_TICKS;
    /** General combat: compare a held pickaxe/hoe/shovel against backpack melee weapons. */
    public static final ModConfigSpec.BooleanValue GENERAL_TOOL_COMPARE;
    /** General combat: allow TLM's automatic eating (default on) / panic (default off). */
    public static final ModConfigSpec.BooleanValue GENERAL_ALLOW_EATING;
    public static final ModConfigSpec.BooleanValue GENERAL_ALLOW_PANIC;
    /** 1.3.1 general-combat retreat. */
    public static final ModConfigSpec.BooleanValue COMBAT_RETREAT_ENABLED;
    public static final ModConfigSpec.DoubleValue COMBAT_RETREAT_HEALTH;
    public static final ModConfigSpec.DoubleValue COMBAT_RETREAT_RESUME_HEALTH;
    public static final ModConfigSpec.DoubleValue COMBAT_RETREAT_SAFE_DISTANCE;
    public static final ModConfigSpec.DoubleValue COMBAT_RETREAT_SPEED;
    public static final ModConfigSpec.BooleanValue COMBAT_RETREAT_EAT;
    public static final ModConfigSpec.IntValue COMBAT_RETREAT_COOLDOWN_TICKS;
    public static final ModConfigSpec.BooleanValue COMBAT_RETREAT_LOG;

    // Smart Combat (1.9.0) -- six-level targeting + distance / water weapon switching.
    public static final ModConfigSpec.IntValue SMART_TARGET_RECHECK_TICKS;
    public static final ModConfigSpec.DoubleValue SMART_MELEE_SWITCH_RANGE;
    public static final ModConfigSpec.DoubleValue SMART_RANGED_SWITCH_RANGE;
    public static final ModConfigSpec.IntValue SMART_WEAPON_RECHECK_TICKS;
    public static final ModConfigSpec.BooleanValue SMART_TRIDENT_WATER_ONLY;
    public static final ModConfigSpec.BooleanValue SMART_PREFER_CROSSBOW;
    public static final ModConfigSpec.IntValue SMART_CHARGED_CROSSBOW_WAIT_TICKS;
    public static final ModConfigSpec.BooleanValue SMART_LOWER_SHIELD_FOR_RANGED;
    public static final ModConfigSpec.DoubleValue SMART_CANCEL_RANGED_DRAW_RANGE;
    public static final ModConfigSpec.BooleanValue SMART_ALLOW_EATING;
    public static final ModConfigSpec.BooleanValue SMART_ALLOW_PANIC;
    public static final ModConfigSpec.BooleanValue SMART_DEBUG_LOG;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.translation("config.tlm_maid_behavior.general");
        builder.comment("General settings: combat radius, target drop, follow gate, auto-equip and ammo rules.").push("general");

        COMBAT_RADIUS = builder
                .comment("Combat assist radius in blocks (8..48).",
                        "In non-home mode the distance is measured from the owner to the target,",
                        "matching the behaviour of the reference build.")
                .translation("config.tlm_maid_behavior.general.combat_radius")
                .defineInRange("combat_radius", 16, 8, 48);

        STALE_TICKS = builder
                .comment("Drop a target after it stayed unreachable for this many ticks")
                .translation("config.tlm_maid_behavior.general.stale_ticks")
                .defineInRange("stale_ticks", 100, 20, 600);

        RESCAN_TICKS = builder
                .comment("General-combat rescan interval in ticks (0 = only on enter / mode change)")
                .translation("config.tlm_maid_behavior.general.rescan_ticks")
                .defineInRange("rescan_ticks", 20, 0, 200);

        MEAL_RETURN_ENABLED = builder
                .comment("1.0.1: when a work/heal meal borrows food from the backpack, return",
                        "leftover food/containers to the backpack and restore the previous hand item",
                        "after eating or interruption. If the backpack is full, drop at the feet.")
                .translation("config.tlm_maid_behavior.general.meal_return_enabled")
                .define("meal_return_enabled", true);

        FOLLOW_GATE = builder
                .comment("MIXIN: suppress MaidFollowOwnerTask while fighting (needs the mixin to apply)",
                        "OFF: leave TLM's follow task untouched")
                .translation("config.tlm_maid_behavior.general.follow_gate")
                .defineEnum("follow_gate", FollowGate.MIXIN);

        AUTO_EQUIP_WEAPON = builder
                .comment("General Combat only: fill an empty / unusable main hand from the backpack.",
                        "Order: best melee (damage, attack speed, type), then bow, then crossbow,",
                        "then trident. A real weapon already in the main hand is never replaced.",
                        "A gohei is never picked automatically.")
                .translation("config.tlm_maid_behavior.general.auto_equip_weapon")
                .define("auto_equip_weapon", true);

        AUTO_EQUIP_SHIELD = builder
                .comment("General Combat (0.9.0): take a shield from the backpack into the empty",
                        "off hand while there is a target (all weapon modes, not only melee)")
                .translation("config.tlm_maid_behavior.general.auto_equip_shield")
                .define("auto_equip_shield", true);

        OWNER_ASSIST_RADIUS = builder
                .comment("Radius around the owner inside which a target the owner is fighting is accepted.",
                        "Independent from combat_radius, so assisting does not stop at 16 blocks.",
                        "1.3.10: default raised from 32 to 64.")
                .translation("config.tlm_maid_behavior.general.owner_assist_radius")
                .defineInRange("owner_assist_radius", 64, 8, 96);

        MAID_LAST_ATTACK_RADIUS = builder
                .comment("Radius around the maid for the mob she last attacked (priority step 4).",
                        "1.3.10: default 32 (was combat_radius / 16).")
                .translation("config.tlm_maid_behavior.general.last_attack_radius")
                .defineInRange("last_attack_radius", 32, 8, 64);

        AMMO_MODE = builder
                .comment("1.10.2: one ammo rule for every maid and every task. It replaces the",
                        "two old ammo switches; their values fall back to this default.",
                        "vanilla   = an empty quiver cannot shoot and plain arrows are consumed.",
                        "infinite  = the quiver still needs at least one arrow, but plain arrows are",
                        "            handed out as copies and never consumed.",
                        "unlimited = default: a hidden one-slot plain arrow lets an empty quiver",
                        "            shoot and plain arrows are never consumed. Fired plain arrows",
                        "            are not pickable, so they cannot be farmed.",
                        "Tipped / spectral / modded arrows are always consumed and always pickable.",
                        "An off-hand firework on a crossbow is untouched in every mode.")
                .translation("config.tlm_maid_behavior.general.ammo_mode")
                .defineEnum("ammo_mode", AmmoMode.UNLIMITED);

        IMMUNE_FALL_DAMAGE = builder
                .comment("All maids (any task): immune to fall damage.",
                        "Global behaviour, server-side. false = vanilla fall damage (default).")
                .translation("config.tlm_maid_behavior.general.immune_fall_damage")
                .define("immune_fall_damage", false);

        FIXED_PROJECTILE_SPEED = builder
                .comment("1.3.13: fixed launch speed (blocks/tick) for the maid's bow, trident and",
                        "General Combat crossbow. 3.5 = a full-charge player bow (3.0) + 0.5.",
                        "0 = keep TLM's distance-scaled formula (1.6 at <=16 blocks, up to 3.2 at 32).",
                        "TLM's own crossbow_attack task is NOT changed; only General Combat uses 3.5.",
                        "Damage is not compensated: bow / crossbow arrows are velocity-scaled.")
                .translation("config.tlm_maid_behavior.general.fixed_projectile_speed")
                .defineInRange("fixed_projectile_speed", 3.5, 0.0, 5.0);

        TRIDENT_CHARGE_TICKS = builder
                .comment("1.3.14: trident charge ticks before the throw.",
                        "TLM's base value is 30 (1.5 s); 15 = 0.75 s.",
                        "Applies to every maid and every trident task (TLM's own trident_attack too).",
                        "The post-throw cooldown (MAID_TRIDENT_COOLDOWN) is not changed.")
                .translation("config.tlm_maid_behavior.general.trident_charge_ticks")
                .defineInRange("trident_charge_ticks", 15, 1, 60);

        builder.pop();

        builder.comment("Follow-mode chain pickup: keep picking up after a success until no target remains.")
                .translation("config.tlm_maid_behavior.pickup")
                .push("pickup");

        PICKUP_CHAIN_ENABLED = builder
                .comment("Chain pickup master switch (false = 1.2.1 behaviour: no chain, no pickup walk gating)")
                .translation("config.tlm_maid_behavior.pickup.chain_enabled")
                .define("chain_enabled", true);

        PICKUP_CHAIN_WINDOW_TICKS = builder
                .comment("Ticks the chain keeps retrying after a retry found no target.",
                        "It still retries every tick inside the window, and a new pickup resets the window.",
                        "0 = retry once and return to the normal brain immediately.")
                .translation("config.tlm_maid_behavior.pickup.chain_window_ticks")
                .defineInRange("chain_window_ticks", 8, 0, 60);

        builder.pop();

        builder.comment("General Combat: guard-style targeting, owner assist, per-weapon standoff, friendly-fire checks and an off-hand shield.")
                .translation("config.tlm_maid_behavior.general_combat")
                .push("general_combat");

        GENERAL_TARGET_RECHECK_TICKS = builder
                .comment("General Combat: re-evaluate target priority every N ticks (2..40)")
                .translation("config.tlm_maid_behavior.general_combat.target_recheck_ticks")
                .defineInRange("target_recheck_ticks", 10, 2, 40);

        GENERAL_SPECIAL_TARGETS = builder
                .comment("General Combat (0.9.1): special targets (entity id or #tag).",
                        "Priority step 5, and the shield is raised within 8 blocks of one.",
                        "Default: creeper / ravager. An empty list restores these defaults",
                        "on the next load.")
                .translation("config.tlm_maid_behavior.general_combat.special_targets")
                .defineListAllowEmpty("special_targets",
                        new ArrayList<>(List.of("minecraft:creeper", "minecraft:ravager")),
                        MaidBehaviorConfig::isEntityEntry);

        GENERAL_RANGED_TARGETS = builder
                .comment("General Combat (0.9.1): ranged targets (entity id or #tag).",
                        "The shield is raised when the current target is one of these and 5~8 blocks away.",
                        "Default: skeleton / pillager. An empty list restores these defaults",
                        "on the next load.")
                .translation("config.tlm_maid_behavior.general_combat.ranged_targets")
                .defineListAllowEmpty("ranged_targets",
                        new ArrayList<>(List.of("minecraft:skeleton", "minecraft:pillager")),
                        MaidBehaviorConfig::isEntityEntry);

        GENERAL_FRIENDLY_FIRE_CHECK = builder
                .comment("General Combat: hold ranged fire when the owner / a maid / a villager /",
                        "an iron golem is in the projectile line")
                .translation("config.tlm_maid_behavior.general_combat.friendly_fire_check")
                .define("friendly_fire_check", true);

        GENERAL_MELEE_STOP_CAP = builder
                .comment("General Combat melee: cap for the computed stop distance (blocks).",
                        "Stop distance = min(melee attack range - 0.2, this cap).",
                        "Melee attack range = ENTITY_INTERACTION_RANGE (2.0) + favorability bonus",
                        "(0 / 1 / 3 / 5 -> 2.0 / 3.0 / 5.0 / 7.0). 8.0 = effectively no cap;",
                        "lower it (e.g. 2.5) if you want melee to stay visually close.")
                .translation("config.tlm_maid_behavior.general_combat.melee_stop_cap")
                .defineInRange("melee_stop_cap", 8.0, 2.0, 16.0);

        GENERAL_MELEE_BACKOFF_RANGE = builder
                .comment("General Combat melee: back off when closer than this (blocks)")
                .translation("config.tlm_maid_behavior.general_combat.melee_backoff_range")
                .defineInRange("melee_backoff_range", 1.0, 0.5, 3.0);

        GENERAL_RANGED_MIN_RANGE = builder
                .comment("1.10.2: one standoff band for every ranged mode (bow / crossbow /",
                        "trident / danmaku, General and Smart Combat alike).",
                        "Back off inside this distance (blocks).",
                        "1.3.14 made all four modes share 8~12; the per-mode keys are gone.")
                .translation("config.tlm_maid_behavior.general_combat.ranged_min_range")
                .defineInRange("ranged_min_range", 8.0, 2.0, 32.0);
        GENERAL_RANGED_MAX_RANGE = builder
                .comment("1.10.2: walk in beyond this distance (blocks); keep it above",
                        "ranged_min_range (the position task clamps max to min + 1).")
                .translation("config.tlm_maid_behavior.general_combat.ranged_max_range")
                .defineInRange("ranged_max_range", 12.0, 3.0, 32.0);

        GENERAL_RANGED_STOP_BUFFER = builder
                .comment("General Combat ranged: chase until this many blocks inside max,",
                        "then stop. Gives the standoff band hysteresis.")
                .translation("config.tlm_maid_behavior.general_combat.ranged_stop_buffer")
                .defineInRange("ranged_stop_buffer", 1.0, 0.0, 3.0);

        GENERAL_RANGED_REPATH_TICKS = builder
                .comment("General Combat ranged: re-path toward a moving target every N ticks.")
                .translation("config.tlm_maid_behavior.general_combat.ranged_repath_ticks")
                .defineInRange("ranged_repath_ticks", 2, 1, 10);

        GENERAL_TRIDENT_MELEE = builder
                .comment("General Combat (0.9.0): use melee when the current target is inside",
                        "85% of the current melee reach (2.0/3.0/5.0/7.0 by favorability).",
                        "1.3.17: entering that band cancels an ongoing throw charge immediately.")
                .translation("config.tlm_maid_behavior.general_combat.trident_melee")
                .define("trident_melee", true);

        SHIELD_MIN_HOLD_TICKS = builder
                .comment("General Combat (0.9.1): a raised shield stays up for at least this many",
                        "ticks, even if the target is briefly lost.")
                .translation("config.tlm_maid_behavior.general_combat.shield_min_hold_ticks")
                .defineInRange("shield_min_hold_ticks", 8, 0, 200);

        SHIELD_WEAPON_WAIT_TICKS = builder
                .comment("General Combat (0.9.1): while the shield is up, a ranged weapon may start",
                        "after this many ticks without being hit.")
                .translation("config.tlm_maid_behavior.general_combat.shield_weapon_wait_ticks")
                .defineInRange("shield_weapon_wait_ticks", 32, 0, 200);

        SHIELD_WEAPON_WAIT_PER_HIT = builder
                .comment("General Combat (0.9.1): each hit while the shield is up adds this many",
                        "ticks to the next weapon window (and restarts the timer).")
                .translation("config.tlm_maid_behavior.general_combat.shield_weapon_wait_per_hit")
                .defineInRange("shield_weapon_wait_per_hit", 16, 0, 100);

        SHIELD_WEAPON_WINDOW_TICKS = builder
                .comment("General Combat (0.9.1): how long the shield stays down waiting for the",
                        "ranged weapon to fire. If it expires, the shield may raise again.")
                .translation("config.tlm_maid_behavior.general_combat.shield_weapon_window_ticks")
                .defineInRange("shield_weapon_window_ticks", 40, 5, 200);

        GENERAL_SHIELD_RETURN_TICKS = builder
                .comment("General Combat (0.9.0): return the auto-taken shield after this many ticks",
                        "with no ATTACK_TARGET. 0 = return immediately.")
                .translation("config.tlm_maid_behavior.general_combat.shield_target_return_ticks")
                .defineInRange("shield_target_return_ticks", 40, 0, 200);

        GENERAL_TOOL_COMPARE = builder
                .comment("General Combat: when the main hand is a pickaxe / hoe / shovel, compare it",
                        "against backpack melee weapons by damage, then attack speed, then type.")
                .translation("config.tlm_maid_behavior.general_combat.tool_compare")
                .define("tool_compare", true);

        GENERAL_ALLOW_EATING = builder
                .comment("General Combat: allow TLM's automatic work/heal eating",
                        "true (0.9.0 default; 0.8.0 had false). 1.3.2 adds the meal lock, so an",
                        "interrupted meal no longer leaves food / a shield behind.")
                .translation("config.tlm_maid_behavior.general_combat.allow_eating")
                .define("allow_eating", true);

        GENERAL_ALLOW_PANIC = builder
                .comment("General Combat: allow TLM's automatic panic activity",
                        "false (0.8.0 default) keeps panic from suspending the combat activity")
                .translation("config.tlm_maid_behavior.general_combat.allow_panic")
                .define("allow_panic", false);

        builder.pop();

        builder.comment("Smart Combat: six-level target priority; switches melee / bow / crossbow / trident by distance and water.")
                .translation("config.tlm_maid_behavior.smart_combat")
                .push("smart_combat");

        SMART_TARGET_RECHECK_TICKS = builder
                .comment("Smart Combat: re-evaluate target priority every N ticks (2..40).")
                .translation("config.tlm_maid_behavior.smart_combat.target_recheck_ticks")
                .defineInRange("target_recheck_ticks", 10, 2, 40);

        SMART_MELEE_SWITCH_RANGE = builder
                .comment("Smart Combat: switch to melee at or inside this distance (default 4).",
                        "A ranged maid keeps the bow / crossbow between this and ranged_switch_range.")
                .translation("config.tlm_maid_behavior.smart_combat.melee_switch_range")
                .defineInRange("melee_switch_range", 4.0, 1.0, 16.0);

        SMART_RANGED_SWITCH_RANGE = builder
                .comment("Smart Combat: switch to bow / crossbow above this distance (default 8).",
                        "Also the trident throw threshold: the target must be outside this and in water.")
                .translation("config.tlm_maid_behavior.smart_combat.ranged_switch_range")
                .defineInRange("ranged_switch_range", 8.0, 2.0, 24.0);

        SMART_WEAPON_RECHECK_TICKS = builder
                .comment("Smart Combat: re-evaluate the weapon plan every N ticks (1..20).",
                        "A target change also forces an immediate re-evaluation.")
                .translation("config.tlm_maid_behavior.smart_combat.weapon_recheck_ticks")
                .defineInRange("weapon_recheck_ticks", 5, 1, 20);

        SMART_TRIDENT_WATER_ONLY = builder
                .comment("Smart Combat: throw the trident only when the target is outside ranged_switch_range",
                        "and in water. false is for testing; it allows trident throws on land too.")
                .translation("config.tlm_maid_behavior.smart_combat.trident_water_only")
                .define("trident_water_only", true);

        SMART_PREFER_CROSSBOW = builder
                .comment("Smart Combat: when choosing a ranged weapon from the backpack, try the",
                        "crossbow before the bow. An already-held bow / crossbow is never swapped.")
                .translation("config.tlm_maid_behavior.smart_combat.prefer_crossbow")
                .define("prefer_crossbow", true);

        SMART_CHARGED_CROSSBOW_WAIT_TICKS = builder
                .comment("Smart Combat: a charged crossbow is not swapped away until it fires;",
                        "after this many ticks without firing the swap is allowed (charge is kept).")
                .translation("config.tlm_maid_behavior.smart_combat.charged_crossbow_wait_ticks")
                .defineInRange("charged_crossbow_wait_ticks", 40, 0, 200);

        SMART_LOWER_SHIELD_FOR_RANGED = builder
                .comment("Smart Combat: when currently in melee mode, the shield is raised and the",
                        "plan wants a ranged weapon, lower the shield first so the swap can happen.",
                        "Ranged modes never bypass the shield's own 32+16n weapon window.")
                .translation("config.tlm_maid_behavior.smart_combat.lower_shield_for_ranged")
                .define("lower_shield_for_ranged", true);

        SMART_CANCEL_RANGED_DRAW_RANGE = builder
                .comment("Smart Combat: cancel a bow draw / crossbow load / trident charge when the",
                        "target closes to or inside this distance and the plan already wants melee,",
                        "then swap to the melee weapon in the same tick instead of finishing the shot.",
                        "0 disables the cancel. Only Smart Combat; General Combat is unchanged.")
                .translation("config.tlm_maid_behavior.smart_combat.cancel_ranged_draw_range")
                .defineInRange("cancel_ranged_draw_range", 2.0, 0.0, 8.0);

        SMART_ALLOW_EATING = builder
                .comment("Smart Combat: allow TLM's automatic work/heal eating.")
                .translation("config.tlm_maid_behavior.smart_combat.allow_eating")
                .define("allow_eating", true);

        SMART_ALLOW_PANIC = builder
                .comment("Smart Combat: allow TLM's automatic panic activity.")
                .translation("config.tlm_maid_behavior.smart_combat.allow_panic")
                .define("allow_panic", false);

        builder.pop();

        builder.comment("Combat retreat: below half health, back away from the hostile targeting the maid, then eat a heal meal while moving.")
                .translation("config.tlm_maid_behavior.combat_retreat")
                .push("combat_retreat");

        COMBAT_RETREAT_ENABLED = builder
                .comment("Enable the General Combat retreat behaviour.",
                        "Riding maids never trigger it.")
                .translation("config.tlm_maid_behavior.combat_retreat.enabled")
                .define("enabled", true);

        COMBAT_RETREAT_HEALTH = builder
                .comment("Enter retreat at or below this health fraction (0.50 = half health).")
                .translation("config.tlm_maid_behavior.combat_retreat.health")
                .defineInRange("health", 0.50, 0.10, 0.90);

        COMBAT_RETREAT_RESUME_HEALTH = builder
                .comment("End retreat once health reaches this fraction (0.70 = 70%).")
                .translation("config.tlm_maid_behavior.combat_retreat.resume_health")
                .defineInRange("resume_health", 0.70, 0.10, 1.00);

        COMBAT_RETREAT_SAFE_DISTANCE = builder
                .comment("Distance from the attacker required before the heal meal may start.",
                        "The maid keeps moving while eating.")
                .translation("config.tlm_maid_behavior.combat_retreat.safe_distance")
                .defineInRange("safe_distance", 10.0, 3.0, 32.0);

        COMBAT_RETREAT_SPEED = builder
                .comment("Retreat walk speed. TLM's maid escape uses 0.7.")
                .translation("config.tlm_maid_behavior.combat_retreat.speed")
                .defineInRange("speed", 0.7, 0.3, 1.5);

        COMBAT_RETREAT_EAT = builder
                .comment("After the safe distance, eat a TLM heal meal while moving.",
                        "Still requires General Combat allow_eating = true and a heal meal in the backpack.")
                .translation("config.tlm_maid_behavior.combat_retreat.eat")
                .define("eat", true);

        COMBAT_RETREAT_COOLDOWN_TICKS = builder
                .comment("Cooldown after a retreat ends before it may trigger again.")
                .translation("config.tlm_maid_behavior.combat_retreat.cooldown_ticks")
                .defineInRange("cooldown_ticks", 40, 0, 400);

        builder.pop();

        builder.comment("Meals: uninterrupted eating, heal-meal kiting, the hidden extra hand and trash fallback.")
                .translation("config.tlm_maid_behavior.meal")
                .push("meal");

        MEAL_UNINTERRUPTIBLE = builder
                .comment("Once a work/heal meal starts eating, cancel AI stopUsingItem calls",
                        "until the use duration finishes.")
                .translation("config.tlm_maid_behavior.meal.uninterruptible")
                .define("uninterruptible", true);

        MEAL_KITE_DISTANCE = builder
                .comment("1.3.13: while eating a HEAL meal with a target / threat, run this far",
                        "away from it (the walk target is placed distance + 4 blocks away).",
                        "No target and no mob attacking the maid = no forced movement (TLM original).")
                .translation("config.tlm_maid_behavior.meal.kite_distance")
                .defineInRange("kite_distance", 10.0, 3.0, 32.0);

        MEAL_KITE_SPEED = builder
                .comment("Walk speed used while eating and kiting. TLM's own escape uses 0.7.")
                .translation("config.tlm_maid_behavior.meal.kite_speed")
                .defineInRange("kite_speed", 0.7, 0.3, 1.5);

        MEAL_EXTRA_HAND = builder
                .comment("1.4.0: when a heal meal starts and neither the main nor the off hand has",
                        "a heal meal, take exactly one heal meal from the backpack into a hidden",
                        "extra hand and use it with an off-hand animation. The extra hand is never",
                        "picked into and never dropped; 1.4.3 can draw its item while it is being",
                        "used (see extra_hand_render). Main / off-hand heal meals keep",
                        "TLM's original real-hand path. Work / home meals are untouched.",
                        "1.6.1 trash-slot rule: a stack that was actually used once is marked and",
                        "stays in the hidden slot as trash; it is never returned. 1.6.3 deletes it",
                        "only when a replacement heal meal has actually been taken from the",
                        "backpack (a real-hand meal or an empty backpack does not count), or on",
                        "the maid's death / a save reload. An item that was not used (interrupted",
                        "/ never started) still goes back to the backpack.")
                .translation("config.tlm_maid_behavior.meal.extra_hand")
                .define("extra_hand", true);

        MEAL_TRASH_FALLBACK = builder
                .comment("1.7.0: when there is nothing usable left, the used stack (trash) in the",
                        "hidden extra hand is used as the last resort: food is eaten, drinkable",
                        "potions are drunk and throwable potions are thrown. Potions are looked up",
                        "in the main hand, the off hand, then the backpack (hands are only a",
                        "source; the use itself still runs through the extra hand). The trash is",
                        "not consumed, produces no bowl / glass bottle, still applies its effects",
                        "and is never returned. Off = 1.6.3 behaviour (skip the meal / the potion).")
                .translation("config.tlm_maid_behavior.meal.trash_fallback")
                .define("trash_fallback", true);

        MEAL_EXTRA_HAND_RENDER = builder
                .comment("1.4.3: while the hidden extra hand is being used, draw its item at the",
                        "off hand, scaled down and slightly offset. Drawn whether or not the real",
                        "off hand has an item. Purely cosmetic: the real off-hand stack,",
                        "getOffhandItem(), blocking, pickup and the GUI are unchanged.",
                        "false = 1.4.2 behaviour (the extra-hand item stays invisible).")
                .translation("config.tlm_maid_behavior.meal.extra_hand_render")
                .define("extra_hand_render", true);

        MEAL_EXTRA_HAND_HIDE_OFFHAND = builder
                .comment("1.4.5: while the hidden extra hand is being drawn (extra_hand_render),",
                        "hide the real off-hand item (shield / weapon) so it does not overlap the",
                        "scaled extra item. Purely cosmetic: the real off-hand stack,",
                        "getOffhandItem(), blocking, pickup and the GUI are unchanged.",
                        "false = keep drawing the real off-hand item (1.4.4 behaviour).")
                .translation("config.tlm_maid_behavior.meal.extra_hand_hide_offhand")
                .define("extra_hand_hide_offhand", true);

        builder.pop();

        builder.comment("Potions: retreat self-use, friendly assist below half health, healing effects and consumption rules.")
                .translation("config.tlm_maid_behavior.potion")
                .push("potion");

        POTION_ENABLED = builder
                .comment("Enable General Combat potion use.")
                .translation("config.tlm_maid_behavior.potion.enabled")
                .define("enabled", true);

        POTION_HEALTH = builder
                .comment("Health fraction at or below which a potion is considered (0.50 = half).")
                .translation("config.tlm_maid_behavior.potion.health")
                .defineInRange("health", 0.50, 0.10, 0.90);

        POTION_HEALING_EFFECTS = builder
                .comment("1.8.0: effects that make a potion count as a healing potion.",
                        "Accepts 'namespace:path' or '#namespace:tag'.",
                        "Default: minecraft:instant_health + minecraft:regeneration (1.7.1 behaviour).",
                        "Instant effects -> healing (used at low health, no 'already active' check);",
                        "duration effects -> regeneration-like (skipped when the target already has",
                        "all of them). Vanilla HARMFUL effects are always rejected; do not list them.",
                        "Keep at least one entry: an empty list is restored to the default on the",
                        "next load. Unknown ids are ignored with one WARN per config load.")
                .translation("config.tlm_maid_behavior.potion.healing_effects")
                .defineListAllowEmpty("healing_effects",
                        new ArrayList<>(List.of("minecraft:instant_health",
                                "minecraft:regeneration")),
                        MaidBehaviorConfig::isEffectEntry);

        POTION_SELF_ENABLED = builder
                .comment("Allow self potion use inside a combat retreat (safe distance reached).",
                        "No retreat means no self potion.")
                .translation("config.tlm_maid_behavior.potion.self_enabled")
                .define("self_enabled", true);

        POTION_FRIENDLY_ENABLED = builder
                .comment("Allow running to a friendly below half health and throwing a potion.",
                        "The friendly predicate is the same as the friendly-fire gate.")
                .translation("config.tlm_maid_behavior.potion.friendly_enabled")
                .define("friendly_enabled", true);

        POTION_ASSIST_SEARCH_RANGE = builder
                .comment("Friendly assist search radius in blocks.")
                .translation("config.tlm_maid_behavior.potion.assist_search_range")
                .defineInRange("assist_search_range", 32.0, 8.0, 64.0);

        POTION_ASSIST_USE_RANGE = builder
                .comment("Throw when the friendly is within this many blocks.")
                .translation("config.tlm_maid_behavior.potion.assist_use_range")
                .defineInRange("assist_use_range", 4.0, 2.0, 8.0);

        POTION_ASSIST_SPEED = builder
                .comment("Walk speed while running to the friendly (0.7 matches the combat retreat).")
                .translation("config.tlm_maid_behavior.potion.assist_speed")
                .defineInRange("assist_speed", 0.7, 0.3, 1.5);

        POTION_ASSIST_TIMEOUT_TICKS = builder
                .comment("Give up the friendly assist after this many ticks without a throw.")
                .translation("config.tlm_maid_behavior.potion.assist_timeout_ticks")
                .defineInRange("assist_timeout_ticks", 200, 20, 600);

        POTION_COOLDOWN_TICKS = builder
                .comment("Cooldown after any potion use (ticks).")
                .translation("config.tlm_maid_behavior.potion.cooldown_ticks")
                .defineInRange("cooldown_ticks", 40, 0, 200);

        POTION_FRIENDLY_COOLDOWN_TICKS = builder
                .comment("Per-friendly cooldown after a potion throw (ticks).")
                .translation("config.tlm_maid_behavior.potion.friendly_cooldown_ticks")
                .defineInRange("friendly_cooldown_ticks", 60, 0, 400);

        POTION_ALLOW_LINGERING = builder
                .comment("Allow lingering potions. false = only splash potions are thrown.")
                .translation("config.tlm_maid_behavior.potion.allow_lingering")
                .define("allow_lingering", true);

        POTION_CONSUME_DRINK = builder
                .comment("1.6.0: drinking consumes 1 potion and returns 1 glass bottle",
                        "(the same rule TLM uses for its own water-breathing drink).")
                .translation("config.tlm_maid_behavior.potion.consume_drink")
                .define("consume_drink", true);

        POTION_CONSUME_THROW = builder
                .comment("1.6.0: throwing a splash / lingering potion consumes 1; no bottle.")
                .translation("config.tlm_maid_behavior.potion.consume_throw")
                .define("consume_throw", true);

        builder.pop();

        builder.comment("Debug logs: all off by default; enable only while investigating.")
                .translation("config.tlm_maid_behavior.debug")
                .push("debug");

        DEBUG_TARGET_LOG = builder
                .comment("General Combat: log target switches, friendly-fire holds and stale-target drops.")
                .translation("config.tlm_maid_behavior.debug.target")
                .define("target", false);

        HIDDEN_AMMO_LOG = builder
                .comment("All maids: log hidden-arrow creation and use.")
                .translation("config.tlm_maid_behavior.debug.hidden_ammo")
                .define("hidden_ammo", false);

        FIXED_SPEED_LOG = builder
                .comment("Log each fixed-speed shot (bow / trident / crossbow / danmaku).")
                .translation("config.tlm_maid_behavior.debug.projectile_speed")
                .define("projectile_speed", false);

        TRIDENT_DIAG_LOG = builder
                .comment("Trident melee gate / MaidHurtTarget / actual charge ticks at the throw.")
                .translation("config.tlm_maid_behavior.debug.trident")
                .define("trident", false);

        PICKUP_DEBUG_LOG = builder
                .comment("Chain pickup events: pickup-walk / chain-open / chain-empty / chain-end.")
                .translation("config.tlm_maid_behavior.debug.pickup")
                .define("pickup", false);

        SMART_DEBUG_LOG = builder
                .comment("Smart Combat: target / weapon plan / swap / mode decisions.")
                .translation("config.tlm_maid_behavior.debug.smart_combat")
                .define("smart_combat", false);

        COMBAT_RETREAT_LOG = builder
                .comment("Combat retreat: enter / end / meal start.")
                .translation("config.tlm_maid_behavior.debug.combat_retreat")
                .define("combat_retreat", false);

        MEAL_LOCK_LOG = builder
                .comment("Meal lock: begin / blocked stop / complete.")
                .translation("config.tlm_maid_behavior.debug.meal_lock")
                .define("meal_lock", false);

        MEAL_KITE_LOG = builder
                .comment("Heal-meal kiting: start / end (source, threat, distance).")
                .translation("config.tlm_maid_behavior.debug.meal_kite")
                .define("meal_kite", false);

        MEAL_EXTRA_HAND_LOG = builder
                .comment("Hidden extra hand: fill / start / finish / discard / refund.")
                .translation("config.tlm_maid_behavior.debug.extra_hand")
                .define("extra_hand", false);

        POTION_LOG = builder
                .comment("Potion: self drink / self throw / friendly assist.")
                .translation("config.tlm_maid_behavior.debug.potion")
                .define("potion", false);

        builder.pop();

        SPEC = builder.build();
    }

    private MaidBehaviorConfig() {
    }

    /** Accepts {@code namespace:path} and {@code #namespace:path} entries for the target lists. */
    private static boolean isEntityEntry(Object value) {
        if (!(value instanceof String raw)) {
            return false;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return false;
        }
        boolean tag = text.startsWith("#");
        return ResourceLocation.tryParse(tag ? text.substring(1) : text) != null;
    }

    /** Accepts {@code namespace:path} and {@code #namespace:path} entries for the effect list. */
    private static boolean isEffectEntry(Object value) {
        if (!(value instanceof String raw)) {
            return false;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return false;
        }
        boolean tag = text.startsWith("#");
        return ResourceLocation.tryParse(tag ? text.substring(1) : text) != null;
    }

    /** True when the hidden one-slot plain arrow is part of the ammo lookup (unlimited only). */
    public static boolean hiddenAmmo() {
        return AMMO_MODE.get() == AmmoMode.UNLIMITED;
    }

    /** True when plain arrows are handed out as copies and never consumed. */
    public static boolean infiniteAmmo() {
        return AMMO_MODE.get() != AmmoMode.VANILLA;
    }

    /** 1.10.2: the three ammo rules; see {@code [general].ammo_mode}. */
    public enum AmmoMode implements TranslatableEnum {
        VANILLA,
        INFINITE,
        UNLIMITED;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("config.tlm_maid_behavior.general.ammo_mode."
                    + name().toLowerCase(Locale.ROOT));
        }
    }

    public enum FollowGate implements TranslatableEnum {
        OFF,
        MIXIN;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("config.tlm_maid_behavior.general.follow_gate."
                    + name().toLowerCase(Locale.ROOT));
        }
    }
}
