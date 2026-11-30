package org.ibeet.tlmmaidbehavior;

import com.github.tartaricacid.touhoulittlemaid.api.ILittleMaid;
import com.github.tartaricacid.touhoulittlemaid.api.LittleMaidExtension;
import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.ExtraMaidBrainManager;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager;
import org.ibeet.tlmmaidbehavior.ai.HealMealBrain;
import org.ibeet.tlmmaidbehavior.ai.PickupChainBrain;
import org.ibeet.tlmmaidbehavior.ai.PotionAssistBrain;
import org.ibeet.tlmmaidbehavior.task.TaskGeneralCombat;
import org.ibeet.tlmmaidbehavior.task.TaskSmartCombat;

/**
 * TLM extension entry point. Discovered by TLM's {@code AnnotatedInstanceUtil}
 * (it scans every mod's class files for {@code @LittleMaidExtension}).
 *
 * <p>1.0.0 removes the five same-uid task overrides. The extension now only adds our
 * two own task UIDs: General Combat and Smart Combat (implemented since 1.9.0).
 * The "override layer" is reserved for non-work / global behaviours, not for replacing
 * TLM's combat tasks.
 *
 * <p>1.2.2 registers the chain pickup behaviour (CORE priority 1) as an extra maid brain.
 */
@LittleMaidExtension
public final class MaidBehaviorExtension implements ILittleMaid {
    @Override
    public void addMaidTask(TaskManager manager) {
        manager.add(new TaskSmartCombat());
        manager.add(new TaskGeneralCombat());
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] registered smart_combat (active) + general_combat (no task overrides)");
    }

    @Override
    public void addExtraMaidBrain(ExtraMaidBrainManager manager) {
        manager.addExtraMaidBrain(new PickupChainBrain());
        manager.addExtraMaidBrain(new HealMealBrain());
        manager.addExtraMaidBrain(new PotionAssistBrain());
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] registered chain pickup core behaviour (priority {})",
                PickupChainBrain.PRIORITY);
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] registered heal-meal kiting core behaviour (priority {})",
                HealMealBrain.PRIORITY);
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] registered potion assist core behaviour (priority {})",
                PotionAssistBrain.PRIORITY);
    }
}
