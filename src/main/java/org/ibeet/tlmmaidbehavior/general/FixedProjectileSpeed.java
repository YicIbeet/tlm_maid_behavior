package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * 1.3.13 fixed launch speed for maid projectiles.
 *
 * <p>TLM computes {@code clamp(distance / 10, 1.6, 3.2)} for bows, tridents and (in its own
 * crossbow mixin) crossbow bolts. This helper returns the configured fixed speed instead. The
 * crossbow path only replaces the velocity of the arrow that our General Combat crossbow just
 * spawned, so TLM's own {@code crossbow_attack} task keeps its original distance-scaled speed.
 *
 * <p>0 (or a negative value) disables the override and keeps TLM's formula.
 */
public final class FixedProjectileSpeed {
    /** Only set (and cleared) on the server thread around one General Combat crossbow volley. */
    private static EntityMaid activeCrossbowMaid;

    private FixedProjectileSpeed() {
    }

    /** Bow / trident: replace the first clamp (the launch velocity), keep the inaccuracy clamp. */
    public static float apply(String label, float value, float min, float max) {
        double fixed = MaidBehaviorConfig.FIXED_PROJECTILE_SPEED.get();
        if (fixed <= 0.0) {
            return Mth.clamp(value, min, max);
        }
        float original = Mth.clamp(value, min, max);
        if (MaidBehaviorConfig.FIXED_SPEED_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] fixed-speed {} old={} new={}",
                    label, original, fixed);
        }
        return (float) fixed;
    }

    public static void beginCrossbow(EntityMaid maid) {
        activeCrossbowMaid = maid;
    }

    public static void endCrossbow() {
        activeCrossbowMaid = null;
    }

    /** Only the crossbow bolt of the maid currently being fired by General Combat. */
    public static boolean isCrossbowShot(Projectile projectile) {
        return activeCrossbowMaid != null
                && projectile instanceof AbstractArrow
                && projectile.getOwner() == activeCrossbowMaid;
    }

    public static double speed() {
        return MaidBehaviorConfig.FIXED_PROJECTILE_SPEED.get();
    }

    public static void logCrossbow(double original, double fixed) {
        if (MaidBehaviorConfig.FIXED_SPEED_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] fixed-speed crossbow old={} new={}",
                    original, fixed);
        }
    }
}
