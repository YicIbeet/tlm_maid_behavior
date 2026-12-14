package org.ibeet.tlmmaidbehavior.ai;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.github.tartaricacid.touhoulittlemaid.entity.item.EntityPowerPoint;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.init.InitEntities;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * 1.2.2 follow-mode chain pickup state (per maid).
 *
 * <p>The chain is driven by one state per maid:
 * <ul>
 *   <li>{@code walkTarget} — the entity the maid is actively walking towards for a pickup
 *       (recorded when TLM's task or our chain task sets the walk target). Only a pickup of
 *       <em>this</em> entity refreshes the window; anything absorbed while just passing by is
 *       deliberately ignored ("absorbed on the way does not count").</li>
 *   <li>{@code windowEnd} — the chain stays active until this tick. A successful active pickup
 *       opens the window for {@code chain_window_ticks + 1} ticks (so the retry can fire on the
 *       next tick); the first empty retry afterwards keeps it until {@code retry + chain_window_ticks}
 *       and can only extend the window once per pickup.</li>
 * </ul>
 *
 * <p>While a session is active the follow gate suppresses {@code MaidFollowOwnerTask}, so the maid
 * neither follows nor teleports until the window closes (about 9 ticks after the last pickup).
 *
 * <p>Only runs in follow mode ({@code !isHomeModeEnable()}), and only when the chain feature is
 * enabled ({@code chain_enabled} + {@code follow_gate = MIXIN}).
 */
public final class PickupChainState {
    private static final Map<UUID, State> STATES = new HashMap<>();

    private PickupChainState() {
    }

    private static final class State {
        private Entity walkTarget;
        private long windowEnd;
        private long lastPickupAt;
        private boolean emptyArmed;
        private boolean gateLogged;
        private boolean endLogged;
    }

    /** Chain feature is on and the follow gate is allowed to touch TLM's follow task. */
    public static boolean isEnabled() {
        return MaidBehaviorConfig.PICKUP_CHAIN_ENABLED.get()
                && MaidBehaviorConfig.FOLLOW_GATE.get() == MaidBehaviorConfig.FollowGate.MIXIN;
    }

    /** Records the entity the maid is walking towards for a pickup (TLM task or chain task). */
    public static void onWalkStart(EntityMaid maid, Entity target, String source) {
        if (!isEnabled() || target == null || maid.level().isClientSide() || maid.isHomeModeEnable()) {
            return;
        }
        State state = state(maid);
        state.walkTarget = target;
        debug(maid, "pickup-walk ({}) target={} dist={}", source, describe(target),
                String.format("%.1f", maid.distanceTo(target)));
    }

    /** A pickup arrived; it refreshes the chain only when it is the entity we walked to. */
    public static void onPickedUp(EntityMaid maid, Entity picked) {
        if (!isEnabled() || picked == null || maid.level().isClientSide() || maid.isHomeModeEnable()) {
            return;
        }
        State state = peek(maid);
        if (state == null || state.walkTarget == null || !sameEntity(state.walkTarget, picked)) {
            return; // contact pickup (pushEntities on the way): not counted
        }
        long now = maid.level().getGameTime();
        boolean freshSession = now >= state.windowEnd;
        state.walkTarget = null;
        eraseStaleWalkTarget(maid, picked);
        // +1: the retry runs on the next tick, so the window must still be open then.
        state.windowEnd = now + Math.max(1, windowTicks()) + 1;
        state.emptyArmed = true;
        state.lastPickupAt = now;
        state.endLogged = false;
        if (freshSession) {
            state.gateLogged = false;
        }
        debug(maid, "chain-open kind={} windowEnd={} pickupAt={}",
                describe(picked), state.windowEnd, now);
    }

    /** The chain task ran but found no usable target; extend the window once per pickup. */
    public static void onEmptyAttempt(EntityMaid maid) {
        if (!isEnabled() || maid.level().isClientSide()) {
            return;
        }
        State state = peek(maid);
        if (state == null || !state.emptyArmed) {
            return;
        }
        state.emptyArmed = false;
        long now = maid.level().getGameTime();
        state.windowEnd = Math.max(state.windowEnd, now + windowTicks());
        debug(maid, "chain-empty list={} windowEnd={}", visibleCount(maid), state.windowEnd);
    }

    public static boolean isWindowOpen(EntityMaid maid) {
        State state = peek(maid);
        if (state == null) {
            return false;
        }
        long now = maid.level().getGameTime();
        if (now < state.windowEnd) {
            return true;
        }
        if (state.windowEnd > 0 && !state.endLogged) {
            state.endLogged = true;
            debug(maid, "chain-end windowEnd={} lastPickupAt={}", state.windowEnd, state.lastPickupAt);
        }
        return false;
    }

    /** Window open, or the maid is on an active pickup walk (the first item counts too). */
    public static boolean isActive(EntityMaid maid) {
        if (isWindowOpen(maid)) {
            return true;
        }
        State state = peek(maid);
        return state != null && state.walkTarget != null && state.walkTarget.isAlive()
                && walkTargetPointsTo(maid, state.walkTarget);
    }

    /** One log line per session when the follow gate starts suppressing because of a chain. */
    public static boolean markGateLogged(EntityMaid maid) {
        State state = state(maid);
        if (state.gateLogged) {
            return false;
        }
        state.gateLogged = true;
        return true;
    }

    /** Cheap per-tick cleanup for removed / dead maids (called from the maid tick event). */
    public static void tick(EntityMaid maid) {
        State state = peek(maid);
        if (state != null && (maid.isRemoved() || !maid.isAlive())) {
            STATES.remove(maid.getUUID());
        }
    }

    public static void clear(EntityMaid maid) {
        STATES.remove(maid.getUUID());
    }

    /** 1.10.9: server stopped, so a stale window / walk target must not suppress follow. */
    public static int clearAll() {
        int cleared = STATES.size();
        STATES.clear();
        return cleared;
    }

    private static State state(EntityMaid maid) {
        return STATES.computeIfAbsent(maid.getUUID(), ignored -> new State());
    }

    private static State peek(EntityMaid maid) {
        return STATES.get(maid.getUUID());
    }

    private static int windowTicks() {
        return MaidBehaviorConfig.PICKUP_CHAIN_WINDOW_TICKS.get();
    }

    private static boolean sameEntity(Entity first, Entity second) {
        return first != null && second != null
                && (first == second || first.getUUID().equals(second.getUUID()));
    }

    /**
     * 1.1.2 diagnosed a one-tick race: right after a pickup WALK_TARGET still pointed at the
     * (already dead) item. The chain task requires WALK_TARGET to be absent, so clearing it here
     * is what makes the "next tick" retry possible at all.
     */
    private static void eraseStaleWalkTarget(EntityMaid maid, Entity picked) {
        Brain<EntityMaid> brain = maid.getBrain();
        brain.getMemory(MemoryModuleType.WALK_TARGET).ifPresent(target -> {
            if (target.getTarget() instanceof EntityTracker tracker
                    && sameEntity(tracker.getEntity(), picked)) {
                brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            }
        });
    }

    private static boolean walkTargetPointsTo(EntityMaid maid, Entity entity) {
        return maid.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                .map(target -> target.getTarget() instanceof EntityTracker tracker
                        && sameEntity(tracker.getEntity(), entity))
                .orElse(false);
    }

    private static int visibleCount(EntityMaid maid) {
        return maid.getBrain().getMemory(InitEntities.VISIBLE_PICKUP_ENTITIES.get())
                .map(java.util.List::size)
                .orElse(0);
    }

    private static String describe(Entity entity) {
        if (entity instanceof ItemEntity) {
            return "item";
        }
        if (entity instanceof AbstractArrow) {
            return "arrow";
        }
        if (entity instanceof ExperienceOrb) {
            return "xp";
        }
        if (entity instanceof EntityPowerPoint) {
            return "powerpoint";
        }
        return entity.getType().toString();
    }

    private static void debug(EntityMaid maid, String format, Object... args) {
        if (!MaidBehaviorConfig.PICKUP_DEBUG_LOG.get()) {
            return;
        }
        MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] " + format, args);
    }
}
