package org.ibeet.tlmmaidbehavior;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.ibeet.tlmmaidbehavior.client.MaidBehaviorClient;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;
import org.ibeet.tlmmaidbehavior.registry.ModItems;
import org.slf4j.Logger;

/**
 * Maid Behavior -- Touhou Little Maid addon.
 *
 * <p>Registers the common config, the global event hooks and the pickup rules.
 * The task registration lives in {@link MaidBehaviorExtension}, which TLM discovers
 * through {@code @LittleMaidExtension}.
 */
@Mod(MaidBehaviorMod.MOD_ID)
public final class MaidBehaviorMod {
    public static final String MOD_ID = "tlm_maid_behavior";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MaidBehaviorMod(IEventBus modEventBus, ModContainer modContainer) {
        ModItems.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.COMMON, MaidBehaviorConfig.SPEC);
        modEventBus.addListener(MaidBehaviorMod::onConfigReloading);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            MaidBehaviorClient.register(modContainer);
        }
        NeoForge.EVENT_BUS.register(MaidBehaviorEvents.class);
        NeoForge.EVENT_BUS.register(PickupRules.class);
        LOGGER.info("[tlm_maid_behavior] loaded");
    }

    /** 1.10.4: every save / reload bumps the revision so hot-path caches can refresh. */
    private static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == MaidBehaviorConfig.SPEC) {
            MaidBehaviorConfig.bumpRevision();
        }
    }
}
