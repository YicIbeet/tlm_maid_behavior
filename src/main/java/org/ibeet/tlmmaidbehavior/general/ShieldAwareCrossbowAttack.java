package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidCrossbowAttack;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;

/**
 * {@link MaidCrossbowAttack} with the same shield guard as {@link ShieldAwareShootTask}: while the
 * off-hand shield is in use, the crossbow state machine is paused instead of treating the shield as
 * a charging crossbow.
 *
 * <p>1.3.13: the General Combat crossbow uses the fixed launch speed (3.5) while TLM's own
 * {@code crossbow_attack} task keeps its distance-scaled speed. The flag is only set around this
 * behaviour's shot, so it cannot affect the vanilla task.
 */
public final class ShieldAwareCrossbowAttack extends MaidCrossbowAttack {
    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        if (maid.isUsingItem()
                && !(maid.getUseItem().getItem() instanceof CrossbowItem)) {
            return; // shield / food: do not advance the crossbow state machine
        }
        super.tick(level, maid, gameTime);
    }

    @Override
    public void crossbowAttack(EntityMaid maid, LivingEntity target) {
        FixedProjectileSpeed.beginCrossbow(maid);
        try {
            super.crossbowAttack(maid, target);
        } finally {
            FixedProjectileSpeed.endCrossbow();
        }
    }
}
