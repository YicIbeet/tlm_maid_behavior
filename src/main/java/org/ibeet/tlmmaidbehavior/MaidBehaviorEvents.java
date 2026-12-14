package org.ibeet.tlmmaidbehavior;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidAfterEatEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidEquipEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidHurtTarget;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTickEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.inventory.container.AbstractMaidContainer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.ibeet.tlmmaidbehavior.ai.BorrowReturnState;
import org.ibeet.tlmmaidbehavior.ai.AmmoCache;
import org.ibeet.tlmmaidbehavior.ai.ExtraHandMeal;
import org.ibeet.tlmmaidbehavior.ai.ExtraHandState;
import org.ibeet.tlmmaidbehavior.ai.HealMealKiteState;
import org.ibeet.tlmmaidbehavior.ai.HealMealState;
import org.ibeet.tlmmaidbehavior.ai.MaidTargetTracker;
import org.ibeet.tlmmaidbehavior.ai.MealLockState;
import org.ibeet.tlmmaidbehavior.ai.OwnerAssistTracker;
import org.ibeet.tlmmaidbehavior.ai.PickupChainState;
import org.ibeet.tlmmaidbehavior.ai.PotionAssistState;
import org.ibeet.tlmmaidbehavior.ai.PotionUse;
import org.ibeet.tlmmaidbehavior.ai.TargetGiveUpMemory;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.general.CombatRetreatState;
import org.ibeet.tlmmaidbehavior.general.GeneralCombatRegistry;
import org.ibeet.tlmmaidbehavior.smart.SmartCombatRegistry;

/**
 * Global event hooks used by General Combat: ammo-cache invalidation, owner/maid combat
 * bookkeeping and the shield hit counter.
 *
 * <p>These are deliberately not brain behaviours: they only record facts (who hit whom, that a
 * hit landed) or invalidate a short-lived cache. (The smart-combat dispatch refresh hooks were
 * removed in 1.0.0; smart combat came back in 1.9.0 without needing them.)
 */
public final class MaidBehaviorEvents {
    private MaidBehaviorEvents() {
    }

    @SubscribeEvent
    public static void onMaidEquip(MaidEquipEvent event) {
        if (event.getSlot() == EquipmentSlot.MAINHAND) {
            AmmoCache.invalidate(event.getMaid());
        }
    }

    @SubscribeEvent
    public static void onMaidAte(MaidAfterEatEvent event) {
        AmmoCache.invalidate(event.getMaid());
        BorrowReturnState.onConsumed(event.getMaid());
    }

    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (event.getContainer() instanceof AbstractMaidContainer container) {
            AmmoCache.invalidate(container.getMaid());
        }
    }

    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close event) {
        if (event.getContainer() instanceof AbstractMaidContainer container) {
            AmmoCache.invalidate(container.getMaid());
        }
    }

    /** Records who the player is fighting, keeping the two directions apart since 0.9.1. */
    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof Player owner && victim != owner) {
            track(owner, victim, true);
        } else if (victim instanceof Player owner && attacker instanceof LivingEntity mob) {
            track(owner, mob, false);
        } else if (attacker instanceof EntityMaid maid && victim != maid) {
            MaidTargetTracker.record(maid, victim, victim.level().getGameTime());
        }
    }

    /**
     * Counts every hostile hit on a maid, including a hit fully blocked by the shield. This is the
     * weapon-patience input; {@code LivingDamageEvent.Post} is too late because a blocked hit never
     * reaches it.
     */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof EntityMaid maid) || maid.level().isClientSide()) {
            return;
        }
        Entity source = event.getSource().getEntity();
        if (source instanceof LivingEntity attacker && attacker != maid && maid.canAttack(attacker)) {
            GeneralCombatRegistry.onMaidHurt(maid);
            SmartCombatRegistry.onMaidHurt(maid);
        }
    }

    /**
     * 1.3.16 diagnostics: whether a maid melee actually reached {@code doHurtTarget} and whether
     * another mod cancelled it. Behaviour is unchanged; only logs when {@code trident_diag_log}.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMaidHurtPre(MaidHurtTarget.Pre event) {
        if (!MaidBehaviorConfig.TRIDENT_DIAG_LOG.get()) {
            return;
        }
        EntityMaid maid = event.getMaid();
        Entity target = event.getTarget();
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] maid-hurt-pre: maid={} target={} hand={} canceled={}",
                shortId(maid), target == null ? "-" : target.getId(),
                maid.getMainHandItem().getItem(), event.isCanceled());
    }

    @SubscribeEvent
    public static void onMaidHurtPost(MaidHurtTarget.Post event) {
        if (!MaidBehaviorConfig.TRIDENT_DIAG_LOG.get()) {
            return;
        }
        EntityMaid maid = event.getMaid();
        Entity target = event.getTarget();
        MaidBehaviorMod.LOGGER.info(
                "[tlm_maid_behavior] maid-hurt-post: maid={} target={} hand={} hurt={}",
                shortId(maid), target == null ? "-" : target.getId(),
                maid.getMainHandItem().getItem(), event.isHurt());
    }

    private static String shortId(EntityMaid maid) {
        return maid.getUUID().toString().substring(0, 8);
    }

    /**
     * 1.3.0: all maids can be made immune to fall damage. Only the standard
     * {@code LivingEntity#causeFallDamage} path is covered; other damage types are untouched.
     */
    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (!MaidBehaviorConfig.IMMUNE_FALL_DAMAGE.get()) {
            return;
        }
        if (event.getEntity() instanceof EntityMaid maid && !maid.level().isClientSide()) {
            event.setCanceled(true);
        }
    }

    private static void track(Player owner, LivingEntity target, boolean ownerDealt) {
        long gameTime = target.level().getGameTime();
        boolean changed = ownerDealt
                ? OwnerAssistTracker.recordDealt(owner, target, gameTime)
                : OwnerAssistTracker.recordHurtBy(owner, target, gameTime);
        if (!changed || !MaidBehaviorConfig.DEBUG_TARGET_LOG.get()) {
            return;
        }
        MaidBehaviorMod.LOGGER.info("[tlm_maid_behavior] assist hint ({}): owner={} -> {}",
                ownerDealt ? "owner-dealt" : "owner-hurt-by",
                owner.getName().getString(), target.getName().getString());
        if (target.level() instanceof ServerLevel level) {
            for (EntityMaid maid : level.getEntitiesOfClass(EntityMaid.class,
                    owner.getBoundingBox().inflate(64.0))) {
                MaidBehaviorMod.LOGGER.info(
                        "[tlm_maid_behavior]   maid {} task={} mainHand={} activity={} distOwner={} reach={}",
                        maid.getUUID().toString().substring(0, 8),
                        maid.getTask().getUid(),
                        maid.getMainHandItem().getItem(),
                        maid.getScheduleDetail(),
                        String.format("%.1f", maid.distanceTo(owner)),
                        maid.hasRestriction()
                                ? String.format("%.0f", maid.getRestrictRadius())
                                : "none");
            }
        }
    }

    /** Pending food returns and chain pickup cleanup are cheap map lookups; no tick logic. */
    @SubscribeEvent
    public static void onMaidTick(MaidTickEvent event) {
        EntityMaid maid = event.getMaid();
        if (maid.level().isClientSide()) {
            return;
        }
        PotionUse.tick(maid);
        BorrowReturnState.tick(maid);
        MealLockState.tick(maid);
        ExtraHandState.tick(maid);
        HealMealState.tick(maid);
        HealMealKiteState.tick(maid);
        PickupChainState.tick(maid);
    }

    /**
     * 1.10.9: every per-UUID state map is static, so a "save and quit to title" -> re-enter in
     * the same JVM would otherwise carry records into a world where the same UUID belongs to a
     * brand-new entity. Drop the runtime latches and the dispatcher caches at the only point
     * where the old levels are guaranteed to be gone.
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        int retreat = CombatRetreatState.clearAll();
        int potion = PotionAssistState.clearAll();
        int meal = MealLockState.clearAll();
        int heal = HealMealState.clearAll();
        int kite = HealMealKiteState.clearAll();
        int pickup = PickupChainState.clearAll();
        int dispatchers = GeneralCombatRegistry.clearAll() + SmartCombatRegistry.clearAll();
        int total = retreat + potion + meal + heal + kite + pickup + dispatchers;
        if (total > 0) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] state cleared on server stop: retreat={} potion={} meal={} "
                            + "heal={} kite={} pickup={} dispatchers={}",
                    retreat, potion, meal, heal, kite, pickup, dispatchers);
        }
    }

    @SubscribeEvent
    public static void onMaidDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof EntityMaid maid) {
            CombatRetreatState.clear(maid);
            BorrowReturnState.forceReturn(maid, "death");
            AmmoCache.clear(maid);
            MealLockState.clear(maid);
            ExtraHandState.clearAndSettle(maid, "death");
            ExtraHandMeal.clearLogState(maid);
            HealMealState.clear(maid);
            HealMealKiteState.clear(maid);
            PickupChainState.clear(maid);
            PotionUse.clear(maid);
            TargetGiveUpMemory.clear(maid);
        }
    }
}
