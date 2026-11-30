package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;

/**
 * Short-lived "do not re-acquire this target" memory for targets the stale cleaner dropped as
 * unreachable.
 *
 * <p>General Combat does not read this; Smart Combat's "last target" step does. It only prevents the
 * clear -&gt; re-pick -&gt; clear loop for a target that cannot be pathed to. A target that is still
 * attacking the maid can be chosen by the higher-priority steps again.
 */
public final class TargetGiveUpMemory {
    /** How long a dropped target stays blacklisted for the "last target" step. */
    public static final int DEFAULT_TICKS = 200;

    private static final Map<UUID, Map<UUID, Long>> BY_MAID = new ConcurrentHashMap<>();

    private TargetGiveUpMemory() {
    }

    public static void giveUp(EntityMaid maid, LivingEntity target, int ticks) {
        if (maid == null || target == null || maid.level().isClientSide()) {
            return;
        }
        long now = maid.level().getGameTime();
        Map<UUID, Long> targets = BY_MAID.computeIfAbsent(
                maid.getUUID(), ignored -> new ConcurrentHashMap<>());
        // Opportunistic pruning: General Combat also records here but never reads it, so expired
        // entries must not accumulate just because isGivenUp() is only called by Smart Combat.
        targets.entrySet().removeIf(entry -> now >= entry.getValue());
        targets.put(target.getUUID(), now + Math.max(1, ticks));
    }

    public static boolean isGivenUp(EntityMaid maid, LivingEntity target) {
        if (maid == null || target == null || maid.level().isClientSide()) {
            return false;
        }
        Map<UUID, Long> targets = BY_MAID.get(maid.getUUID());
        if (targets == null) {
            return false;
        }
        Long until = targets.get(target.getUUID());
        if (until == null) {
            return false;
        }
        if (maid.level().getGameTime() >= until) {
            targets.remove(target.getUUID(), until);
            if (targets.isEmpty()) {
                BY_MAID.remove(maid.getUUID(), targets);
            }
            return false;
        }
        return true;
    }

    public static void clear(EntityMaid maid) {
        if (maid != null) {
            BY_MAID.remove(maid.getUUID());
        }
    }
}
