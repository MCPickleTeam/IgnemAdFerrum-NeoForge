package net.picklejar.ignemadferrum;

import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import dev.ua.theroer.magicutils.Logger;
import dev.ua.theroer.magicutils.bootstrap.NeoForgeBootstrap;
import dev.ua.theroer.magicutils.commands.CommandRegistry;
import dev.ua.theroer.magicutils.diagnostics.DiagnosticsCommandSupport;
import dev.ua.theroer.magicutils.logger.LoggerCore;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HangingMossBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.picklejar.ignemadferrum.client.InteractionProgressRenderer;
import net.picklejar.ignemadferrum.combat.BandageItem;
import net.picklejar.ignemadferrum.combat.Combat;
import net.picklejar.ignemadferrum.combat.FencingManualItem;
import net.picklejar.ignemadferrum.combat.VanillaGearRemoval;
import net.picklejar.ignemadferrum.commands.InteractionCommands;
import net.picklejar.ignemadferrum.commands.MapCommands;
import net.picklejar.ignemadferrum.commands.SettlementCommands;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;
import net.picklejar.ignemadferrum.common.map.MapProjection;
import net.picklejar.ignemadferrum.entity.ModEntities;
import net.picklejar.ignemadferrum.equipment.EquipmentItems;
import net.picklejar.ignemadferrum.equipment.IafInventoryMenu;
import net.picklejar.ignemadferrum.equipment.Layering;
import net.picklejar.ignemadferrum.equipment.PlayerEquipment;
import net.picklejar.ignemadferrum.equipment.Soiling;
import net.picklejar.ignemadferrum.equipment.TooHeavyTho;
import net.picklejar.ignemadferrum.equipment.TormozokVidMamy;
import net.picklejar.ignemadferrum.equipment.WornSync;
import net.picklejar.ignemadferrum.fire.Hearths;
import net.picklejar.ignemadferrum.furniture.MasonryBlock;
import net.picklejar.ignemadferrum.furniture.StrawLitterBlock;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.item.ModCreativeModeTabs;
import net.picklejar.ignemadferrum.map.KnownSettlements;
import net.picklejar.ignemadferrum.map.LoreBookItem;
import net.picklejar.ignemadferrum.map.MapExploration;
import net.picklejar.ignemadferrum.map.MapScrollItem;
import net.picklejar.ignemadferrum.network.ConfigSyncS2C;
import net.picklejar.ignemadferrum.network.InventoryPresetS2C;
import net.picklejar.ignemadferrum.network.PackRegistrat;
import net.picklejar.ignemadferrum.network.TimerModulesS2C;
import net.picklejar.ignemadferrum.registry.ModCatalogContent;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.smithing.AddonMetals;
import net.picklejar.ignemadferrum.smithing.Smithing;
import net.picklejar.ignemadferrum.timing.InteractionTimer;
import net.picklejar.ignemadferrum.timing.MountMountHandler;
import net.picklejar.ignemadferrum.timing.adapter.BlockAdapter;
import net.picklejar.ignemadferrum.timing.adapter.EntityAdapter;
import net.picklejar.ignemadferrum.timing.breaking.BlockBreaking;
import net.picklejar.ignemadferrum.timing.crafting.TimedCrafting;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;
import net.picklejar.ignemadferrum.worldgen.GroundLitterBlock;
import net.picklejar.ignemadferrum.worldgen.MarshPlantBlock;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapRuntime;
import net.picklejar.ignemadferrum.worldgen.TerrumbraWolves;
import net.picklejar.ignemadferrum.worldgen.TerrumbraWorldgenRegistration;
import net.picklejar.ignemadferrum.worldgen.BerryThicketBlock;
import net.picklejar.ignemadferrum.worldgen.ThicketBlock;
import net.picklejar.ignemadferrum.worldgen.WildBerryBlock;
import net.picklejar.ignemadferrum.worldgen.settlement.SettlementRegistration;
import org.slf4j.LoggerFactory;

@Mod(IgnemAdFerrum.MODID)
public class IgnemAdFerrum {
    public static final String MODID = "iaf";
    private static final String MAGICUTILS_COMMAND_REGISTRY = "MagicUtils";
    private static final LevelResource SERVER_CONFIG = new LevelResource("serverconfig");
    public static final ResourceKey<Level> TERRUMBRA_LEVEL = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "terrumbra"));
    public static final ResourceKey<Level> LEGACY_TERRUMBRA_LEVEL = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "terrubra"));
    public static final ResourceKey<LevelStem> TERRUMBRA_STEM = ResourceKey.create(
            Registries.LEVEL_STEM, Identifier.fromNamespaceAndPath(MODID, "terrumbra"));

    public static boolean isTerrumbra(ResourceKey<Level> dimension) {
        return TERRUMBRA_LEVEL.equals(dimension) || LEGACY_TERRUMBRA_LEVEL.equals(dimension);
    }

    public static ServerLevel terrumbra(MinecraftServer server) {
        ServerLevel level = server.getLevel(TERRUMBRA_LEVEL);
        return level != null ? level : server.getLevel(LEGACY_TERRUMBRA_LEVEL);
    }
    public static Logger LOGGER;

    public IgnemAdFerrum(@Nonnull IEventBus modEventBus, @Nonnull ModContainer modContainer) {
        NeoForgeBootstrap.RuntimeResult bootstrap = NeoForgeBootstrap
                .forMod(MODID, ServerLifecycleHooks::getCurrentServer)
                .language("en")
                .enableDiagnostics()
                .buildRuntime();

        bootstrap.runtime();
        LOGGER = bootstrap.logger();
        LOGGER.info("MagicUtils runtime initialised for Ignem Ad Ferrum");

        ModConfigs.init(bootstrap.configManager(), bootstrap.platform());
        ModConfigs.getStartupWarnings().forEach(w -> LOGGER.warn("[IAF config] " + w));

        BlockFactories.register("iaf:masonry", (entry, properties) -> new MasonryBlock(properties));
        BlockFactories.register("iaf:leaded_glass_pane", (entry, properties) -> new net.picklejar.ignemadferrum.furniture.LeadedPaneBlock(properties));
        BlockFactories.register("iaf:casement", (entry, properties) -> new net.picklejar.ignemadferrum.furniture.CasementBlock(properties));
        BlockFactories.register("iaf:column", (entry, properties) -> new RotatedPillarBlock(properties));
        BlockFactories.register("iaf:straw_litter", (entry, properties) -> new StrawLitterBlock(properties));
        BlockFactories.register("iaf:ground_litter", (entry, properties) -> new GroundLitterBlock(properties));
        BlockFactories.register("iaf:hanging_strands", (entry, properties) -> new HangingMossBlock(loose(properties)));
        BlockFactories.register("iaf:creeper", (entry, properties) -> new MultifaceBlock(loose(properties).replaceable()));
        BlockFactories.register("iaf:thicket", (entry, properties) -> new ThicketBlock(leafy(properties)));
        BlockFactories.register("iaf:berry_bush", (entry, properties) -> new BerryThicketBlock(leafy(properties), false));
        BlockFactories.register("iaf:thorny_berry_bush", (entry, properties) -> new BerryThicketBlock(leafy(properties), true));
        BlockFactories.register("iaf:creeping_berries", (entry, properties) -> new WildBerryBlock(loose(properties).randomTicks(), 7));
        BlockFactories.register("iaf:dead_grass", (entry, properties) -> new BushBlock(loose(properties).replaceable().instabreak()
                .sound(SoundType.GRASS).mapColor(MapColor.PLANT).offsetType(BlockBehaviour.OffsetType.XYZ).ignitedByLava()));
        BlockFactories.register("iaf:marsh_plant", (entry, properties) -> new MarshPlantBlock(properties));
        GroundLitterBlock.register(modEventBus);
        net.picklejar.ignemadferrum.furniture.LongBanners.register(modEventBus);
        ModCatalogContent.register(modEventBus);
        AddonMetals.register(modEventBus);
        ModCatalogContent.registerWorldgen(modEventBus);
        modEventBus.addListener(TerrumbraWorldgenRegistration::register);
        modEventBus.addListener(SettlementRegistration::register);
        modEventBus.addListener(SettlementRegistration::registries);
        ModCreativeModeTabs.register(modEventBus);
        modEventBus.addListener(ModCatalogContent::populateCreativeTabs);

        modEventBus.register(new PackRegistrat());
        ServerState.register();
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerAboutToStartEvent event) -> {
            ModConfigs.openWorld(event.getServer().getWorldPath(SERVER_CONFIG).toAbsolutePath().normalize())
                    .forEach(w -> LOGGER.warn("[IAF config] " + w));
            applySettings();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerStoppedEvent event) -> {
            ModConfigs.closeWorld();
            applySettings();
        });

        MapExploration.register(modEventBus);
        KnownSettlements.register(modEventBus);
        MapScrollItem.register(modEventBus);
        LoreBookItem.register(modEventBus);
        net.picklejar.ignemadferrum.guide.InfoBookItem.register();

        PlayerEquipment.register(modEventBus);
        EquipmentItems.register(modEventBus);
        IafInventoryMenu.register(modEventBus);
        BlockBreaking.register();
        TimedCrafting.register();

        BandageItem.register(modEventBus);
        FencingManualItem.register(modEventBus);
        WornSync.register();
        Soiling.register();
        TerrumbraWolves.register();
        net.picklejar.ignemadferrum.commands.IafPermissions.register();
        TooHeavyTho.register(modEventBus);
        net.picklejar.ignemadferrum.equipment.Patching.register(modEventBus);
        net.picklejar.ignemadferrum.item.BrokenStone.register(modEventBus);
        net.picklejar.ignemadferrum.smithing.QuickTool.register(modEventBus);
        Layering.register();
        ModEntities.register(modEventBus);
        Combat.register(modEventBus);
        Guide.register(modEventBus);
        net.picklejar.ignemadferrum.knowledge.Knowledge.register(modEventBus);
        TormozokVidMamy.register(modEventBus);
        Smithing.register(modEventBus);
        net.picklejar.ignemadferrum.furniture.Furniture.register(modEventBus);
        net.picklejar.ignemadferrum.wood.Woodwork.register(modEventBus);
        net.picklejar.ignemadferrum.fire.Hearths.registerFactories();
        net.picklejar.ignemadferrum.fire.Hearths.register(modEventBus);
        VanillaGearRemoval.register(modEventBus);

        ModCatalogContent.registerRuntimeData(NeoForge.EVENT_BUS);

        NeoForge.EVENT_BUS.register(new InteractionTimer());

        NeoForge.EVENT_BUS.register(new BlockAdapter());
        NeoForge.EVENT_BUS.register(new EntityAdapter());
        NeoForge.EVENT_BUS.register(new MountMountHandler());

        NeoForge.EVENT_BUS.register(new InteractionCommands());
        NeoForge.EVENT_BUS.register(new MapCommands());
        NeoForge.EVENT_BUS.register(new SettlementCommands());

        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,
                (RegisterCommandsEvent event) -> ensureMagicUtilsCommandRegistry(event));

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            var player = (ServerPlayer) event.getEntity();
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
            MapDescriptor config = TerrumbraMapRuntime.descriptor(level.getServer());
            Identifier mapId = Identifier.tryParse(config.map());
            if (mapId == null) {
                throw new IllegalArgumentException("Invalid Terrumbra map identifier: " + config.map());
            }
            var resource = resourceManager.getResource(mapId)
                    .orElseThrow(() -> new IOException("Map resource not found: " + mapId));
            BufferedImage image;
            try (InputStream input = resource.open()) {
                image = ImageIO.read(input);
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

    private static TimerModulesS2C modules() {
        var timing = ModConfigs.getTiming();
        return new TimerModulesS2C(timing.isEnabled() && timing.isBreakingEnabled(),
                timing.isEnabled() && timing.isCraftingEnabled(), timing.getBreakingMultiplier(), timing.getCraftingMultiplier(), timing.isBreakingBareHandHurts(), timing.getBreakMinPartial());
    }

    private static ConfigSyncS2C buildConfigPacket() {
        var timing = ModConfigs.getTiming();
        var resolver = TimerResolver.instance();

        Map<String, Double> classMults = new HashMap<>();
        for (Map.Entry<String, Double> entry : resolver.getClassMultipliers().entrySet()) {
            if (entry.getValue() != 1.0) {
                classMults.put(entry.getKey(), entry.getValue());
            }
        }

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
                targetMults,
                timing.getTimedItems());
    }

    public static void applySettings() {
        var gameplay = ModConfigs.getGameplay();
        TooHeavyTho.preset = TooHeavyTho.Preset.of(gameplay.getInventory());
        Features.apply(gameplay.getFeatures() == null ? Map.of() : gameplay.getFeatures());
        Hearths.capacity = gameplay.getHearthCapacity();
        var resolver = TimerResolver.instance();
        resolver.setGlobalMultiplier(ModConfigs.getTiming().getGlobalMultiplier());
        resolver.setTimedItems(ModConfigs.getTiming().getTimedItems());
        if (ModConfigs.getTiming().getTimerMultipliers() != null) {
            ModConfigs.getTiming().getTimerMultipliers().forEach(resolver::setClassMultiplier);
        }
    }

    public static void showDefaults() {
        applySettings();
        ConfigSyncS2C packet = buildConfigPacket();
        InteractionProgressRenderer.syncConfig(packet.enabled(), packet.holdToUse(), packet.skipInCreative(),
                packet.globalMultiplier(), packet.classMultipliers(), packet.targetMultipliers());
        modules().show();
    }

    public static void storeGameplay() {
        var gameplay = ModConfigs.getGameplay();
        gameplay.setInventory(TooHeavyTho.preset.name().toLowerCase());
        gameplay.setFeatures(new LinkedHashMap<>(Features.snapshot()));
    }

    public static void applyGameplayChange(MinecraftServer server) {
        storeGameplay();
        ModConfigs.saveGameplay();
        server.execute(() -> server.getPlayerList().getPlayers().forEach(IgnemAdFerrum::sendConfigSyncToPlayer));
    }

    public static void applyTimingChange(MinecraftServer server) {
        ModConfigs.saveTiming();
        TimerResolver.instance()
                .setGlobalMultiplier(ModConfigs.getTiming().getGlobalMultiplier());
        server.execute(() -> server.getPlayerList().getPlayers().forEach(IgnemAdFerrum::sendConfigSyncToPlayer));
    }

    private static void sendConfigSyncToPlayer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new InventoryPresetS2C(
                TooHeavyTho.preset.name(), Features.snapshot(), Hearths.capacity));
        ConfigSyncS2C packet = buildConfigPacket();
        PacketDistributor.sendToPlayer(player, packet);
        PacketDistributor.sendToPlayer(player, modules());
        Guide.update(player);
        LoggerFactory.getLogger(IgnemAdFerrum.class).info(
                "[Interaction] Sent ConfigSyncS2C to {} (enabled={}, globalMultiplier={})",
                player.getScoreboardName(), packet.enabled(), packet.globalMultiplier());
    }

    public static void sendConfigSyncToAll() {
        ConfigSyncS2C packet = buildConfigPacket();
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.getPlayerList().getPlayers().forEach(player -> {
                PacketDistributor.sendToPlayer(player, packet);
                PacketDistributor.sendToPlayer(player, modules());
                LoggerFactory.getLogger(IgnemAdFerrum.class).info(
                        "[Interaction] Sent ConfigSyncS2C to {} (enabled={}, globalMultiplier={})",
                        player.getScoreboardName(), packet.enabled(), packet.globalMultiplier());
            });
        }
    }

    private static BlockBehaviour.Properties leafy(BlockBehaviour.Properties properties) {
        return properties.noOcclusion().randomTicks().mapColor(MapColor.PLANT).sound(SoundType.GRASS).ignitedByLava()
                .pushReaction(PushReaction.DESTROY).isValidSpawn((state, level, pos, type) -> type == EntityType.OCELOT || type == EntityType.PARROT)
                .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
                .isRedstoneConductor((state, level, pos) -> false);
    }

    private static BlockBehaviour.Properties loose(BlockBehaviour.Properties properties) {
        return properties.noCollision().noOcclusion().pushReaction(PushReaction.DESTROY);
    }
}
