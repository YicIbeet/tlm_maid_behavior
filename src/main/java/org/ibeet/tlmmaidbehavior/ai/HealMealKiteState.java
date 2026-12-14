package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.CombatRetreatState;

/**
 * 1.3.13: decides which direction a maid eating a heal meal should run away from.
 *
 * <p>Priority: the current {@code ATTACK_TARGET}, then the nearest mob whose attack target is this
 * maid ({@link CombatRetreatState#findThreat}); if both exist the nearer one wins. No target and no
 * attacker means "no kiting" — the follow gate is not touched and TLM's original follow / teleport
 * stays available.
 *
 * <p>The scan is throttled to 5 ticks (same cadence as the combat retreat); the meal start does an
 * immediate scan so the first tick cannot be teleported away.
 */
public final class HealMealKiteState {
    private static final int SCAN_INTERVAL = 5;
    private static final Map<UUID, Runtime> ACTIVE = new ConcurrentHashMap<>();

    private HealMealKiteState() {
    }

    /** Called from {@link HealMealState#begin}; also used by the per-tick event hook. */
    public static void refreshNow(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide() || !HealMealState.isActive(maid)) {
            remove(maid);
            return;
        }
        Runtime runtime = ACTIVE.computeIfAbsent(maid.getUUID(), key -> new Runtime());
        update(runtime, maid);
    }

    public static void tick(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide()) {
            return;
        }
        if (!HealMealState.isActive(maid)) {
            remove(maid);
            return;
        }
        Runtime runtime = ACTIVE.computeIfAbsent(maid.getUUID(), key -> new Runtime());
        if (maid.tickCount % SCAN_INTERVAL == 0 || runtime.threat == null
                || !runtime.threat.isAlive()) {
            update(runtime, maid);
        }
    }

    public static boolean isKiting(EntityMaid maid) {
        if (maid == null || maid.isPassenger() || !HealMealState.isActive(maid)) {
            return false;
        }
        Runtime runtime = ACTIVE.get(maid.getUUID());
        return runtime != null && runtime.threat != null && runtime.threat.isAlive();
    }

    public static LivingEntity threat(EntityMaid maid) {
        if (maid == null) {
            return null;
        }
        Runtime runtime = ACTIVE.get(maid.getUUID());
        if (runtime == null || runtime.threat == null || !runtime.threat.isAlive()) {
            return null;
        }
        return runtime.threat;
    }

    public static void clear(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        remove(maid);
    }

    /** 1.10.9: server stopped; drop silently instead of logging one "end" per record. */
    public static int clearAll() {
        int cleared = ACTIVE.size();
        ACTIVE.clear();
        return cleared;
    }

    private static void update(Runtime runtime, EntityMaid maid) {
        LivingEntity target = maid.getBrain()
                .getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        LivingEntity attacker = CombatRetreatState.findThreat(maid);
        boolean targetValid = target != null && target.isAlive() && target != maid;
        boolean attackerValid = attacker != null && attacker.isAlive() && attacker != maid;

        LivingEntity next;
        String source;
        if (!targetValid) {
            next = attackerValid ? attacker : null;
            source = "threat";
        } else if (!attackerValid) {
            next = target;
            source = "target";
        } else if (maid.distanceToSqr(target) <= maid.distanceToSqr(attacker)) {
            next = target;
            source = "target";
        } else {
            next = attacker;
            source = "threat";
        }

        runtime.threat = next;
        if (next != null && !runtime.logged) {
            runtime.logged = true;
            if (MaidBehaviorConfig.MEAL_KITE_LOG.get()) {
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior] meal-kite start: maid={} source={} threat={} dist={} tick={}",
                        shortId(maid), source, next.getId(),
                        String.format("%.1f", maid.distanceTo(next)), maid.tickCount);
            }
        } else if (next == null && runtime.logged) {
            runtime.logged = false;
            if (MaidBehaviorConfig.MEAL_KITE_LOG.get()) {
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior] meal-kite end: maid={} tick={}",
                        shortId(maid), maid.tickCount);
            }
        }
    }

    private static void remove(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        Runtime runtime = ACTIVE.remove(maid.getUUID());
        if (runtime != null && runtime.logged && MaidBehaviorConfig.MEAL_KITE_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] meal-kite end: maid={} tick={}",
                    shortId(maid), maid.tickCount);
        }
    }

    private static String shortId(EntityMaid maid) {
        return maid.getUUID().toString().substring(0, 8);
    }

    private static final class Runtime {
        private LivingEntity threat;
        private boolean logged;
    }
}
