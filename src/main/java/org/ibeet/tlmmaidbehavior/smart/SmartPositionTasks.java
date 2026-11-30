package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.MaidModePositionTask;
import org.ibeet.tlmmaidbehavior.general.WeaponMode;
import org.ibeet.tlmmaidbehavior.general.WeaponModes;
import org.ibeet.tlmmaidbehavior.general.mode.BowMode;
import org.ibeet.tlmmaidbehavior.general.mode.CrossbowMode;
import org.ibeet.tlmmaidbehavior.general.mode.DanmakuMode;

/**
 * Smart Combat position tasks.
 *
 * <p>Melee uses General Combat's melee position task unchanged. Ranged modes use the
 * {@code rangedNoSight} variant: while the target is not visible they walk toward it instead of
 * stopping in the standoff band, and they do <b>not</b> change the weapon. That is what prevents the
 * 1.9.1 "11.79 crossbow -> sword -> crossbow" flicker.
 */
public final class SmartPositionTasks {
    private SmartPositionTasks() {
    }

    public static BehaviorControl<? super EntityMaid> forMode(WeaponMode mode, EntityMaid maid) {
        if (mode == null || mode == WeaponModes.MELEE) {
            return WeaponModes.MELEE.positionTask(maid);
        }
        // 1.10.2: every ranged mode shares one standoff band, so this is a single branch now.
        if (mode instanceof BowMode || mode instanceof CrossbowMode
                || mode instanceof DanmakuMode || mode instanceof SmartTridentMode) {
            return MaidModePositionTask.rangedNoSight(
                    (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MIN_RANGE.get(),
                    (float) (double) MaidBehaviorConfig.GENERAL_RANGED_MAX_RANGE.get());
        }
        return mode.positionTask(maid);
    }
}
