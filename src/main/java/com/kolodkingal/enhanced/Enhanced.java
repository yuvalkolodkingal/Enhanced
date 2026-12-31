package com.kolodkingal.enhanced;

import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.config.core.ConfigFile;
import com.kolodkingal.enhanced.config.core.Configs;
import com.kolodkingal.enhanced.config.neoforge.ConfigNeoForge;
import com.kolodkingal.enhanced.network.ModNetwork;
import com.kolodkingal.enhanced.platform.Platform;
import com.kolodkingal.enhanced.platform.neoforge.NeoRegistrars;
import com.kolodkingal.enhanced.platform.neoforge.NeoSetup;
import com.kolodkingal.enhanced.registry.ModArmorMaterials;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.registry.ModBlockEntities;
import com.kolodkingal.enhanced.registry.ModBlocks;
import com.kolodkingal.enhanced.registry.ModCreativeTab;
import com.kolodkingal.enhanced.registry.ModDataComponents;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModEntities;
import com.kolodkingal.enhanced.registry.ModItems;
import com.kolodkingal.enhanced.registry.ModParticles;
import com.kolodkingal.enhanced.registry.ModSounds;
import com.kolodkingal.enhanced.registry.ModStructures;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

/**
 * Enhanced: become an MCU hero.
 */
/* Started by boot.EnhancedBoot (the jar's only @Mod), which picks the copy of the running Minecraft version. */
public class Enhanced {
    public static final String MODID = "enhanced";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Enhanced(IEventBus modBus, ModContainer container) {
        // (the bridge used to start on FMLConstructModEvent, found by scanning; a copy for another version must never be
        // found, so it is started here, before anything registers a listener)
        com.kolodkingal.enhanced.platform.neoforge.bridge.NeoForgeBridge.install();
        // Port P0: the platform layer's NeoForge glue (attachments, messages, entity attributes) comes first.
        NeoSetup.init(modBus);
        //#if <1.21.4
        NeoRegistrars.register(ModArmorMaterials.ARMOR_MATERIALS, modBus);
        //#endif
        NeoRegistrars.register(ModDataComponents.DATA_COMPONENTS, modBus);
        NeoRegistrars.register(ModBlocks.BLOCKS, modBus);
        NeoRegistrars.register(ModBlockEntities.BLOCK_ENTITIES, modBus);
        NeoRegistrars.register(ModItems.ITEMS, modBus);
        NeoRegistrars.register(ModEffects.EFFECTS, modBus);
        NeoRegistrars.register(ModEntities.ENTITIES, modBus);
        //#if >=1.21.5
        //$$ NeoRegistrars.register(ModEntities.SERIALIZERS, modBus);
        //#endif
        ModAttachments.init();
        NeoRegistrars.register(ModParticles.PARTICLES, modBus);
        NeoRegistrars.register(ModSounds.SOUNDS, modBus);
        // 3.3: the world structures (the Hydra outposts, Mjolnir's landing sites, the Mutant School).
        NeoRegistrars.register(ModStructures.STRUCTURE_TYPES, modBus);
        NeoRegistrars.register(ModStructures.STRUCTURE_PIECES, modBus);
        NeoRegistrars.register(ModStructures.PLACEMENTS, modBus); // (3.45: O.X.E.'s laboratories)
        // 3.5: the chunk generator of Asgard.
        NeoRegistrars.register(com.kolodkingal.enhanced.registry.ModChunkGenerators.CHUNK_GENERATORS, modBus);
        NeoRegistrars.register(ModStructures.PROCESSORS, modBus);
        // 3.6: the stones' recipe (a stone out of its vessel) and loot function (a site stone in a chest).
        NeoRegistrars.register(com.kolodkingal.enhanced.registry.ModRecipes.SERIALIZERS, modBus);
        NeoRegistrars.register(com.kolodkingal.enhanced.registry.ModLootFunctions.FUNCTIONS, modBus);
        NeoRegistrars.register(ModCreativeTab.TABS, modBus);
        // 3.8: the beams of Iron Man's suits and Love's eyes (their styles, by id, on both sides).
        com.kolodkingal.enhanced.beam.AvengersBeams.init();
        com.kolodkingal.enhanced.ability.CosmicSpider.init(); // (3.18: Cosmic Spider-Man's beam styles)
        // Port P0: the messages are declared on the platform's channels; NeoSetup registers them.
        ModNetwork.register();
        com.kolodkingal.enhanced.network.SpeedNetwork.register();
        com.kolodkingal.enhanced.network.SpiderNetwork.register();
        ModEntities.registerAttributes();
        // ===== port P0 L7 =====
        // The mod's own config files (config/core): the server's read as a server starts, the client's now on a client.
        Configs.register(ConfigFile.Type.SERVER, EnhancedConfig.SPEC);
        Configs.register(ConfigFile.Type.CLIENT, EnhancedClientConfig.SPEC);
        ConfigNeoForge.install(modBus);
        if (Platform.get().isPhysicalClient()) {
            Configs.loadClientConfigs();
        }
        // ===== end port P0 L7 =====
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
