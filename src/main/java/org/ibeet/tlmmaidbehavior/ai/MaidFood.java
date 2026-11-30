package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.item.ItemStack;

/** Food check shared by meal lock / heal state / combat retreat. */
public final class MaidFood {
    private MaidFood() {
    }

    /** TLM 1.5.3's EntityMaid#isFood is a stub; use the food component directly. */
    public static boolean isFood(EntityMaid maid, ItemStack stack) {
        return !stack.isEmpty() && stack.getFoodProperties(maid) != null;
    }
}
