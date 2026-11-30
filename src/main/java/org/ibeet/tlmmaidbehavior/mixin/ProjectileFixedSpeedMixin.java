package org.ibeet.tlmmaidbehavior.mixin;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.ibeet.tlmmaidbehavior.general.FixedProjectileSpeed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.3.13: General Combat crossbow only.
 *
 * <p>TLM's own {@code MixinCrossbowItem} spawns the bolt and calls {@code Projectile#shoot} with
 * its distance-scaled speed. We do not copy that code: while {@link FixedProjectileSpeed} has an
 * active maid (set around {@code ShieldAwareCrossbowAttack#crossbowAttack}), rescale the finished
 * delta movement to the fixed speed. Direction / inaccuracy are preserved; fireworks are excluded
 * by the {@code AbstractArrow} check.
 */
@Mixin(Projectile.class)
public abstract class ProjectileFixedSpeedMixin {
    @Inject(
            method = "shoot(DDDFF)V",
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private void tlmMaidBehavior$fixedCrossbowSpeed(double x, double y, double z,
                                                    float velocity, float inaccuracy,
                                                    CallbackInfo ci) {
        Projectile self = (Projectile) (Object) this;
        if (!FixedProjectileSpeed.isCrossbowShot(self)) {
            return;
        }
        double fixed = FixedProjectileSpeed.speed();
        if (fixed <= 0.0) {
            return;
        }
        Vec3 motion = self.getDeltaMovement();
        if (motion.lengthSqr() < 1.0E-7) {
            return;
        }
        double original = motion.length();
        self.setDeltaMovement(motion.normalize().scale(fixed));
        FixedProjectileSpeed.logCrossbow(original, fixed);
    }
}
