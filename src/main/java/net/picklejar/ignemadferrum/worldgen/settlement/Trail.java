package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

record Trail(List<Router.Point> points, BitSet bridged, BoundingBox box) {
    static final int SHOULDER = 4;
    static final int NONE = Integer.MIN_VALUE;
    private static final int HEADROOM = 3;
    private static final int LANDING = 2;
    private static final int RAMP = 2;
    private static final double ARCH_RUN = 8.0;
    private static final int CLEARANCE = 4;
    private static final int LOOK = 3;
    private static final int DEEPEST = 48;
    private static final double RAIL = 1.2;
    static final int BANK = 8;
    private static final double WOBBLE = 7.0;
    private static final double BLEND = 0.2;
    private static final double DRIFT = 6.0;
    private static final double EDGE = -1.0;
    private static final double TUFT = -0.6;
    private static final double TONGUE = 3.0;
    private static final double ISLAND = 14.0;
    private static final double GATHER = 6.0;

    interface Closeness {
        double at(Router.Point point);
    }

    interface Open {
        boolean at(int x, int z);
    }

    static Trail of(List<Router.Point> route, RoadStyle style, Terrain terrain) {
        List<Router.Point> points = new ArrayList<>(route);
        BitSet bridged = new BitSet(points.size());
        for (int i = 0; i < points.size(); i++) {
            Router.Point point = points.get(i);
            if (Router.spans(terrain, point)) {
                bridged.set(Math.max(0, i - LANDING), Math.min(points.size(), i + LANDING + 1));
            }
        }
        for (int start = bridged.nextSetBit(0); start >= 0; ) {
            int end = bridged.nextClearBit(start);
            span(points, start, end - 1, style.bridge(), terrain);
            start = bridged.nextSetBit(end);
        }
        BoundingBox box = null;
        for (Router.Point point : points) {
            BoundingBox here = new BoundingBox(point.x(), point.y(), point.z(), point.x(), point.y(), point.z());
            box = box == null ? here : BoundingBox.encapsulating(box, here);
        }
        return new Trail(List.copyOf(points), bridged, box.inflatedBy(Math.max(BANK + 4, style.camps().map(Camp.Style::reach).orElse(0))));
    }

    Trail cut(int length, RoadStyle style, Terrain terrain) {
        return length >= points.size() ? this : of(points.subList(0, length), style, terrain);
    }

    private static void span(List<Router.Point> points, int first, int last, RoadStyle.Bridge style, Terrain terrain) {
        boolean wet = false;
        for (int i = first; i <= last; i++) {
            wet |= terrain.wet(points.get(i).x(), points.get(i).z());
        }
        int least = wet ? terrain.deckY() + 1 : Integer.MIN_VALUE;
        int from = Math.max(least, points.get(first).y());
        int to = Math.max(least, points.get(last).y());
        int hump = !wet || Math.min(from, to) >= terrain.deckY() + CLEARANCE ? 0 : Math.min((int) ((last - first) / 2.0 / ARCH_RUN),
                style.arch().map(arch -> arch.rise(points.get(first), last - first)).orElse(0));
        double ramp = Math.min((last - first) / 2.0, hump * ARCH_RUN);
        for (int i = first; i <= last; i++) {
            double t = last == first ? 0.0 : (i - first) / (double) (last - first);
            points.set(i, points.get(i).at((int) Math.round(Mth.lerp(t, from, to)
                    + (hump == 0 ? 0.0 : hump * Terrain.ease(Math.min(i - first, last - i) / ramp)))));
        }
        for (int away = 1; first - away >= 0 && points.get(first - away).y() < from - away / RAMP; away++) {
            points.set(first - away, points.get(first - away).at(from - away / RAMP));
        }
        for (int away = 1; last + away < points.size() && points.get(last + away).y() < to - away / RAMP; away++) {
            points.set(last + away, points.get(last + away).at(to - away / RAMP));
        }
    }

    record Pass(Trail trail, RoadStyle style, Closeness closeness, Closeness kept, boolean settled, double[] distance, int[] nearest) {
        int tread(Lanes lanes, int x, int z) {
            int index = lanes.index(x, z);
            boolean bridge = trail.bridged.get(nearest[index]);
            return distance[index] > (bridge ? RAIL : 0.0) ? NONE : bridge ? trail.points.get(nearest[index]).y() : lanes.top(x, z);
        }

        RoadStyle.Look look(WorldGenLevel level, Lanes lanes, int index, BlockPos pos) {
            double drift = GradientNoise.sample(level.getSeed(), pos.getX() / DRIFT, pos.getZ() / DRIFT);
            double close = closeness.at(trail.points.get(nearest[index]));
            return style.look(level, pos.offset((int) Math.round(drift * DRIFT), 0, 0), lanes.soil(index),
                    settled ? 1.0 : close <= 0.0 ? 0.0 : close + drift * BLEND);
        }

        void sides(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, Lanes lanes, Open open) {
            for (int index = 0; index < distance.length; index++) {
                int x = lanes.x(index);
                int z = lanes.z(index);
                if (distance[index] == Double.MAX_VALUE || !lanes.inside(x, z) || trail.bridged.get(nearest[index])
                        || terrain.wet(x, z) || lanes.claimed(x, z) || !open.at(x, z)) {
                    continue;
                }
                double away = lanes.edge(x, z);
                BlockPos pos = new BlockPos(x, terrain.found(level, x, z) + 1, z);
                if (!level.isEmptyBlock(pos) || level.getBlockState(pos.below()) != lanes.soil(index)) {
                    continue;
                }
                RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 8, z));
                double gathered = gathered(level, x, z);
                for (RoadStyle.Side side : look(level, lanes, index, pos).sides()) {
                    if (away >= side.from() && away <= side.to() && random.nextFloat() < side.chance() * gathered) {
                        side.feature().value().place(level, generator, random, pos);
                        break;
                    }
                }
            }
        }

        void pave(WorldGenLevel level, Terrain terrain, Lanes lanes) {
            for (int index = 0; index < distance.length; index++) {
                int x = lanes.x(index);
                int z = lanes.z(index);
                if (distance[index] <= RAIL && lanes.inside(x, z)) {
                    trail.column(level, terrain, this, lanes, x, z, index);
                }
            }
            trail.piers(level, style, lanes);
            trail.bays(level, style.bridge(), this, lanes);
            style.bridge().cover().ifPresent(cover -> trail.covers(level, style.bridge(), cover, this, lanes));
        }
    }

    Pass measure(RoadStyle style, Lanes lanes, long seed, Closeness closeness, Closeness kept, boolean settled) {
        int reach = Mth.ceil(style.width() / 2.0) + BANK + 2;
        double[] distance = new double[lanes.size()];
        int[] nearest = new int[lanes.size()];
        Arrays.fill(distance, Double.MAX_VALUE);
        for (int i = 0; i < points.size(); i++) {
            Router.Point point = points.get(i);
            if (point.x() + reach < lanes.minX() || point.x() - reach > lanes.maxX()
                    || point.z() + reach < lanes.minZ() || point.z() - reach > lanes.maxZ()) {
                continue;
            }
            double half = (style.width() + (bridged.get(i) ? 0.0 : closeness.at(point))) / 2.0;
            for (int x = Math.max(lanes.minX(), point.x() - reach); x <= Math.min(lanes.maxX(), point.x() + reach); x++) {
                for (int z = Math.max(lanes.minZ(), point.z() - reach); z <= Math.min(lanes.maxZ(), point.z() + reach); z++) {
                    double d = Math.hypot(x - point.x(), z - point.z()) - half;
                    int index = lanes.index(x, z);
                    if (d < distance[index]) {
                        distance[index] = d;
                        nearest[index] = i;
                    }
                }
            }
        }
        for (int index = 0; index < distance.length; index++) {
            if (distance[index] > BANK) {
                continue;
            }
            int x = lanes.x(index);
            int z = lanes.z(index);
            int at = nearest[index];
            lanes.mark(index, distance[index], part(style, at, x, z, closeness.at(points.get(at))));
            if (!bridged.get(at)) {
                lanes.level(index, distance[index], points.get(at).y());
                distance[index] += style.ragged() * GradientNoise.sample(seed, x / WOBBLE, z / WOBBLE);
            }
        }
        return new Pass(this, style, closeness, kept, settled, distance, nearest);
    }

    private long part(RoadStyle style, int at, int x, int z, double close) {
        if (style.roadside().isEmpty() || close <= 0.0 || bridged.get(at)) {
            return 0L;
        }
        Router.Point back = points.get(Math.max(0, at - 3));
        Router.Point ahead = points.get(Math.min(points.size() - 1, at + 3));
        Router.Point here = points.get(at);
        long side = (long) (ahead.x() - back.x()) * (z - here.z()) - (long) (ahead.z() - back.z()) * (x - here.x()) > 0
                ? 1L : 2L;
        long seed = Mth.getSeed(points.getFirst().x(), at / style.roadside().get().stretch() * 4 + (int) side,
                points.getFirst().z());
        return seed == 0L ? 1L : seed;
    }

    private void column(WorldGenLevel level, Terrain terrain, Pass pass, Lanes lanes, int x, int z, int index) {
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 0, z));
        RoadStyle style = pass.style();
        int at = pass.nearest()[index];
        double d = pass.distance()[index];
        if (bridged.get(at)) {
            bridge(level, style.bridge(), timber(style.bridge(), at), new BlockPos(x, points.get(at).y(), z),
                    lanes.rim(pass.distance(), x, z, RAIL),
                    rising(at));
            return;
        }
        BlockPos pos = new BlockPos(x, terrain.found(level, x, z), z);
        RoadStyle.Look look = pass.look(level, lanes, index, pos);
        if (d > 0.0) {
            if (!terrain.wet(x, z) && level.getBlockState(pos) == lanes.soil(index)) {
                look.rim().filter(rim -> 0.5 + GradientNoise.sample(level.getSeed(), x / TONGUE, z / TONGUE) < rim.chance()).map(rim -> rim.blocks().getState(level, random, pos))
                        .filter(rim -> rim.getFluidState().isEmpty() || enclosed(level, pos))
                        .ifPresent(rim -> level.setBlock(pos, rim, 2));
                tuft(level, random, look, pos.above());
            }
            return;
        }
        if (Ruin.overgrown(level.getSeed(), x, z, pass.kept().at(points.get(at)))) {
            tuft(level, random, look, pos.above());
            return;
        }
        BlockStateProvider blocks = look.edge().filter(edge -> d > EDGE).orElse(look.surface());
        level.setBlock(pos, blocks.getState(level, random, pos), 2);
        clear(level, pos);
        if (d > TUFT) {
            tuft(level, random, look, pos.above());
        }
    }

    private static void tuft(WorldGenLevel level, RandomSource random, RoadStyle.Look look, BlockPos pos) {
        look.tuft().filter(tuft -> random.nextFloat() < tuft.chance() * (0.4 + gathered(level, pos.getX(), pos.getZ())) && level.isEmptyBlock(pos))
                .map(tuft -> tuft.blocks().getState(level, random, pos)).filter(plant -> plant.canSurvive(level, pos))
                .ifPresent(plant -> Fields.plant(level, plant, pos));
    }

    private static double gathered(WorldGenLevel level, int x, int z) {
        return Math.max(0.0, GradientNoise.sample(~level.getSeed(), x / ISLAND, z / ISLAND)) * GATHER;
    }

    private static boolean enclosed(WorldGenLevel level, BlockPos pos) {
        return level.isEmptyBlock(pos.above()) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && Direction.Plane.HORIZONTAL.stream().allMatch(side -> level.getFluidState(pos.relative(side)).isSource()
                || level.getBlockState(pos.relative(side)).isFaceSturdy(level, pos.relative(side), side.getOpposite()));
    }

    boolean passes(int x, int z, int reach) {
        return box.inflatedBy(reach).isInside(x, box.minY(), z)
                && points.stream().anyMatch(point -> Math.hypot(point.x() - x, point.z() - z) <= reach);
    }

    private boolean rising(int at) {
        int y = points.get(at).y();
        return at > 0 && points.get(at - 1).y() > y || at + 1 < points.size() && points.get(at + 1).y() > y;
    }

    private RoadStyle.Timber timber(RoadStyle.Bridge bridge, int at) {
        return bridge.timber(points.get(bridged.previousClearBit(at) + 1));
    }

    private static void bridge(WorldGenLevel level, RoadStyle.Bridge style, RoadStyle.Timber timber,
                               BlockPos pos, boolean rail, boolean rising) {
        clear(level, pos);
        if (rail) {
            Fence.soak(level, timber.of(style.edge()), pos);
            Fence.put(level, timber.of(style.rail()), pos.above());
            if (rising) {
                Fence.put(level, timber.of(style.rail()), pos.above(2));
            }
            return;
        }
        Fence.soak(level, timber.of(style.deck()), pos);
        if (rising) {
            style.step().ifPresent(step -> level.setBlock(pos.above(), timber.of(step), 2));
        }
    }

    private void piers(WorldGenLevel level, RoadStyle style, Lanes lanes) {
        RoadStyle.Bridge bridge = style.bridge();
        for (int i = bridged.nextSetBit(0); i >= 0; i = bridged.nextSetBit(i + 1)) {
            if (i % bridge.bay().length() != 0) {
                continue;
            }
            Router.Point point = points.get(i);
            RoadStyle.Timber timber = timber(bridge, i);
            Router.Point back = points.get(Math.max(0, i - LOOK));
            Router.Point ahead = points.get(Math.min(points.size() - 1, i + LOOK));
            double length = Math.max(1.0, Math.hypot(ahead.x() - back.x(), ahead.z() - back.z()));
            double sideX = (back.z() - ahead.z()) / length;
            double sideZ = (ahead.x() - back.x()) / length;
            double reach = style.width() / 2.0 + RAIL;
            int top = point.y();
            int foot = point.y();
            for (int near = Math.max(0, i - 2); near <= Math.min(points.size() - 1, i + 2); near++) {
                top = Math.max(top, points.get(near).y());
                foot = Math.min(foot, points.get(near).y());
            }
            for (int side = -1; side <= 1; side += 2) {
                double out = reach;
                while (Math.hypot(Math.round(sideX * out), Math.round(sideZ * out)) > reach) {
                    out -= 0.25;
                }
                BlockPos head = new BlockPos(point.x() + (int) Math.round(sideX * out) * side, top + 1,
                        point.z() + (int) Math.round(sideZ * out) * side);
                pier(level, timber.of(bridge.post()), lanes, head, foot);
                if (lanes.inside(head.getX(), head.getZ())) {
                    bridge.cap().ifPresent(cap -> level.setBlock(head.above(), timber.of(cap), 2));
                }
            }
        }
    }

    private static void pier(WorldGenLevel level, BlockState post, Lanes lanes, BlockPos top, int foot) {
        if (!lanes.inside(top.getX(), top.getZ())) {
            return;
        }
        for (BlockPos pos = top; top.getY() - pos.getY() < DEEPEST; pos = pos.below()) {
            BlockState state = level.getBlockState(pos);
            if (pos.getY() < foot && state.blocksMotion() && !state.is(BlockTags.LEAVES)) {
                return;
            }
            Fence.soak(level, post, pos);
        }
    }

    private boolean straight(int at) {
        return at > 0 && at + 1 < points.size() && bridged.get(at)
                && (points.get(at - 1).x() == points.get(at + 1).x() && points.get(at).x() == points.get(at + 1).x()
                || points.get(at - 1).z() == points.get(at + 1).z() && points.get(at).z() == points.get(at + 1).z());
    }

    private void bays(WorldGenLevel level, RoadStyle.Bridge bridge, Pass pass, Lanes lanes) {
        for (int i = bridged.nextSetBit(0); i >= 0; i = bridged.nextSetBit(i + 1)) {
            if (straight(i)) {
                slice(level, bridge.bay(), timber(bridge, i), pass, lanes, i, i, 0, false);
                if (rising(i)) {
                    climb(level, bridge, pass, lanes, i);
                }
            }
        }
    }

    private void climb(WorldGenLevel level, RoadStyle.Bridge bridge, Pass pass, Lanes lanes, int at) {
        Router.Point point = points.get(at);
        boolean alongX = points.get(at - 1).z() == points.get(at + 1).z();
        RoadStyle.Timber timber = timber(bridge, at);
        for (int across = -bridge.bay().reach(); across <= bridge.bay().reach(); across++) {
            BlockPos pos = new BlockPos(point.x() + (alongX ? 0 : across), point.y() + 1, point.z() + (alongX ? across : 0));
            if (!own(pass, lanes, pos, at) || pass.distance()[lanes.index(pos.getX(), pos.getZ())] > RAIL) {
                continue;
            }
            if (lanes.rim(pass.distance(), pos.getX(), pos.getZ(), RAIL)) {
                Fence.put(level, timber.of(at % bridge.bay().length() == 0 ? bridge.post() : bridge.rail()), pos.above());
            } else {
                bridge.step().ifPresent(step -> level.setBlock(pos, timber.of(step), 2));
            }
        }
    }

    private boolean own(Pass pass, Lanes lanes, BlockPos pos, int at) {
        if (!lanes.inside(pos.getX(), pos.getZ())) {
            return false;
        }
        int index = lanes.index(pos.getX(), pos.getZ());
        return pass.distance()[index] > RAIL || pass.nearest()[index] == at;
    }

    private void slice(WorldGenLevel level, RoadStyle.Pattern pattern, RoadStyle.Timber timber, Pass pass, Lanes lanes,
                       int at, int along, int above, boolean clearing) {
        Router.Point point = points.get(at);
        boolean alongX = points.get(at - 1).z() == points.get(at + 1).z();
        for (int across = -pattern.reach(); across <= pattern.reach(); across++) {
            BlockPos foot = new BlockPos(point.x() + (alongX ? 0 : across), point.y() + above, point.z() + (alongX ? across : 0));
            if (!own(pass, lanes, foot, at)) {
                continue;
            }
            boolean outside = pass.distance()[lanes.index(foot.getX(), foot.getZ())] > RAIL;
            for (int up = 0; up < pattern.height(); up++) {
                BlockPos pos = foot.above(up);
                RoadStyle.Piece piece = pattern.at(along, up, Math.abs(across)).orElse(null);
                if (piece == null) {
                    if (clearing) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                    continue;
                }
                BlockState there = level.getBlockState(pos);
                if (outside && there.blocksMotion() && !there.is(BlockTags.LEAVES)) {
                    continue;
                }
                BlockState state = timber.of(piece);
                level.setBlock(pos, alongX ? across > 0 ? state.mirror(Mirror.LEFT_RIGHT) : state
                        : (across < 0 ? state.mirror(Mirror.LEFT_RIGHT) : state).rotate(Rotation.CLOCKWISE_90), 2);
                if (state.is(BlockTags.FENCES)) {
                    level.getChunk(pos).markPosForPostprocessing(pos);
                }
            }
        }
    }

    private void covers(WorldGenLevel level, RoadStyle.Bridge bridge, RoadStyle.Cover cover, Pass pass, Lanes lanes) {
        int bay = bridge.bay().length();
        for (int from = bridged.nextSetBit(0); from >= 0 && from + 1 < points.size(); ) {
            int to = from;
            while (straight(to + 1) && points.get(to + 1).y() == points.get(from).y() && points.get(to + 2).y() == points.get(from).y()
                    && (to == from || points.get(to + 2).x() - points.get(to + 1).x() == points.get(from + 1).x() - points.get(from).x())) {
                to++;
            }
            int first = Math.ceilDiv(from + 1, bay) * bay;
            int span = Math.max(0, to - first) / bay * bay;
            int most = cover.most() / bay * bay;
            if (span > most) {
                first += (span - most) / 2 / bay * bay;
                span = most;
            }
            if (span > 0 && span >= cover.least()) {
                Router.Point start = points.get(first);
                if (RandomSource.create(level.getSeed() ^ Mth.getSeed(start.x(), start.y(), start.z())).nextFloat() < cover.chance()) {
                    for (int i = first; i <= first + span; i++) {
                        slice(level, cover.roof(), timber(bridge, i), pass, lanes, i, i - first, cover.above(), true);
                    }
                }
            }
            from = bridged.nextSetBit(Math.max(to, from + 1));
        }
    }

    private static void clear(WorldGenLevel level, BlockPos pos) {
        for (int up = 1; up <= HEADROOM; up++) {
            if (!level.getBlockState(pos.above(up)).isAir()) {
                level.setBlock(pos.above(up), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
