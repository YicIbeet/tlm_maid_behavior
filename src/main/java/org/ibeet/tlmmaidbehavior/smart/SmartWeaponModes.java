package org.ibeet.tlmmaidbehavior.smart;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import org.ibeet.tlmmaidbehavior.general.GeneralAutoEquip;
import org.ibeet.tlmmaidbehavior.general.WeaponMode;
import org.ibeet.tlmmaidbehavior.general.WeaponModes;
import org.ibeet.tlmmaidbehavior.general.mode.BowMode;
import org.ibeet.tlmmaidbehavior.general.mode.CrossbowMode;
import org.ibeet.tlmmaidbehavior.general.mode.DanmakuMode;

/**
 * Category -&gt; {@link WeaponMode} mapping for Smart Combat.
 *
 * <p>Smart Combat never uses General Combat's hybrid {@code TridentMode} directly: a trident at
 * melee range is handled by {@code MeleeMode}, and a trident beyond melee range in water gets
 * {@link SmartTridentMode} (ranged standoff, water-gated throw).
 *
 * <p>The instances are static and stateless, so an unchanged mode keeps the same identity and the
 * dispatch does not rebuild its sub-brain every plan tick.
 */
public final class SmartWeaponModes {
    private static final BowMode BOW = new BowMode();
    private static final CrossbowMode CROSSBOW = new CrossbowMode();
    private static final SmartTridentMode TRIDENT = new SmartTridentMode();
    private static final DanmakuMode DANMAKU = new DanmakuMode();

    private SmartWeaponModes() {
    }

    /** Initial mode for an enter / when no plan exists; based on the current main hand. */
    public static WeaponMode initial(EntityMaid maid) {
        ItemStack main = maid.getMainHandItem();
        if (main.getItem() instanceof TridentItem) {
            return TRIDENT;
        }
        if (main.getItem() instanceof BowItem) {
            return BOW;
        }
        if (main.getItem() instanceof CrossbowItem) {
            return CROSSBOW;
        }
        if (GeneralAutoEquip.isGohei(main)) {
            return DANMAKU;
        }
        return WeaponModes.MELEE;
    }

    public static WeaponMode forCategory(WeaponCategory category, EntityMaid maid) {
        return switch (category) {
            case MELEE -> WeaponModes.MELEE;
            case RANGED -> {
                ItemStack main = maid.getMainHandItem();
                if (main.getItem() instanceof BowItem) {
                    yield BOW;
                }
                if (main.getItem() instanceof CrossbowItem) {
                    yield CROSSBOW;
                }
                yield null;
            }
            case TRIDENT -> TRIDENT;
            case DANMAKU -> DANMAKU;
            case NONE -> null;
        };
    }

    /** True when the mode is still compatible with the current main hand. */
    public static boolean isValid(WeaponMode mode, ItemStack main) {
        if (mode == null) {
            return false;
        }
        if (mode == WeaponModes.MELEE) {
            return !(main.getItem() instanceof BowItem)
                    && !(main.getItem() instanceof CrossbowItem)
                    && !GeneralAutoEquip.isGohei(main);
        }
        if (mode instanceof BowMode) {
            return main.getItem() instanceof BowItem;
        }
        if (mode instanceof CrossbowMode) {
            return main.getItem() instanceof CrossbowItem;
        }
        if (mode instanceof SmartTridentMode) {
            return main.getItem() instanceof TridentItem;
        }
        if (mode instanceof DanmakuMode) {
            return GeneralAutoEquip.isGohei(main);
        }
        // A leftover General Combat TridentMode (only possible through an old brain) still needs a
        // trident; the next plan immediately replaces it with SmartTridentMode / MeleeMode.
        return main.getItem() instanceof TridentItem;
    }

    public static WeaponCategory categoryOf(WeaponMode mode) {
        if (mode == null) {
            return WeaponCategory.NONE;
        }
        if (mode == WeaponModes.MELEE) {
            return WeaponCategory.MELEE;
        }
        if (mode instanceof BowMode || mode instanceof CrossbowMode) {
            return WeaponCategory.RANGED;
        }
        if (mode instanceof SmartTridentMode) {
            return WeaponCategory.TRIDENT;
        }
        if (mode instanceof DanmakuMode) {
            return WeaponCategory.DANMAKU;
        }
        return WeaponCategory.TRIDENT;
    }

    public static boolean isMelee(WeaponMode mode) {
        return mode == WeaponModes.MELEE;
    }
}
