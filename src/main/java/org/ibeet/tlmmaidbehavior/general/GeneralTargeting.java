package org.ibeet.tlmmaidbehavior.general;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/** Target-validity helpers shared by the general-combat target manager. */
public final class GeneralTargeting {
    /** Parsed forms of the two configured entity-name lists (1.9.3). */
    private static final Prepared SPECIAL_TARGETS = new Prepared();
    private static final Prepared RANGED_TARGETS = new Prepared();

    private GeneralTargeting() {
    }

    public static boolean isValid(EntityMaid maid, LivingEntity target, boolean ownerAssist, boolean requireSight) {
        if (!isCommonValid(maid, target)) {
            return false;
        }
        if (requireSight && !maid.canSee(target)) {
            return false;
        }
        if (ownerAssist) {
            return withinOwnerAssistRange(maid, target);
        }
        return maid.isWithinRestriction(target.blockPosition()) && withinCombatRange(maid, target);
    }

    /** Current target: keep it if it is within either the owner-assist or the combat radius. */
    public static boolean isValidCurrent(EntityMaid maid, LivingEntity target) {
        if (!isCommonValid(maid, target)) {
            return false;
        }
        return withinOwnerAssistRange(maid, target) || withinCombatRange(maid, target);
    }

    /**
     * 0.9.1 step 1: self-defence. Measured from the maid, requires line of sight, and deliberately
     * ignores the maid's home restriction so an attacker next to a maid far from home still counts.
     */
    public static boolean isValidSelfDefence(EntityMaid maid, LivingEntity target) {
        return isCommonValid(maid, target)
                && maid.canSee(target)
                && maid.distanceTo(target) <= MaidBehaviorConfig.COMBAT_RADIUS.get();
    }

    /**
     * 0.9.1 step 4: the mob the maid last attacked. No line-of-sight requirement (it was just hit).
     * The 200-tick expiry is enforced by {@code MaidTargetTracker} / the caller's fallback check.
     * 1.3.10: uses its own {@code last_attack_radius} (default 32) instead of {@code combat_radius}.
     */
    public static boolean isValidMaidLastHurt(EntityMaid maid, LivingEntity target) {
        return isCommonValid(maid, target)
                && maid.distanceTo(target) <= MaidBehaviorConfig.MAID_LAST_ATTACK_RADIUS.get();
    }

    /** 0.9.1 step 5: a configured special target, at the same range/sight as "nearest visible". */
    public static boolean isValidSpecial(EntityMaid maid, LivingEntity target) {
        return isSpecialTarget(target) && isValid(maid, target, false, true);
    }

    public static boolean isSpecialTarget(LivingEntity target) {
        return target != null
                && SPECIAL_TARGETS.prepare(MaidBehaviorConfig.GENERAL_SPECIAL_TARGETS.get())
                        .matches(target.getType());
    }

    public static boolean isRangedTarget(LivingEntity target) {
        return target != null
                && RANGED_TARGETS.prepare(MaidBehaviorConfig.GENERAL_RANGED_TARGETS.get())
                        .matches(target.getType());
    }

    /**
     * 1.9.3: the two entity-name lists are plain strings. Parsing an id / tag on every call was the
     * hottest per-tick cost once several maids run the shield gate (it runs 2~4 times per maid per
     * tick). Parse once per config instance and re-parse only when NeoForge hands us a new list
     * (config reload); tags are still resolved against the live tag table at match time, so
     * datapack reloads keep working.
     */
    private static final class Prepared {
        private List<? extends String> raw;
        private int revision = -1;
        private Set<ResourceLocation> ids = Set.of();
        private List<TagKey<EntityType<?>>> tags = List.of();

        Prepared prepare(List<? extends String> entries) {
            int currentRevision = MaidBehaviorConfig.revision();
            if (entries == this.raw && currentRevision == this.revision) {
                return this;
            }
            List<ResourceLocation> parsedIds = new ArrayList<>();
            List<TagKey<EntityType<?>>> parsedTags = new ArrayList<>();
            if (entries != null) {
                for (String rawEntry : entries) {
                    if (rawEntry == null) {
                        continue;
                    }
                    String value = rawEntry.trim();
                    if (value.isEmpty()) {
                        continue;
                    }
                    boolean tag = value.startsWith("#");
                    ResourceLocation id = ResourceLocation.tryParse(tag ? value.substring(1) : value);
                    if (id == null) {
                        continue;
                    }
                    if (tag) {
                        parsedTags.add(TagKey.create(Registries.ENTITY_TYPE, id));
                    } else {
                        parsedIds.add(id);
                    }
                }
            }
            this.raw = entries;
            this.revision = currentRevision;
            this.ids = Set.copyOf(parsedIds);
            this.tags = List.copyOf(parsedTags);
            return this;
        }

        boolean matches(EntityType<?> type) {
            if (this.ids.contains(EntityType.getKey(type))) {
                return true;
            }
            for (TagKey<EntityType<?>> tag : this.tags) {
                if (type.is(tag)) {
                    return true;
                }
            }
            return false;
        }
    }

    public static boolean withinCombatRange(EntityMaid maid, LivingEntity target) {
        if (maid.isHomeModeEnable()) {
            return maid.distanceTo(target) <= maid.getRestrictRadius();
        }
        LivingEntity owner = maid.getOwner();
        float radius = MaidBehaviorConfig.COMBAT_RADIUS.get();
        return owner == null ? maid.distanceTo(target) <= radius : owner.distanceTo(target) <= radius;
    }

    public static boolean withinOwnerAssistRange(EntityMaid maid, LivingEntity target) {
        if (maid.isHomeModeEnable()) {
            return maid.distanceTo(target) <= maid.getRestrictRadius();
        }
        LivingEntity owner = maid.getOwner();
        float radius = MaidBehaviorConfig.OWNER_ASSIST_RADIUS.get();
        return owner == null ? maid.distanceTo(target) <= radius : owner.distanceTo(target) <= radius;
    }

    public static boolean isAllied(EntityMaid maid, LivingEntity target) {
        return maid.getTeam() != null && target.getTeam() != null
                && maid.getTeam().isAlliedTo(target.getTeam());
    }

    public static boolean isOwnerPet(EntityMaid maid, LivingEntity target) {
        LivingEntity owner = maid.getOwner();
        if (owner == null) {
            return false;
        }
        if (target instanceof TamableAnimal tame && tame.getOwner() != null) {
            return owner.getUUID().equals(tame.getOwner().getUUID());
        }
        return target instanceof EntityMaid other && other.getOwner() == owner;
    }

    private static boolean isCommonValid(EntityMaid maid, LivingEntity target) {
        if (target == null || target == maid || !target.isAlive() || !maid.canAttack(target)) {
            return false;
        }
        LivingEntity owner = maid.getOwner();
        return target != owner && !isOwnerPet(maid, target) && !isAllied(maid, target);
    }
}
