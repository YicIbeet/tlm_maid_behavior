package org.ibeet.tlmmaidbehavior.ai;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.util.ItemsUtil;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

/**
 * Caches "does this maid have a matching projectile" for a few ticks.
 *
 * <p>The ammo check walks the backpack, and the bow/crossbow predicates are evaluated every tick by
 * the brain. Guards get away with a per-tick check because they only look at the two held hands; we
 * look at the whole backpack, so the scan is cached and invalidated from the equip / eat / container
 * events instead.
 */
public final class AmmoCache {
    private static final long TTL = 10L;
    private static final Map<UUID, Entry> CACHE = new ConcurrentHashMap<>();

    private AmmoCache() {
    }

    public static boolean hasArrow(EntityMaid maid) {
        long now = maid.tickCount;
        Entry entry = CACHE.get(maid.getUUID());
        if (entry != null && now - entry.tick() >= 0L && now - entry.tick() <= TTL) {
            return entry.hasArrow();
        }
        boolean value = scan(maid);
        CACHE.put(maid.getUUID(), new Entry(value, now));
        return value;
    }

    public static void invalidate(EntityMaid maid) {
        CACHE.remove(maid.getUUID());
    }

    /** 1.9.3: drop the entry when the maid dies, so a long session with many maids does not keep
     * one dead UUID per maid forever. */
    public static void clear(EntityMaid maid) {
        CACHE.remove(maid.getUUID());
    }

    private static boolean scan(EntityMaid maid) {
        ItemStack mainHand = maid.getMainHandItem();
        if (!(mainHand.getItem() instanceof ProjectileWeaponItem weapon)) {
            return false;
        }
        CombinedInvWrapper inv = maid.getAvailableInv(true);
        return ItemsUtil.findStackSlot(inv, weapon.getAllSupportedProjectiles()) >= 0;
    }

    private record Entry(boolean hasArrow, long tick) {
    }
}
