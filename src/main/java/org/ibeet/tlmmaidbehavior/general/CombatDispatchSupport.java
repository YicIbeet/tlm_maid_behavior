package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * Shared sub-brain / shield / target plumbing for the two combat dispatchers (1.10.1).
 *
 * <p>General Combat and Smart Combat have deliberately separate schedulers and decisions, but the
 * mechanics in here are identical: run the sub-behaviour list, take / return the owned shield,
 * restore a recently seen target after a brain rebuild, release a stuck draw, and format a short
 * maid id. Keeping them here removes the copy without changing either scheduler.
 *
 * <p>Behaviour is identical to the pre-1.10.1 copies. The only difference is
 * {@link #releaseStuckDraw(EntityMaid, Map)}: it reuses the cached class-name classification that
 * Smart Combat got in 1.9.3, so General Combat no longer allocates a string per running
 * sub-behaviour per tick.
 */
public final class CombatDispatchSupport {
    private static final Map<Class<?>, Boolean> SHOOTING_BEHAVIOUR = new ConcurrentHashMap<>();

    private CombatDispatchSupport() {
    }

    /** Tick the running sub-behaviours and try to start the rest; logs with the caller's tag. */
    public static void runSubBrain(
            ServerLevel level,
            EntityMaid maid,
            long gameTime,
            List<BehaviorControl<? super EntityMaid>> behaviors,
            Map<BehaviorControl<? super EntityMaid>, Boolean> running,
            boolean debug,
            String tag) {
        for (BehaviorControl<? super EntityMaid> behavior : behaviors) {
            if (running.containsKey(behavior)) {
                behavior.tickOrStop(level, maid, gameTime);
                if (behavior.getStatus() == Behavior.Status.STOPPED) {
                    behavior.doStop(level, maid, gameTime);
                    running.remove(behavior);
                    if (debug) {
                        MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior]   {} stop  {} maid={}",
                                tag, simpleName(behavior), shortId(maid));
                    }
                }
            } else if (behavior.tryStart(level, maid, gameTime)) {
                running.put(behavior, Boolean.TRUE);
                if (debug) {
                    MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior]   {} start {} maid={}",
                            tag, simpleName(behavior), shortId(maid));
                }
            }
        }
    }

    /** Take a shield from the backpack when the maid has a target and an empty off hand. */
    public static boolean ensureShield(EntityMaid maid, ShieldState shield) {
        if (!MaidBehaviorConfig.AUTO_EQUIP_SHIELD.get()) {
            return false;
        }
        if (!maid.getOffhandItem().isEmpty()) {
            return false;
        }
        if (!maid.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
            return false;
        }
        if (GeneralAutoEquip.ensureShield(maid)) {
            shield.setOwned(true);
            return true;
        }
        return false;
    }

    /** Put our shield back and forget the ownership / cooldown state. */
    public static void returnShield(EntityMaid maid, ShieldState shield) {
        if (shield.owned()) {
            if (maid.isBlocking()) {
                maid.stopUsingItem();
            }
            if (GeneralAutoEquip.isShield(maid.getOffhandItem())) {
                GeneralAutoEquip.returnShield(maid);
            }
        }
        shield.setOwned(false);
        shield.reset();
    }

    /** Stop every running sub-behaviour and return an empty list for the caller's behaviours field. */
    public static List<BehaviorControl<? super EntityMaid>> stopAll(
            ServerLevel level,
            EntityMaid maid,
            long gameTime,
            Map<BehaviorControl<? super EntityMaid>, Boolean> running) {
        finishRunning(level, maid, gameTime, running);
        return List.of();
    }

    public static void finishRunning(
            ServerLevel level,
            EntityMaid maid,
            long gameTime,
            Map<BehaviorControl<? super EntityMaid>, Boolean> running) {
        for (BehaviorControl<? super EntityMaid> behavior : running.keySet()) {
            behavior.doStop(level, maid, gameTime);
        }
        running.clear();
    }

    /**
     * A brain rebuild copies memories, so this is normally a no-op. It only fills an empty
     * ATTACK_TARGET with a still-valid, recently seen target, and never resurrects one the target
     * manager already dropped. {@code valid} is the caller's current-target check.
     */
    public static void restoreTarget(
            EntityMaid maid,
            LivingEntity lastTarget,
            int lastTargetTick,
            BiPredicate<EntityMaid, LivingEntity> valid,
            boolean debug,
            String label) {
        if (maid.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
            return;
        }
        if (lastTarget == null
                || !lastTarget.isAlive()
                || lastTarget.level() != maid.level()
                || !maid.canAttack(lastTarget)
                || maid.tickCount - lastTargetTick > 100
                || maid.distanceTo(lastTarget) > 64.0F
                || !valid.test(maid, lastTarget)) {
            return;
        }
        maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, lastTarget);
        maid.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        if (!maid.getBrain().hasMemoryValue(MemoryModuleType.LOOK_TARGET)) {
            maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET,
                    new EntityTracker(lastTarget, true));
        }
        if (debug) {
            MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] {} {} after rebuild",
                    label, lastTarget.getName().getString());
        }
    }

    /**
     * TLM's shoot / crossbow / trident tasks set swingingArms(true) and some never reset it.
     * Reset it when no shooting behaviour is running; also release a stray projectile use item.
     * A shield is not a ProjectileWeaponItem, so this never lowers a shield.
     */
    public static void releaseStuckDraw(
            EntityMaid maid, Map<BehaviorControl<? super EntityMaid>, Boolean> running) {
        boolean shooting = false;
        for (BehaviorControl<?> behavior : running.keySet()) {
            if (isShooting(behavior)) {
                shooting = true;
                break;
            }
        }
        if (shooting) {
            return;
        }
        if (maid.isSwingingArms()) {
            maid.setSwingingArms(false);
        }
        if (maid.isUsingItem() && maid.getUseItem().getItem() instanceof ProjectileWeaponItem) {
            maid.stopUsingItem();
        }
    }

    public static String shortId(EntityMaid maid) {
        return maid.getUUID().toString().substring(0, 8);
    }

    public static String simpleName(BehaviorControl<? super EntityMaid> behavior) {
        String name = behavior.getClass().getName();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(dot + 1);
    }

    /** Cached "this sub-behaviour is a shooting one" classification (1.9.3, shared in 1.10.1). */
    private static boolean isShooting(BehaviorControl<?> behavior) {
        return SHOOTING_BEHAVIOUR.computeIfAbsent(behavior.getClass(), type -> {
            String name = type.getSimpleName();
            return name.contains("Shoot") || name.contains("Crossbow") || name.contains("Trident");
        });
    }
}
