package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.GatedTridentTargetTask;

/**
 * {@link GatedTridentTargetTask} with Smart Combat's water / distance gate.
 *
 * <p>A trident is only thrown when the target is beyond {@code ranged_switch_range}, in water
 * (unless {@code trident_water_only} is off) and visible. Inside that distance the mode should have
 * switched to {@code MeleeMode}; until the next plan tick this task stays silent instead of throwing.
 */
public final class WaterGatedTridentTargetTask extends GatedTridentTargetTask {
    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
        if (!canThrow(maid)) {
            return;
        }
        super.start(level, maid, gameTime);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        if (!canThrow(maid)) {
            // Target entered melee range / left the water / lost sight while charging: cancel the
            // throw instead of leaving the maid stuck in an item-use pose that never releases.
            if (maid.isUsingItem()) {
                maid.stopUsingItem();
            }
            if (maid.isSwingingArms()) {
                maid.setSwingingArms(false);
            }
            return;
        }
        super.tick(level, maid, gameTime);
    }

    private static boolean canThrow(EntityMaid maid) {
        LivingEntity target = maid.getBrain()
                .getMemory(MemoryModuleType.ATTACK_TARGET)
                .orElse(null);
        if (target == null || !target.isAlive()) {
            return false;
        }
        if (maid.distanceTo(target) <= MaidBehaviorConfig.SMART_RANGED_SWITCH_RANGE.get()) {
            return false;
        }
        if (MaidBehaviorConfig.SMART_TRIDENT_WATER_ONLY.get() && !target.isInWaterOrBubble()) {
            return false;
        }
        return maid.canSee(target);
    }
}
