package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.projectile.DanmakuShoot;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskDanmakuAttack;
import org.ibeet.tlmmaidbehavior.general.DanmakuSpeed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 1.3.17: TLM's {@code TaskDanmakuAttack#performRangedAttack} has four {@code setVelocity(speed)}
 * calls (1 / 3 / 8 / 32 bullets). Shift every branch through {@link DanmakuSpeed}; the fairy calls
 * {@code DanmakuShoot} directly and does not go through this class.
 */
@Mixin(TaskDanmakuAttack.class)
public abstract class DanmakuSpeedMixin {
    @Redirect(
            method = "lambda$performRangedAttack$3",
            at = @At(value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/entity/projectile/"
                            + "DanmakuShoot;setVelocity(F)Lcom/github/tartaricacid/touhoulittlemaid/"
                            + "entity/projectile/DanmakuShoot;",
                    ordinal = 0),
            require = 0,
            remap = false
    )
    private DanmakuShoot tlmMaidBehavior$danmakuSpeed0(DanmakuShoot shoot, float speed) {
        return tlmMaidBehavior$danmakuSpeed(shoot, speed);
    }

    @Redirect(
            method = "lambda$performRangedAttack$3",
            at = @At(value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/entity/projectile/"
                            + "DanmakuShoot;setVelocity(F)Lcom/github/tartaricacid/touhoulittlemaid/"
                            + "entity/projectile/DanmakuShoot;",
                    ordinal = 1),
            require = 0,
            remap = false
    )
    private DanmakuShoot tlmMaidBehavior$danmakuSpeed1(DanmakuShoot shoot, float speed) {
        return tlmMaidBehavior$danmakuSpeed(shoot, speed);
    }

    @Redirect(
            method = "lambda$performRangedAttack$3",
            at = @At(value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/entity/projectile/"
                            + "DanmakuShoot;setVelocity(F)Lcom/github/tartaricacid/touhoulittlemaid/"
                            + "entity/projectile/DanmakuShoot;",
                    ordinal = 2),
            require = 0,
            remap = false
    )
    private DanmakuShoot tlmMaidBehavior$danmakuSpeed2(DanmakuShoot shoot, float speed) {
        return tlmMaidBehavior$danmakuSpeed(shoot, speed);
    }

    @Redirect(
            method = "lambda$performRangedAttack$3",
            at = @At(value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/entity/projectile/"
                            + "DanmakuShoot;setVelocity(F)Lcom/github/tartaricacid/touhoulittlemaid/"
                            + "entity/projectile/DanmakuShoot;",
                    ordinal = 3),
            require = 0,
            remap = false
    )
    private DanmakuShoot tlmMaidBehavior$danmakuSpeed3(DanmakuShoot shoot, float speed) {
        return tlmMaidBehavior$danmakuSpeed(shoot, speed);
    }

    private static DanmakuShoot tlmMaidBehavior$danmakuSpeed(DanmakuShoot shoot, float speed) {
        return shoot.setVelocity(DanmakuSpeed.apply(speed));
    }
}
