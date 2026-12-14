package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 1.3.13: marks the TLM heal meal (`MaidHealSelfTask` / {@code HEAL_MEAL}) while its eating
 * animation is running.
 *
 * <p>TLM's heal task is a one-shot check-rate behaviour: {@code start} calls
 * {@code IMaidMeal#onMaidEat} which starts the use item, and the task itself has no tick while the
 * maid eats. The state is therefore captured at {@code start} RETURN and validated against the
 * current use item on every query; work / home meals are not marked.
 */
public final class HealMealState {
    private static final Map<UUID, Boolean> ACTIVE = new ConcurrentHashMap<>();

    private HealMealState() {
    }

    /** Called from {@code MaidHealSelfTaskMixin} at every start RETURN. */
    public static void begin(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide()) {
            return;
        }
        if (!maid.isUsingItem() || !MaidFood.isFood(maid, maid.getUseItem())) {
            return;
        }
        ACTIVE.put(maid.getUUID(), Boolean.TRUE);
        // Avoid a one-tick window where the follow task still sees "no danger".
        HealMealKiteState.refreshNow(maid);
    }

    public static boolean isActive(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide()) {
            return false;
        }
        if (!ACTIVE.containsKey(maid.getUUID())) {
            return false;
        }
        if (maid.isRemoved()
                || !maid.isUsingItem()
                || !MaidFood.isFood(maid, maid.getUseItem())) {
            ACTIVE.remove(maid.getUUID());
            return false;
        }
        return true;
    }

    /** Cheap per-tick cleanup; the real checks happen in {@link #isActive}. */
    public static void tick(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide()) {
            return;
        }
        if (!isActive(maid)) {
            ACTIVE.remove(maid.getUUID());
        }
    }

    public static void clear(EntityMaid maid) {
        if (maid == null) {
            return;
        }
        ACTIVE.remove(maid.getUUID());
    }

    /** 1.10.9: server stopped, so no record may leak into the next world. */
    public static int clearAll() {
        int cleared = ACTIVE.size();
        ACTIVE.clear();
        return cleared;
    }
}
