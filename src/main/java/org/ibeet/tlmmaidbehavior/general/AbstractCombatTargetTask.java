package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.ai.MaidTargetTracker;
import org.ibeet.tlmmaidbehavior.ai.OwnerAssistTracker;
import org.ibeet.tlmmaidbehavior.ai.TargetGiveUpMemory;

/**
 * Shared target-manager skeleton for General Combat and Smart Combat (1.10.2).
 *
 * <p>Both tasks re-evaluate a priority list every N ticks and write the winner straight into
 * {@code ATTACK_TARGET}. The order itself differs (General has seven steps with an explicit
 * "keep current" step; Smart has six), and so do the self-defence scan and a few strictness rules,
 * but the write-back, the unreachable-timestamp reset, the owner-assist lookups, the
 * last-attacked lookup and the nearest-visible scan are identical. Those live here.
 *
 * <p>Subclasses only implement {@link #pick} - their own ordering - plus {@link #selfDefence},
 * their debug switch and their recheck interval.
 */
public abstract class AbstractCombatTargetTask extends Behavior<EntityMaid> {
    private int cooldown;

    protected AbstractCombatTargetTask() {
        // 1200 ticks (like the guard behaviours); the default 60-tick duration would stop/re-start
        // the target manager every 3 s and reset its cooldown.
        super(Map.of(), 1200);
    }

    protected abstract String tag();

    protected abstract boolean debug();

    /** The priority list. A {@code null} result keeps the current target untouched. */
    protected abstract LivingEntity pick(EntityMaid maid, ServerLevel level, LivingEntity current);

    /** Ticks until the next evaluation; called after every evaluation (allows per-maid phasing). */
    protected abstract int nextCooldown(EntityMaid maid);

    @Override
    protected final boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        return true;
    }

    @Override
    protected final boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return true;
    }

    @Override
    protected final void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        if (--this.cooldown > 0) {
            return;
        }
        this.cooldown = nextCooldown(maid);

        LivingEntity current = maid.getBrain()
                .getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        LivingEntity picked = pick(maid, level, current);
        if (picked == null) {
            // Invalid / dead targets are cleared by MaidGeneralClearStaleTarget, which runs first.
            return;
        }
        if (picked != current) {
            maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, picked);
            maid.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(picked, true));
            // A stale unreachable timestamp belongs to the old target, not this one.
            maid.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
            log(maid, current, picked, "switch");
        }
    }

    /** The mob the owner attacked. Owner-anchored, no sight; {@code fresh200} enforces TLM's age. */
    protected final LivingEntity ownerDealt(EntityMaid maid, ServerLevel level, boolean fresh200) {
        LivingEntity owner = maid.getOwner();
        if (owner == null) {
            return null;
        }
        if (owner instanceof Player player) {
            LivingEntity tracked = OwnerAssistTracker.resolveDealt(player, level);
            if (GeneralTargeting.isValid(maid, tracked, true, false)) {
                return tracked;
            }
        }
        LivingEntity target = owner.getLastHurtMob();
        if (fresh200 && target != null
                && owner.tickCount - owner.getLastHurtMobTimestamp() > 200) {
            return null;
        }
        return GeneralTargeting.isValid(maid, target, true, false) ? target : null;
    }

    /** The mob that attacked the owner. Owner-anchored, no sight; {@code fresh200} as above. */
    protected final LivingEntity ownerHurtBy(EntityMaid maid, ServerLevel level, boolean fresh200) {
        LivingEntity owner = maid.getOwner();
        if (owner == null) {
            return null;
        }
        if (owner instanceof Player player) {
            LivingEntity tracked = OwnerAssistTracker.resolveHurtBy(player, level);
            if (GeneralTargeting.isValid(maid, tracked, true, false)) {
                return tracked;
            }
        }
        LivingEntity attacker = owner.getLastHurtByMob();
        if (fresh200 && attacker != null
                && owner.tickCount - owner.getLastHurtByMobTimestamp() > 200) {
            return null;
        }
        return GeneralTargeting.isValid(maid, attacker, true, false) ? attacker : null;
    }

    /** The mob the maid last damaged, within 200 ticks; {@code skipGivenUp} drops blacklisted ones. */
    protected final LivingEntity maidLastHurt(
            EntityMaid maid, ServerLevel level, boolean skipGivenUp) {
        LivingEntity tracked = MaidTargetTracker.resolve(maid, level);
        if (GeneralTargeting.isValidMaidLastHurt(maid, tracked)
                && (!skipGivenUp || !TargetGiveUpMemory.isGivenUp(maid, tracked))) {
            return tracked;
        }
        LivingEntity last = maid.getLastHurtMob();
        if (last != null
                && maid.tickCount - maid.getLastHurtMobTimestamp() <= 200
                && GeneralTargeting.isValidMaidLastHurt(maid, last)
                && (!skipGivenUp || !TargetGiveUpMemory.isGivenUp(maid, last))) {
            return last;
        }
        return null;
    }

    /** Nearest visible configured special target (creeper / ravager by default). */
    protected final LivingEntity nearestSpecial(EntityMaid maid) {
        return maid.getBrain()
                .getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES)
                .flatMap(list -> list.findClosest(target -> GeneralTargeting.isValidSpecial(maid, target)))
                .orElse(null);
    }

    /** Nearest visible valid threat. */
    protected final LivingEntity nearest(EntityMaid maid) {
        Optional<? extends LivingEntity> nearest = maid.getBrain()
                .getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES)
                .flatMap(list -> list.findClosest(
                        target -> GeneralTargeting.isValid(maid, target, false, true)));
        return nearest.orElse(null);
    }

    protected final void log(EntityMaid maid, LivingEntity from, LivingEntity to, String reason) {
        if (!debug()) {
            return;
        }
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] {} target {} [{}] {} -> {}",
                tag(),
                reason,
                maid.getUUID().toString().substring(0, 8),
                from == null ? "-" : from.getName().getString(),
                to == null ? "-" : to.getName().getString());
    }
}
