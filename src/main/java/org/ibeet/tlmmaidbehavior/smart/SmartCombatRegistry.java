package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import org.ibeet.tlmmaidbehavior.general.CombatDispatchRegistry;
import org.ibeet.tlmmaidbehavior.task.TaskSmartCombat;

/**
 * Reuses the Smart Combat dispatcher across brain rebuilds.
 *
 * <p>Same contract as {@code GeneralCombatRegistry}: a TLM brain rebuild must be a suspend + resume,
 * not a new combat. The shared cache lives in {@link CombatDispatchRegistry}; this is the typed
 * facade.
 */
public final class SmartCombatRegistry {
    private static final CombatDispatchRegistry<SmartCombatDispatch> REGISTRY =
            new CombatDispatchRegistry<>(SmartCombatDispatch::new);

    private SmartCombatRegistry() {
    }

    public static SmartCombatDispatch getOrCreate(EntityMaid maid, boolean ride) {
        return REGISTRY.getOrCreate(maid, ride);
    }

    public static void onRangedAttack(EntityMaid maid) {
        REGISTRY.onRangedAttack(maid);
    }

    public static void onMaidHurt(EntityMaid maid) {
        REGISTRY.onMaidHurt(maid);
    }

    /**
     * 1.10.11: TLM's follow teleport ({@code EntityMaid#teleportToOwner}) succeeded. Only Smart
     * Combat re-selects a weapon by distance; General Combat ignores this.
     */
    public static void onMaidTeleport(EntityMaid maid) {
        if (maid == null || maid.level().isClientSide()) {
            return;
        }
        if (!(maid.getTask() instanceof TaskSmartCombat)) {
            return;
        }
        SmartCombatDispatch dispatch = REGISTRY.find(maid);
        if (dispatch != null) {
            dispatch.requestTeleportReplan();
        }
    }

    /** 1.10.9: drop the cached dispatcher when the server stops. */
    public static int clearAll() {
        return REGISTRY.clearAll();
    }
}
