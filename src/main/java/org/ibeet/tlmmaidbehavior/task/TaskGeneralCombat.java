package org.ibeet.tlmmaidbehavior.task;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.GeneralCombatDispatch;
import org.ibeet.tlmmaidbehavior.general.GeneralCombatRegistry;
import org.ibeet.tlmmaidbehavior.registry.ModItems;

/**
 * {@code tlm_maid_behavior:general_combat} -- 通用战斗.
 *
 * <p>0.8.0 guard-style redesign: a periodic target manager (self-defence / owner assist / current /
 * nearest), per-weapon standoff positioning, friendly-fire hold, a shield gate, and fill-only
 * auto-equip. It never swaps a real weapon in the main hand, never upgrades and never switches by
 * distance; those are Smart Combat's job (implemented in 1.9.0).
 *
 * <p>Automatic work/heal eating is enabled by config ({@code allow_eating}, default true);
 * panic stays off by default.
 */
public class TaskGeneralCombat extends AbstractCombatTask {
    public static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "general_combat");

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public ItemStack getIcon() {
        return new ItemStack(ModItems.GENERAL_COMBAT_ICON.get());
    }

    @Override
    public void performRangedAttack(EntityMaid shooter, LivingEntity target, float distanceFactor) {
        RangedDispatcher.performRangedAttack(shooter, target, distanceFactor);
        GeneralCombatRegistry.onRangedAttack(shooter);
    }

    @Override
    protected BehaviorControl<? super EntityMaid> dispatch(EntityMaid maid, boolean ride) {
        return GeneralCombatRegistry.getOrCreate(maid, ride);
    }

    @Override
    protected boolean allowEating() {
        return MaidBehaviorConfig.GENERAL_ALLOW_EATING.get();
    }

    @Override
    protected boolean allowPanic() {
        return MaidBehaviorConfig.GENERAL_ALLOW_PANIC.get();
    }

    @Override
    public String getMaidActionSummary() {
        return "Guard-style combat with fill-only auto-equip";
    }
}
