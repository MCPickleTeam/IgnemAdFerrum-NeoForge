package net.picklejar.ignemadferrum.smithing;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.StationS2C;

public final class Stations {
    private static final double STRAY = 1.0;
    private static final double BENCH_STAND = 0.9;
    private static final double ANVIL_STAND = 0.8;
    private static final double REACH_SLACK = 1.5;
    private static final double LOWEST_FLOOR = -0.5;
    private static final Map<UUID, Session> SESSIONS = ServerState.perServer(new ConcurrentHashMap<>());

    private static final int ARRIVAL_TICKS = 100;

    private record Session(ResourceKey<Level> dimension, BlockPos station, Vec3 spot, boolean placed, long since) {
    }

    private Stations() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                check(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                leave(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer seen && event.getEntity() instanceof ServerPlayer watcher) {
                Session session = SESSIONS.get(seen.getUUID());
                if (session != null) {
                    PacketDistributor.sendToPlayer(watcher, packet(seen, session, true, 0));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StopTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer seen && event.getEntity() instanceof ServerPlayer watcher) {
                Session session = SESSIONS.get(seen.getUUID());
                if (session != null) {
                    PacketDistributor.sendToPlayer(watcher, packet(seen, session, false, 0));
                }
            }
        });
    }

    private static StationS2C packet(ServerPlayer player, Session session, boolean at, int ticks) {
        return new StationS2C(player.getId(), session.station(), at, session.spot(), ticks);
    }

    public static boolean at(Player player, BlockPos station) {
        Session session = SESSIONS.get(player.getUUID());
        return session != null && session.placed() && session.station().equals(station) && session.dimension().equals(player.level().dimension());
    }

    public static boolean holds(Player player, BlockPos pos) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || !session.dimension().equals(player.level().dimension())) {
            return false;
        }
        BlockState state = player.level().getBlockState(pos);
        BlockPos main = state.getBlock() instanceof AssemblyBenchBlock && state.getValue(AssemblyBenchBlock.PART) == BedPart.FOOT
                ? pos.relative(state.getValue(AssemblyBenchBlock.FACING).getClockWise()) : pos;
        return session.station().equals(main);
    }

    public static boolean takenByOther(Player player, BlockPos station) {
        ResourceKey<Level> dimension = player.level().dimension();
        return SESSIONS.entrySet().stream().anyMatch(entry -> !entry.getKey().equals(player.getUUID())
                && entry.getValue().station().equals(station) && entry.getValue().dimension().equals(dimension));
    }

    public static boolean isStation(BlockState state) {
        return state.getBlock() instanceof AnvilBlock
                || state.getBlock() instanceof AssemblyBenchBlock && state.getValue(AssemblyBenchBlock.PART) == BedPart.HEAD;
    }

    public static Vec3 target(BlockState state, BlockPos station) {
        Vec3 top = Vec3.atBottomCenterOf(station).add(0, 1.0, 0);
        if (!(state.getBlock() instanceof AssemblyBenchBlock)) {
            return top;
        }
        Direction along = state.getValue(AssemblyBenchBlock.FACING).getCounterClockWise();
        return top.add(along.getStepX(), 0, along.getStepZ());
    }

    public static void enter(ServerPlayer player, BlockPos station) {
        Session waiting = SESSIONS.get(player.getUUID());
        if (waiting != null && waiting.station().equals(station) && waiting.dimension().equals(player.level().dimension())) {
            if (!waiting.placed()) {
                SESSIONS.put(player.getUUID(), new Session(waiting.dimension(), waiting.station(), waiting.spot(), true, waiting.since()));
                player.connection.teleport(new PositionMoveRotation(waiting.spot(), Vec3.ZERO, 0, 0), Relative.ROTATION);
            }
            return;
        }
        if (!player.isAlive() || player.isSpectator() || player.isSleeping()
                || !player.isWithinBlockInteractionRange(station, REACH_SLACK)) {
            return;
        }
        BlockState state = player.level().getBlockState(station);
        if (!isStation(state) || !Strikes.mayWork(player, station) || !sees(player, station, state)) {
            return;
        }
        if (takenByOther(player, station)) {
            Smithing.tell(player, "smithing.iaf.station_taken");
            return;
        }
        Vec3 spot = spot(player, station, state);
        if (spot == null) {
            Smithing.tell(player, "smithing.iaf.station_no_room");
            return;
        }
        leave(player);
        player.stopRiding();
        Session session = new Session(player.level().dimension(), station.immutable(), spot, false, player.level().getGameTime());
        SESSIONS.put(player.getUUID(), session);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                packet(player, session, true, ModConfigs.getGameplay().getStationEnterTicks()));
        Guide.did(player, "at_" + BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
        if (state.getBlock() instanceof AnvilBlock) {
            Hammers.take(player);
        }
    }

    public static void leave(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session != null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, packet(player, session, false, 0));
        }
    }

    private static void check(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session != null && (!player.isAlive() || player.isSpectator() || player.isPassenger()
                || !session.dimension().equals(player.level().dimension())
                || (session.placed() ? player.position().distanceToSqr(session.spot()) > STRAY * STRAY
                        : player.level().getGameTime() - session.since() > ARRIVAL_TICKS)
                || !isStation(player.level().getBlockState(session.station())))) {
            leave(player);
        }
    }

    private static boolean sees(ServerPlayer player, BlockPos station, BlockState state) {
        Vec3 target = target(state, station);
        return clear(player, station, target.add(0, 0.05, 0)) || clear(player, station, target.add(0, -0.4, 0))
                || clear(player, station, Vec3.atCenterOf(station));
    }

    private static boolean clear(ServerPlayer player, BlockPos station, Vec3 to) {
        var hit = player.level().clip(new ClipContext(player.getEyePosition(), to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(station)
                || player.level().getBlockState(hit.getBlockPos()).getBlock() instanceof AssemblyBenchBlock;
    }

    private static Vec3 spot(ServerPlayer player, BlockPos station, BlockState state) {
        boolean anvil = state.getBlock() instanceof AnvilBlock;
        Direction side = anvil ? state.getValue(AnvilBlock.FACING).getClockWise() : state.getValue(AssemblyBenchBlock.FACING);
        double away = anvil ? ANVIL_STAND : BENCH_STAND;
        Vec3 flat = target(state, station).add(side.getStepX() * away, -1.0, side.getStepZ() * away);
        for (int down = 0; down <= 1; down++) {
            BlockPos feet = BlockPos.containing(flat).below(down);
            double floor = player.level().getBlockFloorHeight(feet);
            if (Double.isInfinite(floor) || floor >= 1 || floor - down < LOWEST_FLOOR) {
                continue;
            }
            Vec3 spot = flat.add(0, floor - down, 0);
            if (player.level().noCollision(player, player.getDimensions(Pose.STANDING).makeBoundingBox(spot).deflate(1.0E-5))
                    && !player.level().getFluidState(feet).is(FluidTags.LAVA)) {
                return spot;
            }
        }
        return null;
    }
}
