package net.picklejar.ignemadferrum;

import dev.ua.theroer.magicutils.Logger;
import dev.ua.theroer.magicutils.bootstrap.NeoForgeBootstrap;
import dev.ua.theroer.magicutils.commands.CommandRegistry;
import dev.ua.theroer.magicutils.diagnostics.DiagnosticsCommandSupport;
import dev.ua.theroer.magicutils.logger.LoggerCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelData;
import net.picklejar.ignemadferrum.commands.InteractionCommands;
import net.picklejar.ignemadferrum.commands.MapCommands;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.map.MapDescriptorLoader;
import net.picklejar.ignemadferrum.map.MapExploration;
import net.picklejar.ignemadferrum.map.MapScrollItem;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;
import net.picklejar.ignemadferrum.common.map.MapProjection;
import net.picklejar.ignemadferrum.item.ModCreativeModeTabs;
import net.picklejar.ignemadferrum.network.ConfigSyncS2C;
import net.picklejar.ignemadferrum.network.PacketRegistration;
import net.picklejar.ignemadferrum.registry.ModCatalogContent;
import net.picklejar.ignemadferrum.timing.InteractionTimer;
import net.picklejar.ignemadferrum.timing.MountMountHandler;
import net.picklejar.ignemadferrum.timing.adapter.BlockAdapter;
import net.picklejar.ignemadferrum.timing.adapter.EntityAdapter;
import net.picklejar.ignemadferrum.worldgen.TerrumbraWorldgenRegistration;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nonnull;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(IgnemAdFerrum.MODID)
public class IgnemAdFerrum {
    public static final String MODID = "iaf";
    private static final String MAGICUTILS_COMMAND_REGISTRY = "MagicUtils";
    public static final ResourceKey<Level> TERRUMBRA_LEVEL = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "terrumbra"));
    /** The id Terrumbra had before (a typo): worlds made then keep it, and are still recognised. */
    public static final ResourceKey<Level> LEGACY_TERRUMBRA_LEVEL = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "terrubra"));
    private static final ResourceKey<LevelStem> TERRUMBRA_STEM = ResourceKey.create(
            Registries.LEVEL_STEM, Identifier.fromNamespaceAndPath(MODID, "terrumbra"));

    /** Whether a dimension is Terrumbra (under its id, or the old one of worlds made before). */
    public static boolean isTerrumbra(ResourceKey<Level> dimension) {
        return TERRUMBRA_LEVEL.equals(dimension) || LEGACY_TERRUMBRA_LEVEL.equals(dimension);
    }

    /** The world's Terrumbra level (under either id), or null if it has none. */
    public static net.minecraft.server.level.ServerLevel terrumbra(net.minecraft.server.MinecraftServer server) {
        net.minecraft.server.level.ServerLevel level = server.getLevel(TERRUMBRA_LEVEL);
        return level != null ? level : server.getLevel(LEGACY_TERRUMBRA_LEVEL);
    }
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
        modEventBus.addListener(TerrumbraWorldgenRegistration::register);
        ModCreativeModeTabs.register(modEventBus);
        modEventBus.addListener(ModCatalogContent::populateCreativeTabs);

        // Register network packets
        modEventBus.register(new PacketRegistration());

        // Fog of war of the world map (per-player explored cells)
        MapExploration.register(modEventBus);
        MapScrollItem.register(modEventBus);
        net.picklejar.ignemadferrum.map.LoreBookItem.register(modEventBus);

        // Layered equipment and the inventory that shows it
        net.picklejar.ignemadferrum.equipment.PlayerEquipment.register(modEventBus);
        net.picklejar.ignemadferrum.equipment.EquipmentItems.register(modEventBus);
        net.picklejar.ignemadferrum.equipment.IafInventoryMenu.register(modEventBus);

        // Combat in the manner of Kingdom Come: damage kinds, body parts, layered armour
        net.picklejar.ignemadferrum.combat.BandageItem.register(modEventBus);
        net.picklejar.ignemadferrum.combat.FencingManualItem.register(modEventBus);
        net.picklejar.ignemadferrum.equipment.WornSync.register();
        net.picklejar.ignemadferrum.equipment.Soiling.register();
        net.picklejar.ignemadferrum.equipment.Carrying.register();
        net.picklejar.ignemadferrum.equipment.Layering.register();
        net.picklejar.ignemadferrum.entity.ModEntities.register(modEventBus);
        net.picklejar.ignemadferrum.combat.Combat.register(modEventBus);
        // Smithing in the world, as in Kingdom Come
        net.picklejar.ignemadferrum.smithing.Smithing.register(modEventBus);
        net.picklejar.ignemadferrum.combat.VanillaGearRemoval.register(modEventBus);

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
        NeoForge.EVENT_BUS.register(new MapCommands());

        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,
                (RegisterCommandsEvent event) -> ensureMagicUtilsCommandRegistry(event));

        // Sync config to each player on login
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            var player = (net.minecraft.server.level.ServerPlayer) event.getEntity();
            sendConfigSyncToPlayer(player);
        });

        NeoForge.EVENT_BUS.addListener(IgnemAdFerrum::onCreateSpawnPosition);
    }

    private static void ensureMagicUtilsCommandRegistry(RegisterCommandsEvent event) {
        if (ensureMagicUtilsCommandRegistry(LOGGER.getCore())) {
            LOGGER.warn("Restored MagicUtils command registry after integrated server shutdown");
        }
    }

    static boolean ensureMagicUtilsCommandRegistry(LoggerCore loggerCore) {
        if (CommandRegistry.isInitialized(MAGICUTILS_COMMAND_REGISTRY)) {
            return false;
        }

        var registry = CommandRegistry.create(
                MAGICUTILS_COMMAND_REGISTRY, MAGICUTILS_COMMAND_REGISTRY, loggerCore);
        DiagnosticsCommandSupport.registerTypeParsers(registry.commandManager());
        return true;
    }

    private static void onCreateSpawnPosition(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !Level.OVERWORLD.equals(level.dimension())
                || !level.getServer().getWorldGenSettings().dimensions().dimensions().containsKey(TERRUMBRA_STEM)) {
            return;
        }

        BlockPos position = findTerrumbraSpawn(level);
        event.getSettings().setSpawn(LevelData.RespawnData.of(TERRUMBRA_LEVEL, position, 0.0F, 0.0F));
        event.setCanceled(true);
        LOGGER.info("Set IAF Terrumbra spawn from map descriptor to " + position);
    }

    private static BlockPos findTerrumbraSpawn(ServerLevel level) {
        try {
            var resourceManager = level.getServer().getResourceManager();
            MapDescriptor config = MapDescriptorLoader.load(resourceManager,
                    Identifier.fromNamespaceAndPath(MODID, "maps/terral_map"));
            Identifier mapId = Identifier.tryParse(config.map());
            if (mapId == null) {
                throw new IllegalArgumentException("Invalid Terrumbra map identifier: " + config.map());
            }
            var resource = resourceManager.getResource(mapId)
                    .orElseThrow(() -> new IOException("Map resource not found: " + mapId));
            BufferedImage image;
            try (InputStream input = resource.open()) {
                image = javax.imageio.ImageIO.read(input);
            }
            if (image == null) {
                throw new IOException("Unable to decode map image: " + mapId);
            }
            MapProjection projection = new MapProjection(
                    config.blocksPerPixel(), config.originX(), config.originZ(), image.getWidth(), image.getHeight());
            MapDescriptor.SpawnPixel spawn = config.spawn();
            if (!projection.isInMapBounds(spawn.x(), spawn.z())) {
                throw new IllegalStateException("Terrumbra spawn pixel is outside the map image");
            }
            int worldX = projection.pixelToBlockX(spawn.x()) + projection.getScale() / 2;
            int worldZ = projection.pixelToBlockZ(spawn.z()) + projection.getScale() / 2;
            return new BlockPos(worldX, 0, worldZ);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load Terrumbra map spawn descriptor", exception);
        }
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
    /**
     * After the timing settings were changed in game (the mod's settings screen, own world only): saves them and
     * sends them again to everyone on the server.
     */
    /** The gameplay settings as the config file has them, put in force (on the server; in one's own world for both sides). */
    public static void loadGameplay() {
        var gameplay = ModConfigs.getGameplay();
        if (gameplay == null) {
            return;
        }
        net.picklejar.ignemadferrum.equipment.Carrying.preset = net.picklejar.ignemadferrum.equipment.Carrying.Preset.of(gameplay.getInventory());
        if (gameplay.getFeatures() != null) {
            net.picklejar.ignemadferrum.settings.Features.apply(gameplay.getFeatures());
        }
    }

    /** Writes the switches in force into the gameplay settings (before they are saved). */
    public static void storeGameplay() {
        var gameplay = ModConfigs.getGameplay();
        if (gameplay != null) {
            gameplay.setInventory(net.picklejar.ignemadferrum.equipment.Carrying.preset.name().toLowerCase());
            gameplay.setFeatures(new java.util.LinkedHashMap<>(net.picklejar.ignemadferrum.settings.Features.snapshot()));
        }
    }

    /** After the inventory preset was changed in game (own world): saves it, applies it, sends it to everyone. */
    public static void applyGameplayChange(net.minecraft.server.MinecraftServer server) {
        storeGameplay();
        ModConfigs.saveGameplay();
        server.execute(() -> server.getPlayerList().getPlayers().forEach(IgnemAdFerrum::sendConfigSyncToPlayer));
    }

    public static void applyTimingChange(net.minecraft.server.MinecraftServer server) {
        ModConfigs.saveTiming();
        net.picklejar.ignemadferrum.timing.model.TimerResolver.instance()
                .setGlobalMultiplier(ModConfigs.getTiming().getGlobalMultiplier());
        server.execute(() -> server.getPlayerList().getPlayers().forEach(IgnemAdFerrum::sendConfigSyncToPlayer));
    }

    private static void sendConfigSyncToPlayer(net.minecraft.server.level.ServerPlayer player) {
        // the server's gameplay settings: how much a body carries, which systems are on
        loadGameplay();
        PacketDistributor.sendToPlayer(player, new net.picklejar.ignemadferrum.network.InventoryPresetS2C(
                net.picklejar.ignemadferrum.equipment.Carrying.preset.name(), net.picklejar.ignemadferrum.settings.Features.snapshot()));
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
