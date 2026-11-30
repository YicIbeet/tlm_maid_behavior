package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemHakureiGohei;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * Guard-style friendly-fire gate for the general-combat ranged modes.
 *
 * <p>While the maid is drawing / charging, look down the projectile line; if the owner, another
 * maid, a villager, an iron golem, a team ally or the owner's pet is in the cone, release the item
 * so the shot is not fired. Runs after the attack behaviour so it can cancel the draw started this
 * tick.
 */
public final class MaidFriendlyFireTask extends Behavior<EntityMaid> {
    private int cooldown;

    public MaidFriendlyFireTask() {
        super(Map.of(
                MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED), 1200);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid maid) {
        if (!MaidBehaviorConfig.GENERAL_FRIENDLY_FIRE_CHECK.get()) {
            return false;
        }
        return maid.isUsingItem() && isUsingWeapon(maid);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid maid, long gameTime) {
        return checkExtraStartConditions(level, maid);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        if (--this.cooldown > 0) {
            return;
        }
        this.cooldown = 5;
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (target == null) {
            return;
        }
        Vec3 view = maid.getViewVector(1.0F);
        AABB box = maid.getBoundingBox().expandTowards(view.scale(6.0)).inflate(1.0);
        for (Entity entity : level.getEntities(maid, box)) {
            if (!(entity instanceof LivingEntity living) || living == target || living == maid) {
                continue;
            }
            if (!MaidFriendly.isFriendly(maid, living) || !maid.hasLineOfSight(living)) {
                continue;
            }
            Vec3 to = living.position().subtract(maid.position()).normalize();
            if (view.dot(to) < 0.9) {
                continue;
            }
            maid.stopUsingItem();
            if (MaidBehaviorConfig.DEBUG_TARGET_LOG.get()) {
                MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] friendly fire hold: {} in line",
                        living.getName().getString());
            }
            return;
        }
    }

    private static boolean isUsingWeapon(EntityMaid maid) {
        ItemStack use = maid.getUseItem();
        return use.getItem() instanceof BowItem
                || use.getItem() instanceof CrossbowItem
                || use.getItem() instanceof TridentItem
                || ItemHakureiGohei.isGohei(use);
    }
}
