package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidTridentTargetTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.TridentItem;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * TLM's trident throw task with the "check before charging" gate.
 *
 * <p>Before a <b>new</b> charge starts, if the current target is inside the trident melee range
 * (85% of the current melee reach), skip the charge and let {@code MaidMeleeAttack} handle it.
 * 1.3.17: if a charge has already started and the target enters that band, the charge is
 * <b>cancelled immediately</b>; the target task does not throw this tick.
 *
 * <p>Also pauses while the off-hand shield (or food) occupies the use-item slot, so the shield is
 * not mistaken for a trident charge.
 */
public class GatedTridentTargetTask extends MaidTridentTargetTask {
    @Override
    protected void start(ServerLevel level, EntityMaid maid, long gameTime) {
        if (maid.isBlocking()) {
            return; // do not put the trident-raise pose on top of a raised shield
        }
        super.start(level, maid, gameTime);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid maid, long gameTime) {
        boolean charging = maid.isUsingItem()
                && maid.getUseItem().getItem() instanceof TridentItem;
        LivingEntity target = maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);

        // 1.3.17: entering the 85% band cancels an ongoing charge immediately. The melee task runs
        // before this task in GeneralCombatDispatch, so it usually gets the same-tick attempt; if
        // its own triggers (cooldown / visibility) fail, the charge is still lost by design.
        if (charging && MaidBehaviorConfig.GENERAL_TRIDENT_MELEE.get()
                && target != null && TridentMeleeRange.within(maid, maid.distanceTo(target))) {
            maid.stopUsingItem();
            if (maid.isSwingingArms()) {
                maid.setSwingingArms(false);
            }
            return;
        }

        if (maid.isUsingItem() && !charging) {
            if (maid.isSwingingArms()) {
                maid.setSwingingArms(false);
            }
            return; // shield / food: pause the throw
        }

        if (!charging && MaidBehaviorConfig.GENERAL_TRIDENT_MELEE.get()
                && target != null && TridentMeleeRange.within(maid, maid.distanceTo(target))) {
            if (maid.isSwingingArms()) {
                maid.setSwingingArms(false);
            }
            return; // do not start a new charge; melee will handle this target
        }

        if (!maid.isUsingItem() && !maid.isSwingingArms()) {
            maid.setSwingingArms(true);
        }
        super.tick(level, maid, gameTime);
    }
}
