package org.ibeet.tlmmaidbehavior.registry;

import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;

/**
 * Icon-only items (1.10.1).
 *
 * <p>They are deliberately not in a creative tab: the maid task GUI shows them through
 * {@code ITask#getIcon()}, and they exist only so the two combat tasks can display their drawn
 * icons. {@code /give} can still obtain them.
 */
public final class ModItems {
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(MaidBehaviorMod.MOD_ID);

    public static final DeferredItem<Item> SMART_COMBAT_ICON =
            ITEMS.registerSimpleItem("smart_combat_icon", new Item.Properties());

    public static final DeferredItem<Item> GENERAL_COMBAT_ICON =
            ITEMS.registerSimpleItem("general_combat_icon", new Item.Properties());

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
