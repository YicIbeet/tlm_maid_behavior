package org.ibeet.tlmmaidbehavior.task;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskBowAttack;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskCrossBowAttack;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskDanmakuAttack;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskTridentAttack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;

/**
 * Ranged-attack delegation for General Combat.
 *
 * <p>{@code EntityMaid#performRangedAttack} only forwards to the current task when it implements
 * {@code IRangedAttackTask}; without this the bow / crossbow / trident behaviours would silently do
 * nothing. 1.3.0 sends bows through TLM's {@link TaskBowAttack} (the same path as the vanilla
 * ranged_attack task), so the hidden-slot / infinite-arrow rules are shared; the other weapons
 * reuse TLM's own implementations.
 */
public final class RangedDispatcher {
    private static final TaskBowAttack BOW = new TaskBowAttack();
    private static final TaskCrossBowAttack CROSSBOW = new TaskCrossBowAttack();
    private static final TaskTridentAttack TRIDENT = new TaskTridentAttack();
    private static final TaskDanmakuAttack DANMAKU = new TaskDanmakuAttack();

    private RangedDispatcher() {
    }

    public static void performRangedAttack(EntityMaid maid, LivingEntity target, float distanceFactor) {
        ItemStack mainHand = maid.getMainHandItem();
        if (mainHand.getItem() instanceof BowItem) {
            BOW.performRangedAttack(maid, target, distanceFactor);
            return;
        }
        if (mainHand.getItem() instanceof CrossbowItem) {
            CROSSBOW.performRangedAttack(maid, target, distanceFactor);
            return;
        }
        if (mainHand.getItem() instanceof TridentItem) {
            TRIDENT.performRangedAttack(maid, target, distanceFactor);
            return;
        }
        DANMAKU.performRangedAttack(maid, target, distanceFactor);
    }
}
