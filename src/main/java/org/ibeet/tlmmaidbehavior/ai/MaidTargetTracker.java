package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Remembers the last living target a maid actually damaged (0.9.1 priority step 4).
 *
 * <p>{@code LivingEntity#getLastHurtMob()} is only set by melee {@code doHurtTarget}; arrows and
 * other projectile damage do not update it. Recording the damage event makes "the maid's last
 * target" work for bow / crossbow / trident / danmaku too.
 */
public final class MaidTargetTracker {
    private static final long TTL = 200L;
    private static final Map<UUID, Entry> BY_MAID = new ConcurrentHashMap<>();

    private MaidTargetTracker() {
    }

    public static void record(EntityMaid maid, LivingEntity target, long gameTime) {
        BY_MAID.put(maid.getUUID(), new Entry(target.getUUID(), gameTime));
    }

    public static LivingEntity resolve(EntityMaid maid, ServerLevel level) {
        Entry entry = BY_MAID.get(maid.getUUID());
        if (entry == null) {
            return null;
        }
        if (level.getGameTime() - entry.gameTime() > TTL) {
            BY_MAID.remove(maid.getUUID(), entry);
            return null;
        }
        Entity entity = level.getEntity(entry.target());
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    private record Entry(UUID target, long gameTime) {
    }
}
