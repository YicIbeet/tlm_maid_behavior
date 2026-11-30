package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.List;
import org.ibeet.tlmmaidbehavior.general.mode.BowMode;
import org.ibeet.tlmmaidbehavior.general.mode.CrossbowMode;
import org.ibeet.tlmmaidbehavior.general.mode.DanmakuMode;
import org.ibeet.tlmmaidbehavior.general.mode.MeleeMode;
import org.ibeet.tlmmaidbehavior.general.mode.TridentMode;

/** Ordered weapon-mode registry for General Combat. */
public final class WeaponModes {
    public static final WeaponMode MELEE = new MeleeMode();
    public static final List<WeaponMode> ALL = List.of(
            new TridentMode(),
            new CrossbowMode(),
            new BowMode(),
            new DanmakuMode(),
            MELEE);

    private WeaponModes() {
    }

    public static WeaponMode select(EntityMaid maid) {
        for (WeaponMode mode : ALL) {
            if (mode.matches(maid)) {
                return mode;
            }
        }
        return MELEE;
    }
}
