package org.ibeet.tlmmaidbehavior.client;

import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * 1.10.4: in-game config screen registration.
 *
 * <p>Client-only. TLM's pattern: when Cloth Config is installed use its screen, otherwise fall
 * back to NeoForge's auto-generated {@link ConfigurationScreen}. Only loaded on the physical
 * client ({@code MaidBehaviorMod} checks {@code FMLEnvironment.dist}).
 */
public final class MaidBehaviorClient {
    private MaidBehaviorClient() {
    }

    public static void register(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, MaidBehaviorClient::createScreen);
    }

    private static Screen createScreen(ModContainer mod, Screen parent) {
        if (LoadingModList.get().getModFileById("cloth_config") != null) {
            return ClothConfigPage.create(parent);
        }
        return new ConfigurationScreen(mod, parent);
    }
}
