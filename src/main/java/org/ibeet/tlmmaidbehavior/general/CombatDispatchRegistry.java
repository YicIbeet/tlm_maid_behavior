package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * One WeakReference-backed dispatcher cache per combat type (1.10.1).
 *
 * <p>TLM rebuilds a maid's brain on task / schedule changes and some addons do it periodically.
 * A fresh dispatcher would recreate the sub-behaviours and cancel a draw in progress; keeping the
 * same instance preserves the lifecycle, target, shield ownership / cooldown and the running
 * behaviours.
 *
 * <p>General Combat and Smart Combat each own an instance of this class. The maps stay separate on
 * purpose: a maid that somehow runs both tasks never shares a dispatcher.
 */
public final class CombatDispatchRegistry<T extends CombatDispatch> {
    private final Function<Boolean, T> factory;
    private final Map<UUID, WeakReference<T>> dispatches = new ConcurrentHashMap<>();

    public CombatDispatchRegistry(Function<Boolean, T> factory) {
        this.factory = factory;
    }

    public T getOrCreate(EntityMaid maid, boolean ride) {
        WeakReference<T> ref = this.dispatches.get(maid.getUUID());
        if (ref != null) {
            T existing = ref.get();
            if (existing != null && existing.isRide() == ride) {
                return existing;
            }
            if (existing == null) {
                this.dispatches.remove(maid.getUUID(), ref);
            }
        }
        T created = this.factory.apply(ride);
        this.dispatches.put(maid.getUUID(), new WeakReference<>(created));
        return created;
    }

    /** A hostile hit reached the maid (including a hit fully blocked by the shield). */
    public void onMaidHurt(EntityMaid maid) {
        T dispatch = find(maid);
        if (dispatch != null) {
            dispatch.onMaidHurt(maid.tickCount);
        }
    }

    /** The ranged weapon fired: close the shield's weapon window. */
    public void onRangedAttack(EntityMaid maid) {
        T dispatch = find(maid);
        if (dispatch != null) {
            dispatch.onRangedAttack(maid);
        }
    }

    public T find(EntityMaid maid) {
        WeakReference<T> ref = this.dispatches.get(maid.getUUID());
        if (ref == null) {
            return null;
        }
        T dispatch = ref.get();
        if (dispatch == null) {
            this.dispatches.remove(maid.getUUID(), ref);
        }
        return dispatch;
    }

    /**
     * 1.10.9: the cache is static, so a dispatcher from the old world may still be weakly
     * reachable when the same maid UUID loads into the next world. Drop the cache instead of
     * reusing stale target / shield / mode state.
     */
    public int clearAll() {
        int cleared = this.dispatches.size();
        this.dispatches.clear();
        return cleared;
    }
}
