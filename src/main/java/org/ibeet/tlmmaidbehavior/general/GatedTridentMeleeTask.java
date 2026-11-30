package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidMeleeAttack;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.TridentItem;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * TLM's melee trigger, gated to the trident melee range (85% of the current melee reach).
 *
 * <p>Without this gate {@code MaidMeleeAttack} would still swing at the full melee reach (up to
 * 2/3/5/7 blocks), i.e. outside the 85% band, while the throw task is also charging. The gate makes
 * the trident choice exclusive: inside 85% = melee, outside = throw.
 *
 * <p>1.3.17: a trident charge no longer blocks this trigger. If the melee actually starts while
 * the maid is charging, the charge is stopped immediately after the hit.
 */
public final class GatedTridentMeleeTask implements BehaviorControl<EntityMaid> {
    private final BehaviorControl<EntityMaid> inner = MaidMeleeAttack.create(20);

    @Override
    public boolean tryStart(ServerLevel level, EntityMaid maid, long gameTime) {
        boolean gate = withinRange(maid);
        boolean wasCharging = isTridentCharge(maid);
        boolean started = gate && this.inner.tryStart(level, maid, gameTime);

        if (started && wasCharging) {
            maid.stopUsingItem();
            if (maid.isSwingingArms()) {
                maid.setSwingingArms(false);
            }
        }

        if (!MaidBehaviorConfig.TRIDENT_DIAG_LOG.get()) {
            return started;
        }

        LivingEntity target = maid.getBrain()
                .getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        boolean within = target != null && maid.isWithinMeleeAttackRange(target);
        boolean nearest = target != null && maid.getBrain()
                .getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES)
                .map(list -> list.contains(target))
                .orElse(false);
        boolean cooldown = maid.getBrain()
                .hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN);
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] trident-melee gate={} inner={} charge={} maid={} target={} "
                        + "dist={} enter={} using={} blocking={} canSee={} within={} nearest={} "
                        + "cooldown={} hand={}",
                gate, started, wasCharging, shortId(maid),
                target == null ? "-" : target.getId(),
                target == null ? "-" : String.format("%.2f", maid.distanceTo(target)),
                String.format("%.2f", TridentMeleeRange.enter(maid)),
                maid.isUsingItem(), maid.isBlocking(),
                target != null && maid.canSee(target), within, nearest, cooldown,
                maid.getMainHandItem().getItem());
        return started;
    }

    @Override
    public void tickOrStop(ServerLevel level, EntityMaid maid, long gameTime) {
        this.inner.tickOrStop(level, maid, gameTime);
    }

    @Override
    public void doStop(ServerLevel level, EntityMaid maid, long gameTime) {
        this.inner.doStop(level, maid, gameTime);
    }

    @Override
    public Behavior.Status getStatus() {
        return this.inner.getStatus();
    }

    @Override
    public String debugString() {
        return this.inner.debugString();
    }

    private static String shortId(EntityMaid maid) {
        return maid.getUUID().toString().substring(0, 8);
    }

    private static boolean withinRange(EntityMaid maid) {
        // Food / potion / bow / crossbow still block melee. A trident charge does not: 1.3.17 lets
        // the melee trigger interrupt it. A raised shield is also allowed.
        if (maid.isUsingItem() && !maid.isBlocking() && !isTridentCharge(maid)) {
            return false;
        }
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        return target != null && TridentMeleeRange.within(maid, maid.distanceTo(target));
    }

    private static boolean isTridentCharge(EntityMaid maid) {
        return maid.isUsingItem() && maid.getUseItem().getItem() instanceof TridentItem;
    }
}
