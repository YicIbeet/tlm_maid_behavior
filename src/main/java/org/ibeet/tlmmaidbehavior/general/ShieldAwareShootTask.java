package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidShootTargetTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ProjectileWeaponItem;

/**
 * {@link MaidShootTargetTask} with a use-item guard: when the maid is blocking with the off-hand
 * shield (or eating), the task pauses instead of mistaking the shield / food for a bow draw.
 *
 * <p>TLM's task only checks {@code isUsingItem()}, so a raised shield would otherwise be read as a
 * fully drawn bow and fire after ~20 ticks. This subclass is the equivalent of the guard's
 * {@code GuardBowAttack.canUse -> !isBlocking()} check.
 */
public final class ShieldAwareShootTask extends MaidShootTargetTask {
    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
        if (maid.isBlocking()) {
            return; // do not put the bow-raise pose on top of a raised shield
        }
        super.start(level, maid, gameTime);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        if (maid.isUsingItem()
                && !(maid.getUseItem().getItem() instanceof ProjectileWeaponItem)) {
            if (maid.isSwingingArms()) {
                maid.setSwingingArms(false);
            }
            return; // shield / food / potion: pause the bow
        }
        if (!maid.isUsingItem() && !maid.isSwingingArms()) {
            maid.setSwingingArms(true);
        }
        super.tick(level, maid, gameTime);
    }
}
