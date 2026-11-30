package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskBowAttack;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskTridentAttack;
import net.minecraft.util.Mth;
import org.ibeet.tlmmaidbehavior.general.FixedProjectileSpeed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 1.3.13: TLM computes the bow / trident launch speed in {@code performRangedAttack} as
 * {@code Mth.clamp(distance / 10, 1.6, 3.2)}. Redirect the first float clamp (the velocity) to the
 * configured fixed speed; the second clamp is the inaccuracy and must stay untouched.
 */
@Mixin({TaskBowAttack.class, TaskTridentAttack.class})
public abstract class FixedProjectileSpeedMixin {
    @Redirect(
            method = "performRangedAttack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/Mth;clamp(FFF)F",
                    ordinal = 0),
            require = 0,
            remap = false
    )
    private static float tlmMaidBehavior$fixedSpeed(float value, float min, float max) {
        return FixedProjectileSpeed.apply("bow/trident", value, min, max);
    }
}
