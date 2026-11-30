package org.ibeet.tlmmaidbehavior.ai;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Remembers "who the player is fighting" for a short while, split by direction since 0.9.1.
 *
 * <p>{@code LivingEntity#getLastHurtMob()} / {@code getLastHurtByMob()} are only fallbacks: they
 * can be null (no melee hit this session), stale (the mob walked away), or missing for damage that
 * did not go through {@code Player#attack}. Recording the damage event gives the maids a reliable,
 * timed assist hint.
 *
 * <p>0.9.1 needs to distinguish "what the owner attacked" from "who attacked the owner" because
 * the general-combat priority ranks them differently.
 */
public final class OwnerAssistTracker {
    /** Ticks an assist hint stays valid. */
    private static final long TTL = 200L;

    private static final Map<UUID, Entry> DEALT = new ConcurrentHashMap<>();
    private static final Map<UUID, Entry> HURT_BY = new ConcurrentHashMap<>();

    private OwnerAssistTracker() {
    }

    /** Owner damaged a mob. @return true when this is a new assist target */
    public static boolean recordDealt(Player owner, LivingEntity target, long gameTime) {
        return record(DEALT, owner, target, gameTime);
    }

    /** A mob damaged the owner. @return true when this is a new assist target */
    public static boolean recordHurtBy(Player owner, LivingEntity target, long gameTime) {
        return record(HURT_BY, owner, target, gameTime);
    }

    public static LivingEntity resolveDealt(Player owner, ServerLevel level) {
        return resolveEntity(fresh(DEALT, owner, level.getGameTime()), level);
    }

    public static LivingEntity resolveHurtBy(Player owner, ServerLevel level) {
        return resolveEntity(fresh(HURT_BY, owner, level.getGameTime()), level);
    }

    private static boolean record(Map<UUID, Entry> map, Player owner, LivingEntity target, long gameTime) {
        Entry previous = map.put(owner.getUUID(), new Entry(target.getUUID(), gameTime));
        return previous == null || !previous.target().equals(target.getUUID());
    }

    private static Entry fresh(Map<UUID, Entry> map, Player owner, long now) {
        Entry entry = map.get(owner.getUUID());
        if (entry == null) {
            return null;
        }
        if (now - entry.gameTime() > TTL) {
            map.remove(owner.getUUID(), entry);
            return null;
        }
        return entry;
    }

    private static LivingEntity resolveEntity(Entry entry, ServerLevel level) {
        if (entry == null) {
            return null;
        }
        Entity entity = level.getEntity(entry.target());
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    private record Entry(UUID target, long gameTime) {
    }
}
