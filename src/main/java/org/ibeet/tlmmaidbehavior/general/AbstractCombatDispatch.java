package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.init.InitEntities;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.MealLockState;
import org.ibeet.tlmmaidbehavior.ai.PotionAssistState;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * Shared scheduler for General Combat and Smart Combat (1.10.2).
 *
 * <p>The two tasks have deliberately separate decisions - what target, which weapon - but the same
 * lifecycle: enter once per session, treat a brain rebuild / WORK re-activation as a suspend +
 * resume, take and return the owned shield, track the last seen target, rebuild the sub-brain when
 * the mode changes, tick the running sub-behaviours and release a stuck draw.
 *
 * <p>This base owns that lifecycle plus the per-tick order. Subclasses only answer:
 * <ul>
 *   <li>which task / debug switch / validity function this scheduler belongs to;</li>
 *   <li>what to do on enter / exit and on the shield phase;</li>
 *   <li>{@link #advance} - the decision step: rescan equipment (General) or plan and swap a weapon
 *       (Smart), returning the weapon mode to use for the rest of the tick;</li>
 *   <li>how to build the sub-behaviour list.</li>
 * </ul>
 *
 * <p>Log strings are part of the acceptance evidence and must stay byte-identical; the hooks
 * {@link #logEnter}, {@link #logRebuild}, {@link #logModeApplied} and {@link #onShieldTaken} exist
 * only to keep each task's existing text.
 */
public abstract class AbstractCombatDispatch extends Behavior<EntityMaid> implements CombatDispatch {
    protected final boolean ride;
    protected final ShieldState shield = new ShieldState();
    protected final Map<BehaviorControl<? super EntityMaid>, Boolean> running = new IdentityHashMap<>();
    protected WeaponMode mode;
    protected List<BehaviorControl<? super EntityMaid>> behaviors = List.of();
    protected LivingEntity lastTarget;
    protected LivingEntity lastSeenTarget;
    protected int lastTargetTick;
    protected int noTargetTicks;
    protected int enters;
    protected int resumes;
    private int configRevision;
    private boolean live;

    protected AbstractCombatDispatch(boolean ride) {
        super(Map.of());
        this.ride = ride;
    }

    @Override
    public final boolean isRide() {
        return this.ride;
    }

    // ---------------------------------------------------------------- subclass contract

    /** Log prefix / sub-behaviour tag, "general" or "smart". */
    protected abstract String tag();

    /** Debug switch for this task. */
    protected abstract boolean debug();

    /** True while the maid still runs this scheduler's task (used to tell suspend from exit). */
    protected abstract boolean onSameTask(EntityMaid maid);

    /** Mode to use when none is known yet (an enter usually happens before the first target). */
    protected abstract WeaponMode initialMode(EntityMaid maid);

    /** Kept-current check handed to {@link CombatDispatchSupport#restoreTarget}. */
    protected abstract BiPredicate<EntityMaid, LivingEntity> targetValidity();

    /** Log label for the restored-target line ("restored target" / "smart restored target"). */
    protected abstract String restoreLogLabel();

    protected abstract void onEnter(ServerLevel level, EntityMaid maid);

    protected abstract void onExit(EntityMaid maid);

    /** Called when the target memory changes, before the last-target bookkeeping. */
    protected abstract void onTargetChanged(
            EntityMaid maid, LivingEntity previous, LivingEntity current);

    /** Per-tick shield housekeeping that differs (General's rescan vs Smart's 20-tick refresh). */
    protected abstract void onShieldPhase(EntityMaid maid, LivingEntity target);

    /** Ticks without a target before an owned shield is returned. */
    protected abstract int shieldReturnTicks();

    /**
     * The decision step: may take a shield / swap a weapon / cancel a draw, and returns the mode
     * the sub-brain should run. Returning {@code null} keeps the current mode.
     */
    protected abstract WeaponMode advance(ServerLevel level, EntityMaid maid, LivingEntity target);

    protected abstract List<BehaviorControl<? super EntityMaid>> build(EntityMaid maid);

    protected abstract void logEnter(EntityMaid maid);

    protected abstract void logRebuild(EntityMaid maid, WeaponMode next);

    protected void logModeApplied(EntityMaid maid) {
    }

    /** 1.10.4: refresh cached config values after an in-game config change. */
    protected void onConfigReload(EntityMaid maid) {
    }

    /**
     * 1.10.10: called at the very start of every tick, before the {@code paused} check. A
     * subclass may return false to hold the dispatch for this tick (Smart Combat uses it while a
     * post-retreat meal / potion is still in use, so the melee position task cannot close the
     * distance before the one-shot weapon re-plan).
     */
    protected boolean beforeTick(EntityMaid maid) {
        return true;
    }

    protected abstract void onShieldTaken(EntityMaid maid);

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected final boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return true;
    }

    @Override
    protected final boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return true;
    }

    @Override
    protected final void start(ServerLevel level, EntityMaid maid, long gameTime) {
        if (paused(maid)) {
            return;
        }
        if (this.live && !this.behaviors.isEmpty()) {
            // Brain rebuild / activity re-activation: resume, do not re-initialise.
            this.resumes++;
            restoreTarget(maid);
            if (debug()) {
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior] {} dispatch resume #{} live={} behaviors={} running={} maid={} tick={}",
                        tag(), this.resumes, this.live, this.behaviors.size(), this.running.size(),
                        shortId(maid), maid.tickCount);
            }
            return;
        }
        enter(level, maid, true);
    }

    @Override
    protected final void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        if (!beforeTick(maid)) {
            return;
        }
        if (paused(maid)) {
            return;
        }
        if (!this.live) {
            // start() returned early because a potion assist / retreat / meal lock was active. The
            // first tick that actually runs is the real enter (same counters, no extra log line).
            enter(level, maid, false);
        }

        boolean configChanged = false;
        int currentRevision = MaidBehaviorConfig.revision();
        if (currentRevision != this.configRevision) {
            this.configRevision = currentRevision;
            configChanged = true;
            onConfigReload(maid);
        }

        LivingEntity target = maid.getBrain()
                .getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        LivingEntity previousSeen = this.lastSeenTarget;
        if (target != previousSeen) {
            this.lastSeenTarget = target;
            onTargetChanged(maid, previousSeen, target);
        }
        if (target != null) {
            this.lastTarget = target;
            this.lastTargetTick = maid.tickCount;
            this.noTargetTicks = 0;
        } else {
            // The target manager dropped it; do not resurrect it on the next rebuild.
            this.lastTarget = null;
            this.noTargetTicks++;
        }

        this.shield.tick(maid.tickCount);
        if (this.shield.owned()
                && !GeneralAutoEquip.isShield(maid.getOffhandItem())
                && !maid.isUsingItem()) {
            // Player replaced / took our shield (or it broke). Stop tracking it.
            this.shield.setOwned(false);
        }
        if (this.shield.owned() && this.noTargetTicks >= shieldReturnTicks()) {
            returnShield(maid);
        }
        onShieldPhase(maid, target);

        WeaponMode next = advance(level, maid, target);
        if (next == null) {
            next = this.mode;
        }
        if (next != this.mode || this.behaviors.isEmpty() || configChanged) {
            logRebuild(maid, next);
            stopAll(level, maid, gameTime);
            this.mode = next;
            this.behaviors = build(maid);
            ensureShield(maid);
            logModeApplied(maid);
        }

        runSubBrain(level, maid, gameTime);
        releaseStuckDraw(maid);
    }

    @Override
    protected final void stop(ServerLevel level, EntityMaid maid, long gameTime) {
        // TLM / addons rebuild the brain on setTask / setSchedule / GUI refresh. During that
        // rebuild the maid is still on this task and WORK is still the active activity;
        // keep the sub-behaviours running so a bow draw / shield is not cancelled every 3 s.
        Activity work = this.ride ? InitEntities.RIDE_WORK.get() : Activity.WORK;
        boolean sameTask = onSameTask(maid);
        boolean workActive = maid.getBrain().isActive(work);
        if (debug()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] {} dispatch stop sameTask={} workActive={} live={} behaviors={} maid={} tick={} task={}",
                    tag(), sameTask, workActive, this.live, this.behaviors.size(), shortId(maid),
                    maid.tickCount, maid.getTask() == null ? "-" : maid.getTask().getUid());
        }
        if (sameTask && workActive) {
            return; // suspend
        }

        this.live = false;
        CombatDispatchSupport.finishRunning(level, maid, gameTime, this.running);
        this.behaviors = List.of();
        this.mode = null;
        onExit(maid);
        returnShield(maid);
        if (debug()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] {} dispatch exit enters={} resumes={} tick={}",
                    tag(), this.enters, this.resumes, maid.tickCount);
        }
    }

    private void enter(ServerLevel level, EntityMaid maid, boolean log) {
        this.live = true;
        this.enters++;
        this.configRevision = MaidBehaviorConfig.revision();
        this.noTargetTicks = 0;
        this.lastSeenTarget = null;
        onEnter(level, maid);
        if (this.mode == null) {
            this.mode = initialMode(maid);
        }
        restoreTarget(maid);
        if (log) {
            logEnter(maid);
        }
    }

    private static boolean paused(EntityMaid maid) {
        return PotionAssistState.isActive(maid)
                || CombatRetreatState.isActive(maid) || MealLockState.isActive(maid);
    }

    // ---------------------------------------------------------------- shared plumbing

    protected final void runSubBrain(ServerLevel level, EntityMaid maid, long gameTime) {
        CombatDispatchSupport.runSubBrain(level, maid, gameTime, this.behaviors, this.running,
                debug(), tag());
    }

    protected final void ensureShield(EntityMaid maid) {
        if (CombatDispatchSupport.ensureShield(maid, this.shield)) {
            onShieldTaken(maid);
        }
    }

    protected final void returnShield(EntityMaid maid) {
        CombatDispatchSupport.returnShield(maid, this.shield);
    }

    protected final void stopAll(ServerLevel level, EntityMaid maid, long gameTime) {
        this.behaviors = CombatDispatchSupport.stopAll(level, maid, gameTime, this.running);
    }

    protected final void releaseStuckDraw(EntityMaid maid) {
        CombatDispatchSupport.releaseStuckDraw(maid, this.running);
    }

    /**
     * A brain rebuild copies memories, so this is normally a no-op. It only fills an empty
     * ATTACK_TARGET with a still-valid, recently seen target, and never resurrects one the target
     * manager already dropped.
     */
    protected final void restoreTarget(EntityMaid maid) {
        CombatDispatchSupport.restoreTarget(maid, this.lastTarget, this.lastTargetTick,
                targetValidity(), debug(), restoreLogLabel());
    }

    /** A hostile hit landed (or was blocked by the shield): restart the weapon patience timer. */
    @Override
    public final void onMaidHurt(int now) {
        this.shield.onHurt(now);
    }

    /** The ranged weapon fired: close the window and let the shield come back up. */
    @Override
    public final void onRangedAttack(EntityMaid maid) {
        this.shield.onFired(maid.tickCount);
    }

    protected static String shortId(EntityMaid maid) {
        return CombatDispatchSupport.shortId(maid);
    }
}
