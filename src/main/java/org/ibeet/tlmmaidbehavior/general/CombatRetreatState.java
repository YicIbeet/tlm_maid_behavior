package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.task.ICombatTask;

/**
 * 1.3.1 combat retreat state.
 *
 * <p>A maid on General Combat retreats when a hostile mob is actively targeting her and her health
 * is at or below the configured fraction. The retreat is a new behaviour, not TLM's
 * {@code MaidPanicTask}: it only looks at "a mob's attack target is this maid", never at mere
 * hostile proximity.
 *
 * <p>State is keyed by UUID because a TLM brain rebuild recreates the behaviour instance; the
 * behaviour must be able to continue / stop consistently across that rebuild.
 */
public final class CombatRetreatState {
    private static final int THREAT_SCAN_INTERVAL = 5;
    private static final double THREAT_SCAN_RADIUS = 24.0;

    private static final Map<UUID, Runtime> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new ConcurrentHashMap<>();

    private CombatRetreatState() {
    }

    public static boolean isActive(EntityMaid maid) {
        // The map is shared by the integrated server and client in one JVM. A client-side maid is
        // a different entity object, so it must never be allowed to drop the server's record.
        if (maid == null || maid.level().isClientSide()) {
            return false;
        }
        if (maid.isRemoved()) {
            ACTIVE.remove(maid.getUUID());
            return false;
        }
        Runtime runtime = ACTIVE.get(maid.getUUID());
        if (runtime == null) {
            return false;
        }
        // 1.10.9: this map is static, so "save and quit to title" -> re-enter the world keeps the
        // old record in the same JVM. The reloaded maid has the same UUID but is a new entity
        // (and may live in a new Level instance); a stale record must never keep the retreat /
        // combat dispatch latch closed.
        if (runtime.owner.get() != maid || runtime.level.get() != maid.level()) {
            ACTIVE.remove(maid.getUUID(), runtime);
            return false;
        }
        return true;
    }

    /** Called from the behaviour's checkExtraStartConditions. */
    public static boolean shouldStart(EntityMaid maid) {
        if (!MaidBehaviorConfig.COMBAT_RETREAT_ENABLED.get()) {
            return false;
        }
        if (!(maid.getTask() instanceof ICombatTask)) {
            return false;
        }
        if (maid.isPassenger() || isActive(maid)) {
            return false;
        }

        long now = maid.level().getGameTime();
        Long until = COOLDOWN_UNTIL.get(maid.getUUID());
        if (until != null) {
            if (now < until) {
                return false;
            }
            COOLDOWN_UNTIL.remove(maid.getUUID());
        }

        float max = maid.getMaxHealth();
        if (maid.getHealth() > max * MaidBehaviorConfig.COMBAT_RETREAT_HEALTH.get()) {
            return false;
        }

        // The scan is deliberately throttled: a maid's brain calls this every tick.
        if (maid.tickCount % THREAT_SCAN_INTERVAL != 0) {
            return false;
        }
        return findThreat(maid) != null;
    }

    /** Starts the retreat. Returns the threat that was stored, or null if none. */
    public static LivingEntity start(EntityMaid maid) {
        LivingEntity threat = findThreat(maid);
        if (threat == null) {
            return null;
        }
        ACTIVE.put(maid.getUUID(), new Runtime(maid, threat));
        return threat;
    }

    /** Refreshes the threat at the scan interval and returns the current threat. */
    public static LivingEntity tickThreat(EntityMaid maid) {
        Runtime runtime = ACTIVE.get(maid.getUUID());
        if (runtime == null) {
            return null;
        }
        if (maid.tickCount % THREAT_SCAN_INTERVAL == 0) {
            runtime.threat = findThreat(maid);
        }
        return runtime.threat;
    }

    public static boolean hasThreat(EntityMaid maid) {
        Runtime runtime = ACTIVE.get(maid.getUUID());
        if (runtime == null || runtime.threat == null || !runtime.threat.isAlive()) {
            return false;
        }
        return runtime.threat instanceof Mob mob && mob.getTarget() == maid;
    }

    /** True once the maid is far enough from the current attacker to start eating on the move. */
    public static boolean canEat(EntityMaid maid) {
        if (!MaidBehaviorConfig.COMBAT_RETREAT_EAT.get()) {
            return false;
        }
        Runtime runtime = ACTIVE.get(maid.getUUID());
        if (runtime == null || runtime.threat == null || !runtime.threat.isAlive()) {
            return false;
        }
        double safe = MaidBehaviorConfig.COMBAT_RETREAT_SAFE_DISTANCE.get();
        return maid.distanceToSqr(runtime.threat) >= safe * safe;
    }

    public static void stop(EntityMaid maid) {
        ACTIVE.remove(maid.getUUID());
        long now = maid.level().getGameTime();
        COOLDOWN_UNTIL.put(maid.getUUID(),
                now + MaidBehaviorConfig.COMBAT_RETREAT_COOLDOWN_TICKS.get());
    }

    /** Death / task change: drop both the active record and any pending cooldown. */
    public static void clear(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        ACTIVE.remove(maid.getUUID());
        COOLDOWN_UNTIL.remove(maid.getUUID());
    }

    /**
     * 1.10.9: every record belongs to a level that no longer exists once the server stops.
     * Clearing here also releases the strong threat references held by the old records.
     */
    public static int clearAll() {
        int cleared = ACTIVE.size() + COOLDOWN_UNTIL.size();
        ACTIVE.clear();
        COOLDOWN_UNTIL.clear();
        return cleared;
    }

    /**
     * Nearest hostile mob whose attack target is this maid. The last attacker is included even when
     * it is outside the scan box, so a ranged attacker does not get ignored.
     */
    public static LivingEntity findThreat(EntityMaid maid) {
        if (maid.level().isClientSide) {
            return null;
        }

        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;

        LivingEntity last = maid.getLastHurtByMob();
        if (isThreat(last, maid)) {
            best = last;
            bestDistance = maid.distanceToSqr(last);
        }

        AABB box = maid.getBoundingBox().inflate(THREAT_SCAN_RADIUS);
        for (Mob mob : maid.level().getEntitiesOfClass(Mob.class, box, m -> isThreat(m, maid))) {
            double distance = maid.distanceToSqr(mob);
            if (distance < bestDistance) {
                best = mob;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static boolean isThreat(LivingEntity candidate, EntityMaid maid) {
        return candidate instanceof Mob mob
                && mob != maid
                && mob.isAlive()
                && mob.getTarget() == maid
                && mob.canAttack(maid);
    }

    private static final class Runtime {
        private final WeakReference<EntityMaid> owner;
        private final WeakReference<Level> level;
        private LivingEntity threat;

        private Runtime(EntityMaid maid, LivingEntity threat) {
            this.owner = new WeakReference<>(maid);
            this.level = new WeakReference<>(maid.level());
            this.threat = threat;
        }
    }
}
