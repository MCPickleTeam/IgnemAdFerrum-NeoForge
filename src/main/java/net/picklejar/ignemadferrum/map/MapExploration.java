package net.picklejar.ignemadferrum.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.MapExploredS2C;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapData;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapRuntime;

/**
 * Fog of war of the world map: each player uncovers the map cells around the places they have walked in Terrumbra.
 * A cell is {@link MapCells#CELL_PIXELS} map pixels square; walking uncovers a disc of {@link MapCells#REVEAL_RADIUS_CELLS} cells.
 * The cells are kept with the player (and survive death) and sent to their client: all of them on login or on
 * entering Terrumbra, only the new ones while they walk.
 */
public final class MapExploration {
    private static final int UPDATE_INTERVAL_TICKS = 10;
    private static final Identifier DESCRIPTOR_ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "maps/terral_map");

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    public static final Supplier<AttachmentType<Explored>> EXPLORED = ATTACHMENT_TYPES.register("map_exploration",
            () -> AttachmentType.builder(Explored::new).serialize(Explored.CODEC).copyOnDeath().build());

    private static final Map<UUID, Integer> lastCell = ServerState.perServer(new HashMap<>());
    private static MapDescriptor descriptor;
    private static boolean descriptorFailed;

    private MapExploration() {
    }

    // the cells a player has uncovered (MapCells.key values) and the packs charted from map scrolls
    public static final class Explored {
        static final MapCodec<Explored> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.INT_STREAM.fieldOf("cells").forGetter(explored -> Arrays.stream(explored.cells.toIntArray())),
                Codec.STRING.listOf().optionalFieldOf("charted", List.of())
                        .forGetter(explored -> new ArrayList<>(explored.charted)),
                Codec.STRING.listOf().optionalFieldOf("discovered", List.of())
                        .forGetter(explored -> new ArrayList<>(explored.discovered))
        ).apply(instance, (cells, charted, discovered) -> {
            Explored explored = new Explored();
            cells.forEach(explored.cells::add);
            explored.charted.addAll(charted);
            explored.discovered.addAll(discovered);
            return explored;
        }));

        final IntOpenHashSet cells = new IntOpenHashSet();
        final Set<String> charted = new LinkedHashSet<>();
        // territories (packs) the player has set foot in, in the order found
        final Set<String> discovered = new LinkedHashSet<>();
    }

    // charts a pack from a map scroll; false if the player had it charted already
    public static boolean chart(ServerPlayer player, String pack) {
        Explored explored = player.getData(EXPLORED.get());
        if (!explored.charted.add(pack)) {
            return false;
        }
        player.setData(EXPLORED.get(), explored);
        PacketDistributor.sendToPlayer(player, new MapExploredS2C(false, new int[0], new String[] {pack}, new String[0]));
        return true;
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(MapExploration::onPlayerTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> sendAll(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> sendAll(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> sendAll(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                lastCell.remove(event.getEntity().getUUID()));
        ServerState.onStop(() -> {
            descriptor = null;
            descriptorFailed = false;
        });
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % UPDATE_INTERVAL_TICKS != 0
                || !IgnemAdFerrum.isTerrumbra(player.level().dimension())) {
            return;
        }
        MapDescriptor map = descriptor(player.level().getServer());
        if (map == null) {
            return;
        }
        int cellSize = map.blocksPerPixel() * MapCells.CELL_PIXELS;
        int cellX = Math.floorDiv(player.getBlockX() - map.originX(), cellSize);
        int cellZ = Math.floorDiv(player.getBlockZ() - map.originZ(), cellSize);
        if (cellX < 0 || cellZ < 0 || cellX > 0xFFFF || cellZ > 0x7FFF) {
            return;
        }
        int here = MapCells.key(cellX, cellZ);
        Integer last = lastCell.put(player.getUUID(), here);
        if (last != null && last == here) {
            return;
        }
        Explored explored = player.getData(EXPLORED.get());
        IntArrayList added = new IntArrayList();
        int r = MapCells.REVEAL_RADIUS_CELLS;
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                int x = cellX + dx;
                int z = cellZ + dz;
                if (dx * dx + dz * dz > r * r + 1 || x < 0 || z < 0 || x > 0xFFFF || z > 0x7FFF) {
                    continue;
                }
                int key = MapCells.key(x, z);
                if (explored.cells.add(key)) {
                    added.add(key);
                }
            }
        }
        String found = discover(player, explored);
        if (!added.isEmpty() || found != null) {
            player.setData(EXPLORED.get(), explored);
            PacketDistributor.sendToPlayer(player, new MapExploredS2C(false, added.toIntArray(), new String[0],
                    found == null ? new String[0] : new String[] {found}));
        }
    }

    // the territory (pack) under the player, if they are there for the first time; null otherwise
    private static String discover(ServerPlayer player, Explored explored) {
        try {
            TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
            TerrumbraMapData.MapLocation location = runtime.map().locationAt(player.getBlockX(), player.getBlockZ(),
                    runtime.seed());
            if (location.hasBiomePack() && location.inBounds() && explored.discovered.add(location.name())) {
                return location.name();
            }
        } catch (RuntimeException ignored) {
            // no map data yet
        }
        return null;
    }

    private static void sendAll(Player entity) {
        if (entity instanceof ServerPlayer player) {
            lastCell.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player,
                    new MapExploredS2C(true, player.getData(EXPLORED.get()).cells.toIntArray(),
                    player.getData(EXPLORED.get()).charted.toArray(new String[0]),
                    player.getData(EXPLORED.get()).discovered.toArray(new String[0])));
        }
    }

    private static MapDescriptor descriptor(MinecraftServer server) {
        if (descriptor == null && !descriptorFailed) {
            try {
                descriptor = MapDescriptorLoader.load(server.getResourceManager(), DESCRIPTOR_ID);
            } catch (IOException | RuntimeException exception) {
                descriptorFailed = true;
                IgnemAdFerrum.LOGGER.warn("Map exploration is off: " + exception.getMessage());
            }
        }
        return descriptor;
    }
}
