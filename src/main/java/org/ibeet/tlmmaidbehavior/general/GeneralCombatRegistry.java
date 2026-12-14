package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;

/**
 * Reuses the General Combat dispatcher across brain rebuilds.
 *
 * <p>Thin typed facade over {@link CombatDispatchRegistry}; the shared mechanics (WeakReference
 * cache, ride check, event forwards) live there since 1.10.1.
 */
public final class GeneralCombatRegistry {
    private static final CombatDispatchRegistry<GeneralCombatDispatch> REGISTRY =
            new CombatDispatchRegistry<>(GeneralCombatDispatch::new);

    private GeneralCombatRegistry() {
    }

    public static GeneralCombatDispatch getOrCreate(EntityMaid maid, boolean ride) {
        return REGISTRY.getOrCreate(maid, ride);
    }

    /** Called by {@code TaskGeneralCombat#performRangedAttack}; closes the weapon window. */
    public static void onRangedAttack(EntityMaid maid) {
        REGISTRY.onRangedAttack(maid);
    }

    /** A hostile hit reached the maid (including a hit fully blocked by the shield). */
    public static void onMaidHurt(EntityMaid maid) {
        REGISTRY.onMaidHurt(maid);
    }

    /** 1.10.9: drop the cached dispatcher when the server stops. */
    public static int clearAll() {
        return REGISTRY.clearAll();
    }
}
