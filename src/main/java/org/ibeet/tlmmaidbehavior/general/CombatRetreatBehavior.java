package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.phys.Vec3;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.HealMealState;
import org.ibeet.tlmmaidbehavior.ai.MaidFood;
import org.ibeet.tlmmaidbehavior.ai.MaidPotion;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.task.ICombatTask;

/**
 * 1.3.1 combat retreat / 战斗撤退.
 *
 * <p>Triggered only on General Combat, only while not riding, only when a hostile mob's attack
 * target is this maid and health is at or below the configured fraction. The movement mirrors
 * TLM's maid escape ({@code MaidRunAwayTask}): walk away from the attacker at speed 0.7. The weapon
 * is not put away or switched. Once far enough, TLM's heal meal is allowed to start and the maid
 * eats while continuing to move.
 *
 * <p>Ends when no hostile mob targets the maid, or health reaches the resume fraction. A cooldown
 * lives in {@link CombatRetreatState}.
 */
public final class CombatRetreatBehavior extends Behavior<EntityMaid> {
    private boolean eatLogged;

    public CombatRetreatBehavior() {
        super(Map.of());
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return CombatRetreatState.shouldStart(maid);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        if (!CombatRetreatState.isActive(maid)) {
            return false;
        }
        if (!(maid.getTask() instanceof ICombatTask) || maid.isPassenger()) {
            return false;
        }
        float resume = MaidBehaviorConfig.COMBAT_RETREAT_RESUME_HEALTH.get().floatValue();
        if (maid.getHealth() >= maid.getMaxHealth() * resume) {
            return false;
        }
        return CombatRetreatState.hasThreat(maid);
    }

    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
        LivingEntity threat = CombatRetreatState.start(maid);
        if (threat == null) {
            return;
        }

        maid.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        maid.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
        // 1.3.12: the old unreachable timestamp must not outlive the engagement and later clear
        // the first target the maid picks after the retreat.
        maid.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        maid.setTarget(null);

        if (maid.isMaidInSittingPose()) {
            maid.setInSittingPose(false);
        }

        this.eatLogged = false;
        setWalkAway(maid, threat);
        if (MaidBehaviorConfig.COMBAT_RETREAT_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] combat-retreat enter: maid={} hp={}/{} threat={} tick={}",
                    shortId(maid), maid.getHealth(), maid.getMaxHealth(), threat.getId(), maid.tickCount);
        }
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        LivingEntity threat = CombatRetreatState.tickThreat(maid);
        if (threat == null) {
            return;
        }

        // Start the heal meal only after the safe distance. If a bow / shield is still in use it
        // must stop first, but the item stays in the hand (no weapon swap / no sheathing).
        if (CombatRetreatState.canEat(maid)) {
            if (!this.eatLogged) {
                this.eatLogged = true;
                if (MaidBehaviorConfig.COMBAT_RETREAT_LOG.get()) {
                    MaidBehaviorMod.LOGGER.info(
                            "[tlm_maid_behavior] combat-retreat eat phase: maid={} threat={} dist={} tick={}",
                            shortId(maid), threat.getId(), maid.distanceTo(threat), maid.tickCount);
                }
            }
            if (maid.isUsingItem()
                    && !MaidFood.isFood(maid, maid.getUseItem())
                    && !MaidPotion.isDrinkingPotion(maid)) {
                maid.stopUsingItem();
            }
        }

        // Re-assert the retreat target every tick. Pickup / follow / vanilla behaviours can clear
        // or replace WALK_TARGET between two slower repaths; the maid then walks toward the item
        // or target that looks like the monster. Setting it last in the WORK behaviour keeps the
        // retreat direction authoritative while the meal is in progress.
        //
        // 1.3.13: once the heal meal is actually being eaten, the global CORE kiting behaviour
        // (priority 5) owns WALK_TARGET; do not write a second, differently configured target here.
        if (!HealMealState.isActive(maid)) {
            setWalkAway(maid, threat);
        }
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid maid, long gameTime) {
        boolean wasActive = CombatRetreatState.isActive(maid);
        CombatRetreatState.stop(maid);
        maid.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        if (wasActive && MaidBehaviorConfig.COMBAT_RETREAT_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] combat-retreat end: maid={} hp={}/{} tick={}",
                    shortId(maid), maid.getHealth(), maid.getMaxHealth(), maid.tickCount);
        }
    }

    private static String shortId(EntityMaid maid) {
        return maid.getUUID().toString().substring(0, 8);
    }

    private void setWalkAway(EntityMaid maid, LivingEntity threat) {
        double safe = MaidBehaviorConfig.COMBAT_RETREAT_SAFE_DISTANCE.get();
        Vec3 away = maid.position().subtract(threat.position());
        if (away.lengthSqr() < 1.0E-4) {
            away = new Vec3(1.0, 0.0, 0.0);
        }
        Vec3 pos = maid.position().add(away.normalize().scale(safe + 4.0));

        float speed = MaidBehaviorConfig.COMBAT_RETREAT_SPEED.get().floatValue();
        maid.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(pos, speed, 0));
    }
}
