package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.AbstractCombatDispatch;
import org.ibeet.tlmmaidbehavior.general.GeneralAutoEquip;
import org.ibeet.tlmmaidbehavior.general.MaidFriendlyFireTask;
import org.ibeet.tlmmaidbehavior.general.MaidGeneralClearStaleTarget;
import org.ibeet.tlmmaidbehavior.general.MaidGuardShieldTask;
import org.ibeet.tlmmaidbehavior.general.WeaponMode;
import org.ibeet.tlmmaidbehavior.general.WeaponSwap;
import org.ibeet.tlmmaidbehavior.task.TaskSmartCombat;

/**
 * Smart Combat scheduler.
 *
 * <p>1.10.2: the enter / resume / suspend / exit lifecycle lives in
 * {@link AbstractCombatDispatch}; this class keeps the two decisions that make Smart Combat
 * different:
 * <ul>
 *   <li>the target manager ({@link SmartCombatTargetTask}, six levels);</li>
 *   <li>the main-hand weapon plan ({@link SmartWeaponPlanner} + {@link SmartWeaponSwap}).</li>
 * </ul>
 *
 * <p>A mode change rebuilds the sub-brain; a same-category swap (e.g. tool -&gt; sword) does not.
 * The plan is re-evaluated every {@code weapon_recheck_ticks} and immediately after a target change.
 */
public final class SmartCombatDispatch extends AbstractCombatDispatch {
    private SmartWeaponPlan plan = SmartWeaponPlan.NONE;
    private int weaponCounter;
    private int weaponPhase;
    private boolean phaseApplied;
    private boolean weaponDirty = true;
    private int shieldRescan;
    private boolean hadTarget;
    private int chargedSince = -1;
    // 1.9.3: config values read once per enter instead of 2~4 ConfigValue#get() per tick.
    private int weaponRecheckTicks = 5;
    private int shieldReturnTicks;
    private double cancelDrawRange;
    private boolean lowerShieldForRanged;

    public SmartCombatDispatch(boolean ride) {
        super(ride);
    }

    @Override
    protected String tag() {
        return "smart";
    }

    @Override
    protected boolean debug() {
        return MaidBehaviorConfig.SMART_DEBUG_LOG.get();
    }

    @Override
    protected boolean onSameTask(EntityMaid maid) {
        return maid.getTask() instanceof TaskSmartCombat;
    }

    @Override
    protected WeaponMode initialMode(EntityMaid maid) {
        return SmartWeaponModes.initial(maid);
    }

    @Override
    protected BiPredicate<EntityMaid, LivingEntity> targetValidity() {
        return SmartCombatTargeting::isValidCurrent;
    }

    @Override
    protected String restoreLogLabel() {
        return "smart restored target";
    }

    @Override
    protected void onEnter(ServerLevel level, EntityMaid maid) {
        this.refreshConfig(maid);
        this.weaponCounter = 0;
        this.phaseApplied = false;
        this.weaponDirty = true;
        this.shieldRescan = 0;
        this.chargedSince = -1;
        this.hadTarget = false;
        this.plan = SmartWeaponPlan.NONE;
    }

    @Override
    protected void onConfigReload(EntityMaid maid) {
        this.refreshConfig(maid);
        this.weaponDirty = true;
    }

    @Override
    protected void onExit(EntityMaid maid) {
        this.plan = SmartWeaponPlan.NONE;
        this.chargedSince = -1;
    }

    @Override
    protected void onTargetChanged(
            EntityMaid maid, LivingEntity previous, LivingEntity current) {
        this.weaponDirty = true;
    }

    @Override
    protected void onShieldPhase(EntityMaid maid, LivingEntity target) {
        if (target != null && !this.hadTarget) {
            ensureShield(maid);
        }
        this.hadTarget = target != null;
        if (++this.shieldRescan >= 20) {
            this.shieldRescan = 0;
            ensureShield(maid);
        }
    }

    @Override
    protected int shieldReturnTicks() {
        return this.shieldReturnTicks;
    }

    @Override
    protected WeaponMode advance(ServerLevel level, EntityMaid maid, LivingEntity target) {
        boolean charged = CrossbowItem.isCharged(maid.getMainHandItem());
        if (charged) {
            if (this.chargedSince < 0) {
                this.chargedSince = maid.tickCount;
            }
        } else {
            this.chargedSince = -1;
        }

        int recheck = this.weaponRecheckTicks;
        if (this.behaviors.isEmpty()) {
            // A resume that never built (for example a fresh enter delayed by a potion assist)
            // must plan before building, otherwise it could build with a stale / null mode.
            this.weaponDirty = true;
        }
        if (this.weaponDirty || ++this.weaponCounter >= recheck) {
            // 1.9.3: the first plan keeps its immediate timing, then the counter restarts at a
            // per-maid phase so N maids do not all re-scan their backpack on the same tick.
            this.weaponCounter = this.phaseApplied ? 0 : this.weaponPhase;
            this.phaseApplied = true;
            this.weaponDirty = false;
            this.plan = SmartWeaponPlanner.plan(
                    maid, target, SmartWeaponModes.categoryOf(this.mode));
            logPlan(maid, target);
        }

        boolean wantsSwap = this.plan.category() != WeaponCategory.NONE
                && !this.plan.keep()
                && !this.plan.stack().isEmpty()
                && !WeaponSwap.matchesMainHand(maid, this.plan.stack());
        if (wantsSwap
                && SmartWeaponModes.isMelee(this.mode)
                && maid.isBlocking()
                && this.lowerShieldForRanged
                && (this.plan.category() == WeaponCategory.RANGED
                    || this.plan.category() == WeaponCategory.TRIDENT)) {
            // The shield's own weapon window only opens in a ranged mode; in melee mode it would
            // otherwise keep the shield up and block the swap forever.
            maid.stopUsingItem();
        }
        if (wantsSwap
                && this.plan.category() == WeaponCategory.MELEE
                && this.cancelDrawRange > 0.0
                && target != null
                && maid.distanceTo(target) <= this.cancelDrawRange
                && GeneralAutoEquip.isRangedCharge(maid)) {
            // 1.9.3: the target is already this close and the plan wants melee. Do not finish the
            // bow draw / crossbow load / trident charge first - release it and let the swap below
            // happen in the same tick. Only reached when a melee swap really is pending, so a maid
            // without a melee weapon never cancels and re-draws in a loop.
            maid.stopUsingItem();
            maid.setSwingingArms(false);
            debug("smart cancel ranged draw at {} (<= {})",
                    String.format("%.2f", maid.distanceTo(target)), this.cancelDrawRange);
        }
        if (wantsSwap) {
            ItemStack previous = maid.getMainHandItem().copy();
            int waited = this.chargedSince < 0 ? -1 : maid.tickCount - this.chargedSince;
            if (SmartWeaponSwap.ensure(maid, this.plan, this.chargedSince)) {
                this.chargedSince = -1;
                if (MaidBehaviorConfig.SMART_DEBUG_LOG.get()) {
                    MaidBehaviorMod.LOGGER.info(
                            "[tlm_maid_behavior] smart swap {} -> {} plan={} dist={} waited={}",
                            previous.getItem(),
                            maid.getMainHandItem().getItem(),
                            this.plan.reason(),
                            target == null ? "-" : String.format("%.2f", maid.distanceTo(target)),
                            waited);
                }
            }
        }

        WeaponMode next = this.mode;
        if (this.plan.category() != WeaponCategory.NONE
                && WeaponSwap.matchesMainHand(maid, this.plan.stack())) {
            next = SmartWeaponModes.forCategory(this.plan.category(), maid);
        }
        if (next != null && !SmartWeaponModes.isValid(next, maid.getMainHandItem())) {
            next = SmartWeaponModes.initial(maid);
        }
        if (next == null) {
            next = SmartWeaponModes.initial(maid);
        }
        return next;
    }

    /**
     * 1.9.3: read the hot config values once per enter (they only change on a config reload) and
     * derive this maid's re-plan phase, so N maids do not all re-scan on the same tick.
     */
    private void refreshConfig(EntityMaid maid) {
        this.weaponRecheckTicks = Math.max(1, MaidBehaviorConfig.SMART_WEAPON_RECHECK_TICKS.get());
        this.shieldReturnTicks = MaidBehaviorConfig.GENERAL_SHIELD_RETURN_TICKS.get();
        this.cancelDrawRange = MaidBehaviorConfig.SMART_CANCEL_RANGED_DRAW_RANGE.get();
        this.lowerShieldForRanged = MaidBehaviorConfig.SMART_LOWER_SHIELD_FOR_RANGED.get();
        this.weaponPhase = Math.floorMod(maid.getId(), this.weaponRecheckTicks);
    }

    @Override
    protected List<BehaviorControl<? super EntityMaid>> build(EntityMaid maid) {
        List<BehaviorControl<? super EntityMaid>> list = new ArrayList<>();
        list.add(new MaidGeneralClearStaleTarget(SmartCombatTargeting::isValidCurrent));
        list.add(new SmartCombatTargetTask());
        if (!this.mode.melee()) {
            list.add(new MaidFriendlyFireTask());
        }
        if (!this.ride) {
            list.add(SmartPositionTasks.forMode(this.mode, maid));
        }
        // Shield first: the close-range raise must win over melee / throw in the same tick.
        list.add(new MaidGuardShieldTask(this.shield, this.mode));
        list.addAll(this.mode.attackTasks(maid));
        return list;
    }

    @Override
    protected void logEnter(EntityMaid maid) {
        debug("smart dispatch enter #{} (ride={}) mode={} maid={} tick={}",
                this.enters, this.ride, this.mode.id(), shortId(maid), maid.tickCount);
    }

    @Override
    protected void logRebuild(EntityMaid maid, WeaponMode next) {
        if (MaidBehaviorConfig.SMART_DEBUG_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] smart mode {} -> {} behaviors={} maid={} tick={}",
                    this.mode == null ? "-" : this.mode.id(),
                    next.id(), this.behaviors.size(), shortId(maid), maid.tickCount);
        }
    }

    @Override
    protected void onShieldTaken(EntityMaid maid) {
        debug("smart shield taken");
    }

    private void logPlan(EntityMaid maid, LivingEntity target) {
        if (!MaidBehaviorConfig.SMART_DEBUG_LOG.get()) {
            return;
        }
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] smart plan dist={} water={} current={} -> {} stack={} reason={}",
                target == null ? "-" : String.format("%.2f", maid.distanceTo(target)),
                target != null && target.isInWaterOrBubble(),
                SmartWeaponModes.categoryOf(this.mode),
                this.plan.category(),
                this.plan.stack().isEmpty() ? "-" : this.plan.stack().getItem(),
                this.plan.reason());
    }

    private static void debug(String format, Object... args) {
        if (MaidBehaviorConfig.SMART_DEBUG_LOG.get()) {
            MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] " + format, args);
        }
    }
}
