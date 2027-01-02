package net.picklejar.epos;

import java.nio.file.Path;
import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import dev.ua.theroer.magicutils.Logger;
import dev.ua.theroer.magicutils.bootstrap.NeoForgeBootstrap;
import dev.ua.theroer.magicutils.commands.CommandRegistry;
import dev.ua.theroer.magicutils.diagnostics.DiagnosticsCommandSupport;
import dev.ua.theroer.magicutils.logger.LoggerCore;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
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
import net.picklejar.epos.client.InteractionProgressRenderer;
import net.picklejar.epos.combat.BandageItem;
import net.picklejar.epos.combat.Combat;
import net.picklejar.epos.combat.FencingManualItem;
import net.picklejar.epos.combat.VanillaGearRemoval;
import net.picklejar.epos.commands.InteractionCommands;
import net.picklejar.epos.commands.MapCommands;
import net.picklejar.epos.commands.SettlementCommands;
import net.picklejar.epos.debug.DebugCheck;
import net.picklejar.epos.debug.DebugCommands;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.common.map.MapDescriptor;
import net.picklejar.epos.common.map.MapProjection;
import net.picklejar.epos.entity.ModEntities;
import net.picklejar.epos.equipment.EquipmentItems;
import net.picklejar.epos.equipment.EposInventoryMenu;
import net.picklejar.epos.equipment.Layering;
import net.picklejar.epos.equipment.PlayerEquipment;
import net.picklejar.epos.equipment.Soiling;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.equipment.TormozokVidMamy;
import net.picklejar.epos.equipment.WornSync;
import net.picklejar.epos.fire.Hearths;
import net.picklejar.epos.furniture.MasonryBlock;
import net.picklejar.epos.furniture.StrawLitterBlock;
import net.picklejar.epos.guide.Guide;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.item.ModCreativeModeTabs;
import net.picklejar.epos.map.KnownSettlements;
import net.picklejar.epos.map.MapMarks;
import net.picklejar.epos.map.LoreBookItem;
import net.picklejar.epos.map.MapExploration;
import net.picklejar.epos.map.MapScrollItem;
import net.picklejar.epos.network.ConfigSyncS2C;
import net.picklejar.epos.network.InventoryPresetS2C;
import net.picklejar.epos.network.PackRegistrat;
import net.picklejar.epos.network.TimerModulesS2C;
import net.picklejar.epos.registry.ModCatalogContent;
import net.picklejar.epos.settings.Features;
import net.picklejar.epos.smithing.AddonMetals;
import net.picklejar.epos.smithing.Smithing;
import net.picklejar.epos.timing.InteractionTimer;
import net.picklejar.epos.timing.MountMountHandler;
import net.picklejar.epos.timing.adapter.BlockAdapter;
import net.picklejar.epos.timing.adapter.EntityAdapter;
import net.picklejar.epos.timing.breaking.BlockBreaking;
import net.picklejar.epos.timing.crafting.TimedCrafting;
import net.picklejar.epos.timing.model.TimerResolver;
import net.picklejar.epos.worldgen.GroundLitterBlock;
import net.picklejar.epos.worldgen.MarshPlantBlock;
import net.picklejar.epos.worldgen.TerrumbraMapRuntime;
import net.picklejar.epos.worldgen.TerrumbraWolves;
import net.picklejar.epos.worldgen.TerrumbraWorldgenRegistration;
import net.picklejar.epos.worldgen.BerryThicketBlock;
import net.picklejar.epos.worldgen.ThicketBlock;
import net.picklejar.epos.worldgen.WildBerryBlock;
import net.picklejar.epos.worldgen.settlement.SettlementRegistration;
import org.slf4j.LoggerFactory;
import net.picklejar.epos.worldgen.MappedLand;

@Mod(Epos.MODID)
public class Epos {
    public static final String MODID = "epos";
    private static final String MAGICUTILS_COMMAND_REGISTRY = "MagicUtils";
    public static final LevelResource SERVER_CONFIG = new LevelResource("serverconfig");
    public static final ResourceKey<LevelStem> TERRUMBRA_STEM = ResourceKey.create(
            Registries.LEVEL_STEM, Identifier.fromNamespaceAndPath(MODID, "terrumbra"));

    public static Logger LOGGER;

    public Epos(@Nonnull IEventBus modEventBus, @Nonnull ModContainer modContainer) {
        NeoForgeBootstrap.RuntimeResult bootstrap = NeoForgeBootstrap
                .forMod(MODID, ServerLifecycleHooks::getCurrentServer)
                .language("en")
                .enableDiagnostics()
                .buildRuntime();

        bootstrap.runtime();
        LOGGER = bootstrap.logger();
        LOGGER.info("MagicUtils runtime initialised for Epos");

        ModConfigs.init(bootstrap.configManager(), bootstrap.platform());
        ModConfigs.getStartupWarnings().forEach(w -> LOGGER.warn("[Epos config] " + w));

        BlockFactories.register("epos:masonry", (entry, properties) -> new MasonryBlock(properties));
        BlockFactories.register("epos:leaded_glass_pane", (entry, properties) -> new net.picklejar.epos.furniture.LeadedPaneBlock(properties));
        BlockFactories.register("epos:casement", (entry, properties) -> new net.picklejar.epos.furniture.CasementBlock(properties));
        BlockFactories.register("epos:column", (entry, properties) -> new RotatedPillarBlock(properties));
        BlockFactories.register("epos:straw_litter", (entry, properties) -> new StrawLitterBlock(properties));
        BlockFactories.register("epos:ground_litter", (entry, properties) -> new GroundLitterBlock(properties));
        BlockFactories.register("epos:hanging_strands", (entry, properties) -> new HangingMossBlock(loose(properties)));
        BlockFactories.register("epos:creeper", (entry, properties) -> new MultifaceBlock(loose(properties).replaceable()));
        BlockFactories.register("epos:thicket", (entry, properties) -> new ThicketBlock(leafy(properties)));
        BlockFactories.register("epos:berry_bush", (entry, properties) -> new BerryThicketBlock(leafy(properties), false));
        BlockFactories.register("epos:thorny_berry_bush", (entry, properties) -> new BerryThicketBlock(leafy(properties), true));
        BlockFactories.register("epos:creeping_berries", (entry, properties) -> new WildBerryBlock(loose(properties).randomTicks(), 7));
        BlockFactories.register("epos:dead_grass", (entry, properties) -> new BushBlock(loose(properties).replaceable().instabreak()
                .sound(SoundType.GRASS).mapColor(MapColor.PLANT).offsetType(BlockBehaviour.OffsetType.XYZ).ignitedByLava()));
        BlockFactories.register("epos:marsh_plant", (entry, properties) -> new MarshPlantBlock(properties));
        net.picklejar.epos.worldgen.GrainBlock.register();
        GroundLitterBlock.register(modEventBus);
        net.picklejar.epos.furniture.LongBanners.register(modEventBus);
        net.picklejar.epos.furniture.LyingItems.register(modEventBus);
        ModCatalogContent.register(modEventBus);
        AddonMetals.register(modEventBus);
        ModCatalogContent.registerWorldgen(modEventBus);
        modEventBus.addListener(TerrumbraWorldgenRegistration::register);
        modEventBus.addListener(SettlementRegistration::register);
        modEventBus.addListener(SettlementRegistration::registries);
        modEventBus.addListener(DebugCheck::registries);
        modEventBus.addListener(net.picklejar.epos.faction.Faction::registries);
        net.picklejar.epos.faction.Reputation.register(modEventBus);
        net.picklejar.epos.trade.Coin.register(modEventBus);
        net.picklejar.epos.talk.Talks.register(modEventBus);
        net.picklejar.epos.entity.Downed.register(modEventBus);
        net.picklejar.epos.entity.Search.register();
        net.picklejar.epos.entity.SearchMenu.register(modEventBus);
        net.picklejar.epos.entity.Quarrel.register();
        net.picklejar.epos.entity.Theft.register(modEventBus);
        net.picklejar.epos.entity.Surrender.register();
        net.picklejar.epos.item.PickUp.register();
        net.picklejar.epos.entity.Captivity.register(modEventBus);
        net.picklejar.epos.entity.Justice.places(modEventBus);
        ModCreativeModeTabs.register(modEventBus);
        modEventBus.addListener(ModCatalogContent::populateCreativeTabs);
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(ModCatalogContent::setFlammable));

        modEventBus.register(new PackRegistrat());
        ServerState.register();
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerAboutToStartEvent event) -> {
            Path configs = event.getServer().getWorldPath(SERVER_CONFIG).toAbsolutePath().normalize();
            ModConfigs.openWorld(event.getServer().getWorldPath(SERVER_CONFIG).toAbsolutePath().normalize(),
                            MappedLand.of(event.getServer()).isPresent())
                    .forEach(w -> LOGGER.warn("[Epos config] " + w));
            applySettings();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerStoppedEvent event) -> {
            ModConfigs.closeWorld();
            applySettings();
        });

        MapExploration.register(modEventBus);
        KnownSettlements.register(modEventBus);
        net.picklejar.epos.map.KnownDeposits.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.worldgen.settlement.RoadBook::onLoad);
        MapMarks.register(modEventBus);
        MapScrollItem.register(modEventBus);
        LoreBookItem.register(modEventBus);
        net.picklejar.epos.guide.InfoBookItem.register();

        PlayerEquipment.register(modEventBus);
        EquipmentItems.register(modEventBus);
        EposInventoryMenu.register(modEventBus);
        BlockBreaking.register();
        TimedCrafting.register();

        BandageItem.register(modEventBus);
        FencingManualItem.register(modEventBus);
        WornSync.register();
        net.picklejar.epos.equipment.Carried.register();
        net.picklejar.epos.equipment.Sheathing.register();
        net.picklejar.epos.smithing.Stringing.register();
        net.picklejar.epos.equipment.RightHand.register();
        Soiling.register();
        TerrumbraWolves.register();
        net.picklejar.epos.commands.EposPermissions.register();
        TooHeavyTho.register(modEventBus);
        net.picklejar.epos.equipment.Patching.register(modEventBus);
        net.picklejar.epos.equipment.Looks.register(modEventBus);
        net.picklejar.epos.item.BrokenStone.register(modEventBus);
        net.picklejar.epos.smithing.QuickTool.register(modEventBus);
        net.picklejar.epos.craft.SimpleCraft.register(modEventBus);
        Layering.register();
        ModEntities.register(modEventBus);
        net.picklejar.epos.entity.behavior.Acts.register(modEventBus);
        net.picklejar.epos.entity.RoadBand.register(modEventBus);
        Combat.register(modEventBus);
        Guide.register(modEventBus);
        net.picklejar.epos.knowledge.Knowledge.register(modEventBus);
        TormozokVidMamy.register(modEventBus);
        Smithing.register(modEventBus);
        net.picklejar.epos.furniture.Furniture.register(modEventBus);
        net.picklejar.epos.wood.Woodwork.register(modEventBus);
        net.picklejar.epos.craft.FrameWork.register(modEventBus);
        net.picklejar.epos.vat.Vats.register(modEventBus);
        net.picklejar.epos.item.Carrying.register();
        net.picklejar.epos.movement.Wading.register(modEventBus);
        net.picklejar.epos.fire.Hearths.registerFactories();
        net.picklejar.epos.fire.Hearths.register(modEventBus);
        VanillaGearRemoval.register(modEventBus);

        ModCatalogContent.registerRuntimeData(NeoForge.EVENT_BUS);

        NeoForge.EVENT_BUS.register(new InteractionTimer());

        NeoForge.EVENT_BUS.register(new BlockAdapter());
        NeoForge.EVENT_BUS.register(new EntityAdapter());
        NeoForge.EVENT_BUS.register(new MountMountHandler());

        NeoForge.EVENT_BUS.register(new InteractionCommands());
        NeoForge.EVENT_BUS.register(new MapCommands());
        NeoForge.EVENT_BUS.register(new net.picklejar.epos.commands.ReputationCommands());
        NeoForge.EVENT_BUS.register(new SettlementCommands());
        NeoForge.EVENT_BUS.register(new net.picklejar.epos.commands.OreCommands());
        NeoForge.EVENT_BUS.addListener(DebugCommands::register);

        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,
                (RegisterCommandsEvent event) -> ensureMagicUtilsCommandRegistry(event));

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            var player = (ServerPlayer) event.getEntity();
            sendConfigSyncToPlayer(player);
        });

        NeoForge.EVENT_BUS.addListener(Epos::onCreateSpawnPosition);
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
                || !Level.OVERWORLD.equals(level.dimension())) {
            return;
        }
        MappedLand land = MappedLand.of(level.getServer()).orElse(null);
        if (land == null) {
            return;
        }

        BlockPos position = findTerrumbraSpawn(level);
        event.getSettings().setSpawn(LevelData.RespawnData.of(land.dimension(), position, 0.0F, 0.0F));
        event.setCanceled(true);
        LOGGER.info("Set Epos Terrumbra spawn from map descriptor to " + position);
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
            int width;
            int height;
            try (InputStream input = resource.open(); ImageInputStream image = ImageIO.createImageInputStream(input)) {
                Iterator<ImageReader> readers = ImageIO.getImageReaders(image);
                if (!readers.hasNext()) {
                    throw new IOException("Unable to decode map image: " + mapId);
                }
                ImageReader reader = readers.next();
                try {
                    reader.setInput(image);
                    width = reader.getWidth(0);
                    height = reader.getHeight(0);
                } finally {
                    reader.dispose();
                }
            }
            MapProjection projection = new MapProjection(
                    config.blocksPerPixel(), config.originX(), config.originZ(), width, height);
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
                timing.getTimedItems(),
                timing.getResultAt(),
                timing.getStrikeTicks());
    }

    public static void applySettings() {
        var gameplay = ModConfigs.getGameplay();
        TooHeavyTho.preset = TooHeavyTho.Preset.of(gameplay.getInventory());
        Features.apply(gameplay.getFeatures() == null ? Map.of() : gameplay.getFeatures());
        var resolver = TimerResolver.instance();
        resolver.setGlobalMultiplier(ModConfigs.getTiming().getGlobalMultiplier());
        resolver.setTimedItems(ModConfigs.getTiming().getTimedItems());
        resolver.setResultAt(ModConfigs.getTiming().getResultAt());
        if (ModConfigs.getTiming().getTimerMultipliers() != null) {
            ModConfigs.getTiming().getTimerMultipliers().forEach(resolver::setClassMultiplier);
        }
    }

    public static void showDefaults() {
        applySettings();
        ConfigSyncS2C packet = buildConfigPacket();
        InteractionProgressRenderer.syncConfig(packet.enabled(), packet.holdToUse(), packet.skipInCreative(),
                packet.globalMultiplier(), packet.classMultipliers(), packet.targetMultipliers(),
                packet.resultAt(), packet.strikeTicks());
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
        server.execute(() -> server.getPlayerList().getPlayers().forEach(Epos::sendConfigSyncToPlayer));
    }

    public static void applyTimingChange(MinecraftServer server) {
        ModConfigs.saveTiming();
        TimerResolver.instance()
                .setGlobalMultiplier(ModConfigs.getTiming().getGlobalMultiplier());
        server.execute(() -> server.getPlayerList().getPlayers().forEach(Epos::sendConfigSyncToPlayer));
    }

    private static void sendConfigSyncToPlayer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new InventoryPresetS2C(
                TooHeavyTho.preset.name(), Features.snapshot(), Hearths.fuels()));
        ConfigSyncS2C packet = buildConfigPacket();
        PacketDistributor.sendToPlayer(player, packet);
        PacketDistributor.sendToPlayer(player, modules());
        Guide.update(player);
        LoggerFactory.getLogger(Epos.class).info(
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
                LoggerFactory.getLogger(Epos.class).info(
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
