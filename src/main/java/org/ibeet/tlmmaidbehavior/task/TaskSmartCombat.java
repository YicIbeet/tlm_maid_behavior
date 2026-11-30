package org.ibeet.tlmmaidbehavior.task;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.registry.ModItems;
import org.ibeet.tlmmaidbehavior.smart.SmartCombatDispatch;
import org.ibeet.tlmmaidbehavior.smart.SmartCombatRegistry;

/**
 * {@code tlm_maid_behavior:smart_combat} -- Smart Combat.
 *
 * <p>Six-level target priority plus deliberate weapon switching: melee at 4 blocks or closer,
 * bow / crossbow beyond 8 blocks, and 4~8 blocks keeps the current category; trident only when the
 * target is beyond 8 blocks and in water. It reuses
 * General Combat's shield, retreat, potion, meal and follow / pickup gates through
 * {@link ICombatTask}.
 *
 * <p>1.8.2 and earlier left this task empty. Old worlds that selected it will start fighting after
 * this upgrade; the UID is unchanged.
 */
public class TaskSmartCombat extends AbstractCombatTask {
    public static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "smart_combat");

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public ItemStack getIcon() {
        return new ItemStack(ModItems.SMART_COMBAT_ICON.get());
    }

    @Override
    public void performRangedAttack(EntityMaid shooter, LivingEntity target, float distanceFactor) {
        RangedDispatcher.performRangedAttack(shooter, target, distanceFactor);
        SmartCombatRegistry.onRangedAttack(shooter);
    }

    @Override
    protected BehaviorControl<? super EntityMaid> dispatch(EntityMaid maid, boolean ride) {
        return SmartCombatRegistry.getOrCreate(maid, ride);
    }

    @Override
    protected boolean allowEating() {
        return MaidBehaviorConfig.SMART_ALLOW_EATING.get();
    }

    @Override
    protected boolean allowPanic() {
        return MaidBehaviorConfig.SMART_ALLOW_PANIC.get();
    }

    @Override
    public String getMaidActionSummary() {
        return "Smart combat: six-level targeting + distance/water weapon switching";
    }
}
