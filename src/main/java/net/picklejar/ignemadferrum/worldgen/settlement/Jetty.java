package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

record Jetty(Trail path, double x, double z, double headX, double headZ, int length, boolean wide, Optional<BlockPos> shed,
             Direction facing, Optional<YardPlan> house, Style style) {
    static final int ROOM = 32;
    private static final int GRID = 8;
    private static final int OPEN_WATER = 12;
    private static final int TRIES = 24;
    private static final int LEAST = 5;
    private static final int LONGEST_FORD = 4;
    private static final int STEP = 6;
    private static final double HALF = 1.4;
    private static final double WIDE_HALF = 3.4;
    private static final double WIDE_LENGTH = 2.6;
    private static final double SLANT = 0.5;
    private static final int PILES = 4;
    private static final int DEEPEST = 24;
    private static final int[] SHED_BACK = {5, 8, 11};
    private static final int[] SHED_ASIDE = {6, -6, 9, -9};
    private static final int SHED_STEP = 2;
    private static final int SHED_HALF = 2;
    private static final int SHED_DEPTH = 1;
    private static final int SHED_HEIGHT = 3;
    private static final int SHED_SLOPE = 1;

    public record Style(int reach, float chance, IntProvider length, float wideChance, BlockStateProvider deck, BlockStateProvider pile,
                        BlockStateProvider props, float propChance, Optional<Shed> shed, int open, Optional<List<Identifier>> sizes,
                        Optional<Holder<BuildingType>> building, Optional<Holder<BuildingType>> home) {
        static final Codec<Style> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(8, 512).fieldOf("reach").forGetter(Style::reach),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Style::chance),
                IntProviders.codec(2, 32).fieldOf("length").forGetter(Style::length),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("wide_chance", 0.0F).forGetter(Style::wideChance),
                BlockStateProvider.CODEC.fieldOf("deck").forGetter(Style::deck),
                BlockStateProvider.CODEC.fieldOf("pile").forGetter(Style::pile),
                BlockStateProvider.CODEC.fieldOf("props").forGetter(Style::props),
                Codec.floatRange(0.0F, 1.0F).fieldOf("prop_chance").forGetter(Style::propChance),
                Shed.CODEC.optionalFieldOf("shed").forGetter(Style::shed),
                Codec.intRange(OPEN_WATER, 256).optionalFieldOf("open", OPEN_WATER).forGetter(Style::open),
                Identifier.CODEC.listOf().optionalFieldOf("sizes").forGetter(Style::sizes),
                RegistryFixedCodec.create(BuildingType.REGISTRY).optionalFieldOf("building").forGetter(Style::building),
                RegistryFixedCodec.create(BuildingType.REGISTRY).optionalFieldOf("home").forGetter(Style::home)
        ).apply(instance, Style::new));
    }

    public record Shed(float chance, BlockStateProvider post, BlockStateProvider roofLow, BlockStateProvider roofHigh,
                       BlockStateProvider wall, BlockStateProvider floor, BlockStateProvider props, float propChance) {
        static final Codec<Shed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Shed::chance),
                BlockStateProvider.CODEC.fieldOf("post").forGetter(Shed::post),
                BlockStateProvider.CODEC.fieldOf("roof_low").forGetter(Shed::roofLow),
                BlockStateProvider.CODEC.fieldOf("roof_high").forGetter(Shed::roofHigh),
                BlockStateProvider.CODEC.fieldOf("wall").forGetter(Shed::wall),
                BlockStateProvider.CODEC.fieldOf("floor").forGetter(Shed::floor),
                BlockStateProvider.CODEC.fieldOf("props").forGetter(Shed::props),
                Codec.floatRange(0.0F, 1.0F).fieldOf("prop_chance").forGetter(Shed::propChance)
        ).apply(instance, Shed::new));
    }

    interface Owned {
        boolean at(int x, int z);
    }

    private record Spot(Router.Point from, int x, int z, double distance) {
    }

    static Optional<Jetty> find(Style style, Terrain terrain, long seed, SettlementType type, List<Router.Point> streets, Owned owned,
                                RandomSource random) {
        List<Router.Point> from = streets.stream().filter(point -> !owned.at(point.x(), point.z())).toList();
        if (from.isEmpty() || random.nextFloat() >= style.chance()) {
            return Optional.empty();
        }
        List<int[]> tried = new ArrayList<>();
        for (Spot spot : spots(style, terrain, from)) {
            if (tried.size() == TRIES) {
                break;
            }
            if (owned.at(spot.x(), spot.z()) || tried.stream().anyMatch(at -> Math.hypot(at[0] - spot.x(), at[1] - spot.z()) < GRID * 2)) {
                continue;
            }
            tried.add(new int[]{spot.x(), spot.z()});
            Optional<Jetty> jetty = at(style, terrain, seed, type, spot, owned, random);
            if (jetty.isPresent()) {
                return jetty;
            }
        }
        return Optional.empty();
    }

    private static List<Spot> spots(Style style, Terrain terrain, List<Router.Point> from) {
        int grid = Math.max(GRID, style.open() / 2);
        int minX = from.stream().mapToInt(Router.Point::x).min().orElseThrow() - style.reach();
        int maxX = from.stream().mapToInt(Router.Point::x).max().orElseThrow() + style.reach();
        int minZ = from.stream().mapToInt(Router.Point::z).min().orElseThrow() - style.reach();
        int maxZ = from.stream().mapToInt(Router.Point::z).max().orElseThrow() + style.reach();
        List<Spot> spots = new ArrayList<>();
        for (int x = minX; x <= maxX; x += grid) {
            for (int z = minZ; z <= maxZ; z += grid) {
                int atX = x;
                int atZ = z;
                Router.Point near = from.stream().min(Comparator.comparingDouble(
                        point -> Math.hypot(point.x() - atX, point.z() - atZ))).orElseThrow();
                double distance = Math.hypot(near.x() - x, near.z() - z);
                if (distance <= style.reach() && terrain.wet(x, z)) {
                    spots.add(new Spot(near, x, z, distance));
                }
            }
        }
        spots.sort(Comparator.comparingDouble(Spot::distance));
        return spots;
    }

    private static Optional<Jetty> at(Style style, Terrain terrain, long seed, SettlementType type, Spot spot, Owned owned,
                                      RandomSource random) {
        double dirX = (spot.x() - spot.from().x()) / Math.max(1.0, spot.distance());
        double dirZ = (spot.z() - spot.from().z()) / Math.max(1.0, spot.distance());
        int shore = 1;
        while (shore <= style.reach() && open(terrain, spot.from().x() + dirX * shore, spot.from().z() + dirZ * shore,
                dirX, dirZ, style.open()) < style.open()) {
            shore++;
        }
        if (shore > style.reach()) {
            return Optional.empty();
        }
        double x = spot.from().x() + dirX * shore;
        double z = spot.from().z() + dirZ * shore;
        double angle = Math.atan2(dirZ, dirX) + SLANT * (random.nextDouble() * 2.0 - 1.0);
        Direction facing = Direction.getApproximateNearest(dirX, 0.0, dirZ);
        boolean housed = style.building().isPresent();
        double headX = housed ? facing.getStepX() : Math.cos(angle);
        double headZ = housed ? facing.getStepZ() : Math.sin(angle);
        int wanted = style.length().sample(random);
        Optional<YardPlan> house = style.building().map(found -> house(terrain, type, found, x, z, facing, wanted, random));
        int length = housed ? wanted : Math.min(wanted, open(terrain, x, z, headX, headZ, OPEN_WATER * 3) - OPEN_WATER / 2);
        if (housed ? !afloat(terrain, house.get()) : length < LEAST) {
            return Optional.empty();
        }
        List<Router.Point> route = Router.route(terrain, seed, spot.from().x(), spot.from().z(), Mth.floor(x - dirX), Mth.floor(z - dirZ),
                STEP, type.road().winding(), LONGEST_FORD, terrain.deckY());
        if (route == null || route.stream().anyMatch(point -> owned.at(point.x(), point.z()))) {
            return Optional.empty();
        }
        Optional<BlockPos> shed = style.shed().filter(hut -> random.nextFloat() < hut.chance())
                .flatMap(hut -> shed(terrain, x, z, dirX, dirZ, facing, route, owned));
        return Optional.of(new Jetty(Trail.of(route, type.road(), terrain), x, z, headX, headZ, length, random.nextFloat() < style.wideChance(),
                shed, facing, house, style));
    }

    private static YardPlan house(Terrain terrain, SettlementType type, Holder<BuildingType> holder, double x, double z, Direction facing,
                                  int length, RandomSource random) {
        Building building = Building.of(holder, type.houses(), Map.of(), random);
        int out = length + 1 + building.depth() / 2;
        return new YardPlan(0, 1, 0.0, 0.0, 0, 0, building, Mth.floor(x) + facing.getStepX() * out, Mth.floor(z) + facing.getStepZ() * out,
                terrain.deckY() - 1, facing.getOpposite(), 0, building.door(), false, 0, 0, true, Optional.empty());
    }

    private static boolean afloat(Terrain terrain, YardPlan house) {
        int wide = house.building().width() / 2 + YardPlan.WHEEL_OUT + 1;
        int deep = house.building().depth() / 2 + 1;
        for (int side = -wide; side <= wide; side += 2) {
            for (int forward = -deep; forward <= deep; forward += 2) {
                BlockPos at = house.at(side, forward);
                if (!terrain.wet(at.getX(), at.getZ())) {
                    return false;
                }
            }
        }
        return true;
    }

    boolean takes(int columnX, int columnZ, int reach) {
        double span = length + house.map(mill -> mill.building().half() * 2 + YardPlan.WHEEL_OUT).orElse(0);
        double along = Math.clamp((columnX - x) * headX + (columnZ - z) * headZ, 0.0, span);
        return Math.hypot(columnX - x - headX * along, columnZ - z - headZ * along) <= reach + (house.isPresent()
                ? house.get().building().half() + YardPlan.WHEEL_OUT : WIDE_HALF)
                || path.points().stream().anyMatch(point -> Math.hypot(point.x() - columnX, point.z() - columnZ) <= reach)
                || shed.isPresent() && Math.hypot(shed.get().getX() - columnX, shed.get().getZ() - columnZ) <= reach + SHED_HALF;
    }

    boolean near(int columnX, int columnZ) {
        return Math.hypot(columnX - x, columnZ - z) < ROOM;
    }

    private static int open(Terrain terrain, double x, double z, double dirX, double dirZ, int most) {
        int run = 0;
        while (run < most && terrain.wet(Mth.floor(x + dirX * run), Mth.floor(z + dirZ * run))) {
            run++;
        }
        return run;
    }

    private static Optional<BlockPos> shed(Terrain terrain, double x, double z, double dirX, double dirZ, Direction facing,
                                           List<Router.Point> route, Owned owned) {
        for (int back : SHED_BACK) {
            for (int aside : SHED_ASIDE) {
                int atX = Mth.floor(x - dirX * back - dirZ * aside);
                int atZ = Mth.floor(z - dirZ * back + dirX * aside);
                int low = Integer.MAX_VALUE;
                int high = Integer.MIN_VALUE;
                boolean free = true;
                for (int along = -SHED_DEPTH; along <= SHED_DEPTH; along++) {
                    for (int across = -SHED_HALF; across <= SHED_HALF; across++) {
                        int columnX = atX + facing.getStepX() * along + facing.getClockWise().getStepX() * across;
                        int columnZ = atZ + facing.getStepZ() * along + facing.getClockWise().getStepZ() * across;
                        low = Math.min(low, terrain.top(columnX, columnZ));
                        high = Math.max(high, terrain.top(columnX, columnZ));
                        free &= !terrain.wet(columnX, columnZ) && !owned.at(columnX, columnZ) && route.stream().noneMatch(
                                point -> Math.hypot(point.x() - columnX, point.z() - columnZ) < SHED_HALF);
                    }
                }
                if (free && high - low <= SHED_STEP) {
                    return Optional.of(new BlockPos(atX, high, atZ));
                }
            }
        }
        return Optional.empty();
    }

    void build(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, SettlementType type, BoundingBox area) {
        int reach = length + ROOM;
        if (!area.inflatedBy(reach).isInside(Mth.floor(x), area.minY(), Mth.floor(z))) {
            return;
        }
        int deckY = terrain.deckY() - 1;
        for (int columnX = area.minX(); columnX <= area.maxX(); columnX++) {
            for (int columnZ = area.minZ(); columnZ <= area.maxZ(); columnZ++) {
                BlockPos pos = new BlockPos(columnX, deckY, columnZ);
                if (decked(columnX, columnZ) && level.getFluidState(pos).is(FluidTags.WATER)) {
                    RandomSource random = random(level, columnX, columnZ);
                    clear(level, pos.above());
                    Fence.soak(level, random, style.deck(), pos);
                    if (rim(columnX, columnZ) && random.nextFloat() < style.propChance()) {
                        Fence.soak(level, random, style.props(), pos.above());
                    }
                }
            }
        }
        for (int along = 1; along <= length; along += PILES) {
            pile(level, terrain, style, area, deckY, along, HALF);
        }
        pile(level, terrain, style, area, deckY, length, wide ? WIDE_HALF : HALF);
        style.shed().ifPresent(hut -> shed.ifPresent(at -> raise(level, terrain, hut, area, at)));
        house.ifPresent(mill -> {
            int wide = mill.building().width() / 2;
            int deep = mill.building().depth() / 2;
            for (int side = -1; side <= 1; side++) {
                for (int forward = -1; forward <= 1; forward++) {
                    if (side != 0 || forward != 0) {
                        stilt(level, area, mill.at(side * wide, forward * deep));
                    }
                }
            }
            mill.build(level, generator, terrain, type, area);
            mill.building().wheel().ifPresent(wheel -> stilt(level, area, mill.at(wide + YardPlan.WHEEL_OUT + 1, 0).above(wheel.hub())));
        });
    }

    private boolean decked(int columnX, int columnZ) {
        double along = (columnX - x) * headX + (columnZ - z) * headZ;
        double across = Math.abs((columnZ - z) * headX - (columnX - x) * headZ);
        return along >= -2.0 && along <= length + 0.5
                && across <= (wide && along > length - WIDE_LENGTH ? WIDE_HALF : HALF);
    }

    private boolean rim(int columnX, int columnZ) {
        return Direction.Plane.HORIZONTAL.stream().anyMatch(side -> !decked(columnX + side.getStepX(), columnZ + side.getStepZ()));
    }

    private void pile(WorldGenLevel level, Terrain terrain, Style style, BoundingBox area, int deckY, int along, double half) {
        for (int side = -1; side <= 1; side += 2) {
            int columnX = (int) Math.round(x + headX * along - headZ * half * side);
            int columnZ = (int) Math.round(z + headZ * along + headX * half * side);
            BlockPos deck = new BlockPos(columnX, deckY, columnZ);
            if (!inside(area, columnX, columnZ) || !terrain.wet(columnX, columnZ)) {
                continue;
            }
            RandomSource random = random(level, columnX, columnZ);
            clear(level, deck.above());
            Fence.soak(level, random, style.pile(), deck.above());
            Fence.soak(level, random, style.pile(), deck);
            stilt(level, area, deck);
        }
    }

    private void stilt(WorldGenLevel level, BoundingBox area, BlockPos top) {
        if (!inside(area, top.getX(), top.getZ())) {
            return;
        }
        RandomSource random = random(level, top.getX(), top.getZ());
        BlockPos pos = top.below();
        for (int depth = 0; depth < DEEPEST && !level.getBlockState(pos).blocksMotion(); depth++) {
            Fence.soak(level, random, style.pile(), pos);
            pos = pos.below();
        }
    }

    private void raise(WorldGenLevel level, Terrain terrain, Shed hut, BoundingBox area, BlockPos at) {
        Direction right = facing.getClockWise();
        for (int along = -SHED_DEPTH; along <= SHED_DEPTH; along++) {
            for (int across = -SHED_HALF; across <= SHED_HALF; across++) {
                BlockPos ground = at.relative(facing, along).relative(right, across);
                if (!inside(area, ground.getX(), ground.getZ())) {
                    continue;
                }
                RandomSource random = random(level, ground.getX(), ground.getZ());
                terrain.shape(level, ground.getX(), ground.getZ(), ground.getY());
                Fence.soak(level, random, hut.floor(), ground);
                clear(level, ground.above());
                boolean back = along == -SHED_DEPTH;
                boolean side = Math.abs(across) == SHED_HALF;
                int top = SHED_HEIGHT + (back ? 0 : SHED_SLOPE);
                boolean post = side && along != 0;
                for (int up = 1; up < top; up++) {
                    if (post) {
                        Fence.soak(level, random, hut.post(), ground.above(up));
                    } else if (back) {
                        Fence.soak(level, random, hut.wall(), ground.above(up));
                    }
                }
                Fence.soak(level, random, along == 0 ? hut.roofLow() : hut.roofHigh(), ground.above(along == 0 ? SHED_HEIGHT + 1
                        : back ? SHED_HEIGHT : SHED_HEIGHT + SHED_SLOPE));
                if (!post && along == 0 && random.nextFloat() < hut.propChance()) {
                    Fence.soak(level, random, hut.props(), ground.above());
                }
            }
        }
    }

    private static boolean inside(BoundingBox area, int x, int z) {
        return x >= area.minX() && x <= area.maxX() && z >= area.minZ() && z <= area.maxZ();
    }

    private static RandomSource random(WorldGenLevel level, int x, int z) {
        return RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 21, z));
    }

    private static void clear(WorldGenLevel level, BlockPos from) {
        for (int up = 0; up <= SHED_HEIGHT; up++) {
            if (!level.getBlockState(from.above(up)).isAir()) {
                level.removeBlock(from.above(up), false);
            }
        }
    }
}
