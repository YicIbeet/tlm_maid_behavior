package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.task.TaskGeneralCombat;

/**
 * General Combat scheduler: fill-only equipment plus the guard-style target manager.
 *
 * <p>1.10.2: the enter / resume / suspend / exit lifecycle lives in
 * {@link AbstractCombatDispatch}; this class only answers "what does this task decide each tick".
 * The decision is deliberately simple - rescan the equipment on a timer and use whatever weapon the
 * main hand already holds ({@link WeaponModes#select}). It never swaps a real weapon by distance.
 *
 * <p>Idempotency contract: a brain rebuild or a WORK activity re-activation is a <b>suspend +
 * resume</b>, not a new combat. A resume must not re-scan the backpack, reset the sub-behaviour
 * list, rewrite a target that still exists, or reset the shield cooldown / ownership.
 */
public final class GeneralCombatDispatch extends AbstractCombatDispatch {
    private int rescanCounter;

    public GeneralCombatDispatch(boolean ride) {
        super(ride);
    }

    @Override
    protected String tag() {
        return "general";
    }

    @Override
    protected boolean debug() {
        return MaidBehaviorConfig.DEBUG_TARGET_LOG.get();
    }

    @Override
    protected boolean onSameTask(EntityMaid maid) {
        return maid.getTask() instanceof TaskGeneralCombat;
    }

    @Override
    protected WeaponMode initialMode(EntityMaid maid) {
        return WeaponModes.select(maid);
    }

    @Override
    protected BiPredicate<EntityMaid, LivingEntity> targetValidity() {
        return GeneralTargeting::isValidCurrent;
    }

    @Override
    protected String restoreLogLabel() {
        return "restored target";
    }

    @Override
    protected void onEnter(ServerLevel level, EntityMaid maid) {
        this.rescanCounter = 0;
        GeneralAutoEquip.ensure(maid);
    }

    @Override
    protected void onExit(EntityMaid maid) {
    }

    @Override
    protected void onTargetChanged(
            EntityMaid maid, LivingEntity previous, LivingEntity current) {
    }

    @Override
    protected void onShieldPhase(EntityMaid maid, LivingEntity target) {
    }

    @Override
    protected int shieldReturnTicks() {
        return MaidBehaviorConfig.GENERAL_SHIELD_RETURN_TICKS.get();
    }

    @Override
    protected WeaponMode advance(ServerLevel level, EntityMaid maid, LivingEntity target) {
        int rescanTicks = MaidBehaviorConfig.RESCAN_TICKS.get();
        if (rescanTicks > 0 && ++this.rescanCounter >= rescanTicks) {
            this.rescanCounter = 0;
            GeneralAutoEquip.ensure(maid);
            ensureShield(maid);
        }
        return WeaponModes.select(maid);
    }

    @Override
    protected List<BehaviorControl<? super EntityMaid>> build(EntityMaid maid) {
        List<BehaviorControl<? super EntityMaid>> list = new ArrayList<>();
        list.add(new MaidGeneralClearStaleTarget());
        list.add(new MaidCombatTargetTask());
        // Friendly-fire gate only makes sense for projectile modes.
        if (!this.mode.melee()) {
            list.add(new MaidFriendlyFireTask());
        }
        if (!this.ride) {
            list.add(this.mode.positionTask(maid));
        }
        // Shield first: the close-range raise must win over melee / throw in the same tick.
        list.add(new MaidGuardShieldTask(this.shield, this.mode));
        list.addAll(this.mode.attackTasks(maid));
        return list;
    }

    @Override
    protected void logEnter(EntityMaid maid) {
        if (debug()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] general dispatch enter #{} (ride={}) maid={} tick={}",
                    this.enters, this.ride, shortId(maid), maid.tickCount);
        }
    }

    @Override
    protected void logRebuild(EntityMaid maid, WeaponMode next) {
        if (debug()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] general rebuild reason: next={} mode={} behaviors={} running={} maid={} tick={}",
                    next.id(), this.mode == null ? "-" : this.mode.id(), this.behaviors.size(),
                    this.running.size(), shortId(maid), maid.tickCount);
        }
    }

    @Override
    protected void logModeApplied(EntityMaid maid) {
        if (debug()) {
            MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] general mode -> {}", this.mode.id());
        }
    }

    @Override
    protected void onShieldTaken(EntityMaid maid) {
        if (debug()) {
            MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] shield taken");
        }
    }
}
