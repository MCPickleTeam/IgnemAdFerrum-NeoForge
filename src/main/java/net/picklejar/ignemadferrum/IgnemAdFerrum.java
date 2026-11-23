package net.picklejar.ignemadferrum;

import dev.ua.theroer.magicutils.Logger;
import dev.ua.theroer.magicutils.bootstrap.NeoForgeBootstrap;
import net.picklejar.ignemadferrum.commands.InteractionCommands;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.item.ModCreativeModeTabs;
import net.picklejar.ignemadferrum.registry.ModCatalogContent;
import net.picklejar.ignemadferrum.network.ConfigSyncS2C;
import net.picklejar.ignemadferrum.network.PacketRegistration;
import net.picklejar.ignemadferrum.timing.InteractionTimer;
import net.picklejar.ignemadferrum.timing.MountMountHandler;
import net.picklejar.ignemadferrum.timing.adapter.BlockAdapter;
import net.picklejar.ignemadferrum.timing.adapter.EntityAdapter;
import net.picklejar.ignemadferrum.worldgen.biome.MapDrivenBiomeSource;
import net.picklejar.ignemadferrum.worldgen.commands.MapCommands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.BiomeSource;
import com.mojang.serialization.MapCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nonnull;
import java.util.HashMap;
import java.util.Map;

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

        // Register map-driven biome source
        modEventBus.addListener((RegisterEvent event) -> {
            event.register(Registries.BIOME_SOURCE,
                    Identifier.fromNamespaceAndPath(MODID, "map_driven"),
                    () -> MapDrivenBiomeSource.CODEC);
        });

        // Register network packets
        modEventBus.register(new PacketRegistration());

        // Register runtime recipe and loot table generation (game event bus)
        ModCatalogContent.registerRuntimeData(NeoForge.EVENT_BUS);

        // Register interaction timing system (game event bus, server-side)
        NeoForge.EVENT_BUS.register(new InteractionTimer());

        // Register interaction timing adapters (single pipeline for all interactions)
        NeoForge.EVENT_BUS.register(new BlockAdapter());
        NeoForge.EVENT_BUS.register(new EntityAdapter());
        NeoForge.EVENT_BUS.register(new MountMountHandler());

        // Register /iaf interaction status command
        NeoForge.EVENT_BUS.register(new InteractionCommands());

        // Register /iaf map commands
        NeoForge.EVENT_BUS.register(new MapCommands());

        // Sync config to each player on login
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            sendConfigSyncToPlayer((net.minecraft.server.level.ServerPlayer) event.getEntity());
        });
    }

    /**
     * Build the timing config packet from current config.
     * Sends multipliers instead of precomputed durations — the client uses the same
     * TimerResolver as the server, so it only needs the multiplier overrides.
     */
    private static ConfigSyncS2C buildConfigPacket() {
        var timing = ModConfigs.getTiming();
        var resolver = net.picklejar.ignemadferrum.timing.model.TimerResolver.instance();

        // Collect non-default class multipliers
        Map<String, Double> classMults = new HashMap<>();
        for (Map.Entry<String, Double> entry : resolver.getClassMultipliers().entrySet()) {
            if (entry.getValue() != 1.0) {
                classMults.put(entry.getKey(), entry.getValue());
            }
        }

        // Collect non-default target multipliers
        Map<String, Double> targetMults = new HashMap<>();
        for (Map.Entry<String, Double> entry : resolver.getTargetMultipliers().entrySet()) {
            if (entry.getValue() != 1.0) {
                targetMults.put(entry.getKey(), entry.getValue());
            }
        }

        return new ConfigSyncS2C(
                timing.isEnabled(),
                timing.isHoldToUse(),
                timing.isSkipInCreative(),
                timing.getGlobalMultiplier(),
                classMults,
                targetMults);
    }

    /**
     * Send timing config to a single player (on login).
     */
    private static void sendConfigSyncToPlayer(net.minecraft.server.level.ServerPlayer player) {
        ConfigSyncS2C packet = buildConfigPacket();
        PacketDistributor.sendToPlayer(player, packet);
        org.slf4j.LoggerFactory.getLogger(IgnemAdFerrum.class).info(
                "[Interaction] Sent ConfigSyncS2C to {} (enabled={}, globalMultiplier={})",
                player.getScoreboardName(), packet.enabled(), packet.globalMultiplier());
    }

    /**
     * Send timing config to all connected players (e.g. after config reload).
     */
    public static void sendConfigSyncToAll() {
        ConfigSyncS2C packet = buildConfigPacket();
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.getPlayerList().getPlayers().forEach(player -> {
                PacketDistributor.sendToPlayer(player, packet);
                org.slf4j.LoggerFactory.getLogger(IgnemAdFerrum.class).info(
                        "[Interaction] Sent ConfigSyncS2C to {} (enabled={}, globalMultiplier={})",
                        player.getScoreboardName(), packet.enabled(), packet.globalMultiplier());
            });
        }
    }
}
