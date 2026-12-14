package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * 1.5.0: the friendly potion assist state.
 *
 * <p>When a friendly target below half health is found outside the 4-block use range, the maid
 * enters this state; {@code PotionAssistBehavior} (CORE priority 97) owns the final
 * {@code WALK_TARGET} write every tick, walking her to the target. {@link PotionUse} ends the state
 * when the target is in range / dead / healed, on timeout, or when the maid starts a retreat.
 */
public final class PotionAssistState {
    private static final Map<UUID, Assist> ACTIVE = new ConcurrentHashMap<>();

    private PotionAssistState() {
    }

    public static void start(EntityMaid maid, LivingEntity target) {
        if (maid.level().isClientSide()) {
            return;
        }
        ACTIVE.put(maid.getUUID(), new Assist(target.getUUID(), maid.level().getGameTime()));
    }

    public static boolean isActive(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide()) {
            return false;
        }
        Assist assist = ACTIVE.get(maid.getUUID());
        if (assist == null) {
            return false;
        }
        if (maid.isRemoved() || target(maid) == null) {
            ACTIVE.remove(maid.getUUID());
            return false;
        }
        return true;
    }

    public static LivingEntity target(EntityMaid maid) {
        Assist assist = ACTIVE.get(maid.getUUID());
        if (assist == null || !(maid.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return null;
        }
        Entity entity = level.getEntity(assist.target());
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    public static long startTick(EntityMaid maid) {
        Assist assist = ACTIVE.get(maid.getUUID());
        return assist == null ? 0L : assist.startTick();
    }

    public static void stop(EntityMaid maid) {
        if (maid != null) {
            ACTIVE.remove(maid.getUUID());
        }
    }

    public static void clear(EntityMaid maid) {
        stop(maid);
    }

    /** 1.10.9: server stopped, so every record belongs to an unloaded level. */
    public static int clearAll() {
        int cleared = ACTIVE.size();
        ACTIVE.clear();
        return cleared;
    }

    private record Assist(UUID target, long startTick) {
    }
}
