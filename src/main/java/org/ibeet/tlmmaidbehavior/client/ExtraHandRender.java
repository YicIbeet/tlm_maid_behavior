package org.ibeet.tlmmaidbehavior.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.ai.ExtraHandState;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * 1.4.3: client-only rendering of the hidden extra-hand item.
 *
 * <p>The extra hand is a hidden slot; the item is never in the main / off-hand stack and
 * {@code getOffhandItem()} is not changed. While the virtual off-hand use is active the item is
 * drawn a second time at the same hand locator as the real off-hand item, scaled down and slightly
 * offset. The pose is built by the caller (the two renderer mixins); this class only decides
 * whether there is something to draw and applies the visual offset / scale.
 *
 * <p>{@link ExtraHandState#ACTIVE} and {@link ExtraHandState#ITEM} are already synced to the
 * client by 1.4.0, so this class adds no network traffic.
 */
public final class ExtraHandRender {
    /** Shrink the item so it reads as an extra item, not a replacement of the off-hand item. */
    private static final float SCALE = 0.65F;
    /** Offset in the hand locator's local space (blocks); tune on the real model. */
    private static final double OFFSET_X = 0.06D;
    private static final double OFFSET_Y = -0.03D;
    private static final double OFFSET_Z = 0.02D;

    private ExtraHandRender() {
    }

    /**
     * @return the stack used by the virtual off-hand use, or {@link ItemStack#EMPTY} when the use
     *     is not active. Independent of {@code [meal] extra_hand_render}: animation conditions must
     *     keep working when the item is not drawn.
     */
    public static ItemStack virtualUseStack(EntityMaid maid) {
        if (!maid.level().isClientSide()) {
            return ItemStack.EMPTY;
        }
        if (!maid.getEntityData().get(ExtraHandState.ACTIVE)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = maid.getEntityData().get(ExtraHandState.ITEM);
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    /** 1.5.1: true during the short throw-animation window. */
    public static boolean isThrowing(EntityMaid maid) {
        return maid.level().isClientSide() && maid.getEntityData().get(ExtraHandState.THROWING);
    }

    /** 1.5.1: the potion exposed to the animation condition during the throw window. */
    public static ItemStack throwStack(EntityMaid maid) {
        if (!isThrowing(maid)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = maid.getEntityData().get(ExtraHandState.ITEM);
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    /**
     * @return the stack to draw, or {@link ItemStack#EMPTY} when the extra hand is off, the render
     *     config switch is off, the use is not active, or the item is empty.
     */
    public static ItemStack stack(EntityMaid maid) {
        if (!MaidBehaviorConfig.MEAL_EXTRA_HAND_RENDER.get()) {
            return ItemStack.EMPTY;
        }
        return virtualUseStack(maid);
    }

    /**
     * 1.4.5: true when the real off-hand item must not be drawn because the extra item is drawn in
     * its place. Requires both {@code extra_hand_render} (via {@link #stack}) and
     * {@code extra_hand_hide_offhand}; turning the render switch off keeps the real item visible.
     */
    public static boolean hideRealOffhand(EntityMaid maid) {
        return MaidBehaviorConfig.MEAL_EXTRA_HAND_HIDE_OFFHAND.get() && !stack(maid).isEmpty();
    }

    /**
     * Offset first, then shrink around the offset origin. The reverse order would scale the
     * offset as well and pull the item back towards the hand.
     */
    public static void applyTransform(PoseStack pose) {
        pose.translate(OFFSET_X, OFFSET_Y, OFFSET_Z);
        pose.scale(SCALE, SCALE, SCALE);
    }
}
