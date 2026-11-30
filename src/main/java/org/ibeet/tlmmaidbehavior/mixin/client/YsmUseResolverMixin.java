package org.ibeet.tlmmaidbehavior.mixin.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.client.ExtraHandRender;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.4.6: let YSM's use-animation resolver see the hidden extra hand.
 *
 * <p>With the YSM mod installed TLM delegates maid rendering and animation to YSM's renderer
 * ({@code YSM_ENTITY_MAID_RENDERER}), so the geckolib animation hooks from 1.4.4 never run for
 * those maids. YSM picks {@code use_<hand>:<anim>} from the real hand stack: its resolver reads
 * {@code LivingEntity#getItemInHand(hand)} and maps the item id / tags / {@link UseAnim} name to a
 * suffix. The extra hand is virtual, so the real off-hand (shield / weapon) wins and {@code eat}
 * is never selected.
 *
 * <p>While the virtual use is active this injects at the resolver entry and returns the suffix
 * computed from the synced extra-hand stack ({@code use_offhand:eat}). Purely client-side, and the
 * resolver is only consulted for rendering / animation: the stack, {@code getOffhandItem()},
 * blocking, pickup and the GUI are untouched.
 *
 * <p>{@code @Mixin(targets = ...)} because YSM 2.6.5 ships obfuscated class names. {@code require =
 * 0}: another YSM build (or YSM absent) simply leaves the resolver untouched and the maid keeps
 * YSM's original animation.
 */
@Mixin(targets = "com.elfmcys.yesstevemodel.OO0OOOooOOO0oO00o0O0O0oo")
public abstract class YsmUseResolverMixin {
    /** One diagnostic line per maid per extra-hand use, only with {@code extra_hand_log}. */
    private static final Set<UUID> tlmMaidBehavior$logged = ConcurrentHashMap.newKeySet();

    @Inject(
            method = "oOo0OO0O0o000OO0O000oo0o(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lnet/minecraft/world/InteractionHand;)Ljava/lang/String;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void tlmMaidBehavior$virtualOffhandUseName(LivingEntity entity, InteractionHand hand,
                                                      CallbackInfoReturnable<String> cir) {
        if (hand != InteractionHand.OFF_HAND || !(entity instanceof EntityMaid maid)) {
            return;
        }
        ItemStack extra = ExtraHandRender.virtualUseStack(maid);
        if (extra.isEmpty()) {
            tlmMaidBehavior$logged.remove(maid.getUUID());
            return;
        }
        UseAnim anim = extra.getUseAnimation();
        if (anim == UseAnim.NONE) {
            return;
        }
        if (MaidBehaviorConfig.MEAL_EXTRA_HAND_LOG.get() && tlmMaidBehavior$logged.add(maid.getUUID())) {
            MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] ysm-use-name offhand=use_offhand:{}",
                    anim.name().toLowerCase(Locale.US));
        }
        cir.setReturnValue("use_offhand:" + anim.name().toLowerCase(Locale.US));
    }
}
