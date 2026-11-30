package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;

/**
 * 1.5.0: the friendly predicate shared by the friendly-fire gate and the potion assist.
 *
 * <p>Extracted verbatim from {@code MaidFriendlyFireTask#isFriendly} so the potion scan uses the
 * same set: owner, any maid, villager, iron golem, same-team ally, and a pet owned by the same
 * player. It is a static relationship check; it does not look at the current hostility.
 */
public final class MaidFriendly {
    private MaidFriendly() {
    }

    public static boolean isFriendly(EntityMaid maid, LivingEntity entity) {
        if (entity == maid.getOwner() || entity instanceof EntityMaid) {
            return true;
        }
        if (entity instanceof Villager || entity instanceof IronGolem) {
            return true;
        }
        if (maid.getTeam() != null && entity.getTeam() != null
                && maid.getTeam().isAlliedTo(entity.getTeam())) {
            return true;
        }
        return entity instanceof TamableAnimal tame && tame.getOwner() != null
                && maid.getOwner() != null
                && maid.getOwner().getUUID().equals(tame.getOwner().getUUID());
    }
}
