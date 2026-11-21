package net.picklejar.ignemadferrum;

import dev.ua.theroer.magicutils.Logger;
import dev.ua.theroer.magicutils.bootstrap.NeoForgeBootstrap;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.item.ModCreativeModeTabs;
import net.picklejar.ignemadferrum.registry.ModCatalogContent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nonnull;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(IgnemAdFerrum.MODID)
public class IgnemAdFerrum {
    public static final String MODID = "iaf";
    public static Logger LOGGER;

    public IgnemAdFerrum(@Nonnull IEventBus modEventBus, @Nonnull ModContainer modContainer) {
        // Bootstrap the whole MagicUtils runtime (platform, config, logger,
        // language, messages, client-locale sync) in one managed container
        // instead of wiring the managers by hand.
        NeoForgeBootstrap.RuntimeResult bootstrap = NeoForgeBootstrap
                .forMod(MODID, ServerLifecycleHooks::getCurrentServer)
                .language("en")
                .enableDiagnostics()
                .buildRuntime();

        bootstrap.runtime();
        LOGGER = bootstrap.logger();
        LOGGER.info("MagicUtils runtime initialised for Ignem Ad Ferrum");

        ModConfigs.init(bootstrap.configManager());

        ModCatalogContent.register(modEventBus);
        ModCatalogContent.registerWorldgen(modEventBus);
        ModCreativeModeTabs.register(modEventBus);
        modEventBus.addListener(ModCatalogContent::populateCreativeTabs);

        // Register runtime recipe and loot table generation (game event bus)
        ModCatalogContent.registerRuntimeData(NeoForge.EVENT_BUS);
    }
}
