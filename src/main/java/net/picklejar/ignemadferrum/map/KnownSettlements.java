package net.picklejar.ignemadferrum.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.SettlementsS2C;
import net.picklejar.ignemadferrum.worldgen.settlement.Settlements;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class KnownSettlements {
    private static final int INTERVAL_TICKS = 40;
    private static final int BATCH = 24;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<Known>> KNOWN = ATTACHMENT_TYPES.register("known_settlements",
            () -> AttachmentType.builder(Known::new).serialize(Known.CODEC).copyOnDeath().build());

    private static final Set<UUID> LOOKING = ServerState.perServer(new HashSet<>());
    private static volatile Thread survey;

    private KnownSettlements() {
    }

    public record Place(Identifier id, int x, int z, Optional<Component> name) {
        private static final Codec<Place> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("id").forGetter(Place::id),
                Codec.INT.fieldOf("x").forGetter(Place::x),
                Codec.INT.fieldOf("z").forGetter(Place::z),
                ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(Place::name)
        ).apply(instance, Place::new));

        private static Place of(Settlements settlements, Settlements.Site site) {
            return new Place(site.name(), site.centre().getX(), site.centre().getZ(), settlements.title(site));
        }

        private boolean same(Place other) {
            return id.equals(other.id) && x == other.x && z == other.z;
        }
    }

    public record Road(int[] line) {
        private static final Codec<Road> CODEC = Codec.INT_STREAM.xmap(stream -> new Road(stream.toArray()),
                road -> Arrays.stream(road.line()));

        @Override
        public boolean equals(Object other) {
            return other instanceof Road road && Arrays.equals(line, road.line);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(line);
        }
    }

    static final class Known {
        static final MapCodec<Known> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Place.CODEC.listOf().fieldOf("places").forGetter(known -> List.copyOf(known.places)),
                Road.CODEC.listOf().fieldOf("roads").forGetter(known -> List.copyOf(known.roads))
        ).apply(instance, (places, roads) -> {
            Known known = new Known();
            known.places.addAll(places);
            known.roads.addAll(roads);
            return known;
        }));

        final Set<Place> places = new LinkedHashSet<>();
        final Set<Road> roads = new LinkedHashSet<>();
    }

    private record Sight(List<Place> visited, List<Settlements.Road> between, List<Settlements.Road> around) {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(KnownSettlements::onPlayerTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Known known = player.getData(KNOWN.get());
                PacketDistributor.sendToPlayer(player, new SettlementsS2C(false, true, List.copyOf(known.places),
                        List.copyOf(known.roads)));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                LOOKING.remove(event.getEntity().getUUID()));
        ServerState.onStop(() -> {
            Thread running = survey;
            if (running != null) {
                running.interrupt();
            }
        });
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL_TICKS != 0
                || !IgnemAdFerrum.isTerrumbra(player.level().dimension()) || LOOKING.contains(player.getUUID())) {
            return;
        }
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        UUID id = player.getUUID();
        int x = player.getBlockX();
        int z = player.getBlockZ();
        int view = server.getPlayerList().getViewDistance() * 16;
        Set<Place> places = Set.copyOf(player.getData(KNOWN.get()).places);
        LOOKING.add(id);
        CompletableFuture.supplyAsync(() -> look(Settlements.of(level), x, z, view, places), Util.backgroundExecutor())
                .whenCompleteAsync((sight, failure) -> {
                    LOOKING.remove(id);
                    ServerPlayer now = server.getPlayerList().getPlayer(id);
                    if (failure != null) {
                        IgnemAdFerrum.LOGGER.warn("Couldnt look for settlements around a player", failure);
                    }
                    if (now != null && sight != null && now.level() == level) {
                        learn(now, sight);
                    }
                }, server);
    }

    private static Sight look(Settlements settlements, int x, int z, int view, Set<Place> places) {
        List<Settlements.Site> visited = settlements.visited(x, z);
        List<Settlements.Road> between = new ArrayList<>();
        for (Settlements.Site site : visited) {
            for (Settlements.Road road : settlements.roads(site)) {
                Settlements.Site other = road.from().equals(site) ? road.to() : road.from();
                if (visited.contains(other) || places.contains(Place.of(settlements, other))) {
                    between.add(road);
                }
            }
        }
        return new Sight(visited.stream().map(site -> Place.of(settlements, site)).toList(), between, settlements.roadsIn(x - view, z - view, x + view, z + view));
    }

    private static void learn(ServerPlayer player, Sight sight) {
        Known known = player.getData(KNOWN.get());
        List<Place> places = new ArrayList<>();
        List<Road> roads = new ArrayList<>();
        for (Place place : sight.visited()) {
            known.places.removeIf(old -> old.same(place) && !old.equals(place));
            if (known.places.add(place)) {
                places.add(place);
            }
        }
        List<Settlements.Road> seen = new ArrayList<>(sight.between());
        for (Settlements.Road road : sight.around()) {
            if (road.crosses(chunk -> player.getChunkTrackingView().contains(chunk)
                    && player.level().getChunkSource().getChunkNow(chunk.x(), chunk.z()) != null)) {
                seen.add(road);
            }
        }
        for (Settlements.Road road : seen) {
            Road line = new Road(road.line());
            if (known.roads.add(line)) {
                roads.add(line);
            }
        }
        if (!places.isEmpty() || !roads.isEmpty()) {
            player.setData(KNOWN.get(), known);
            PacketDistributor.sendToPlayer(player, new SettlementsS2C(false, false, places, roads));
        }
    }

    public static boolean survey(ServerPlayer player, ServerLevel level, Consumer<int[]> done) {
        if (survey != null) {
            return false;
        }
        MinecraftServer server = level.getServer();
        UUID id = player.getUUID();
        Settlements settlements = Settlements.of(level);
        Thread thread = new Thread(() -> {
            try {
                List<Settlements.Site> sites = settlements.all();
                send(server, id, true, List.of(), List.of());
                for (int from = 0; from < sites.size(); from += BATCH) {
                    send(server, id, false, sites.subList(from, Math.min(sites.size(), from + BATCH)).stream()
                            .map(site -> Place.of(settlements, site)).toList(), List.of());
                }
                List<Road> batch = new ArrayList<>();
                int count = 0;
                for (Settlements.Site site : sites) {
                    if (Thread.interrupted() || server.getPlayerList().getPlayer(id) == null) {
                        return;
                    }
                    for (Settlements.Road road : settlements.roads(site)) {
                        if (road.from().equals(site)) {
                            batch.add(new Road(road.line()));
                            count++;
                        }
                    }
                    if (batch.size() >= BATCH) {
                        send(server, id, false, List.of(), List.copyOf(batch));
                        batch.clear();
                    }
                }
                send(server, id, false, List.of(), List.copyOf(batch));
                int[] totals = {sites.size(), count};
                server.execute(() -> done.accept(totals));
            } catch (RuntimeException exception) {
                IgnemAdFerrum.LOGGER.warn("Couldnt survey the settlements", exception);
            } finally {
                survey = null;
            }
        }, "IAF settlement survey");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        survey = thread;
        thread.start();
        return true;
    }

    public static void conceal(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new SettlementsS2C(true, true, List.of(), List.of()));
    }

    private static void send(MinecraftServer server, UUID id, boolean reset, List<Place> places, List<Road> roads) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                PacketDistributor.sendToPlayer(player, new SettlementsS2C(true, reset, places, roads));
            }
        });
    }
}
