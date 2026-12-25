package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;
import java.util.Optional;

record YardPlan(int street, int side, double start, double end, int back, int depth, Building building, int x, int z, int floor,
                Direction front, int walk, int door, boolean fenced, int nearBed, int farBed, boolean outlying, Optional<Decay> decay) {
    private static final int BLEND = 6;
    private static final int EAVES = Room.EAVES;
    private static final int SHADE = 4;
    static final int WHEEL_OUT = 2;

    boolean holds(Street.Spot spot) {
        return spot.street() == street && spot.side() == side && spot.arc() >= start && spot.arc() < end
                && spot.distance() <= depth;
    }

    YardPlan apart() {
        return new YardPlan(street, side, start, end, back, depth, building, x, z, floor, front, walk, door, false, nearBed,
                farBed, true, decay);
    }

    YardPlan ruined(Decay fall) {
        return new YardPlan(street, side, start, end, back, depth, building, x, z, floor, front, walk, door, fenced, nearBed,
                farBed, outlying, Optional.of(fall));
    }

    boolean covers(int blockX, int blockZ) {
        return Math.abs(side(blockX, blockZ)) <= building.width() / 2 + EAVES
                && Math.abs(forward(blockX, blockZ)) <= building.depth() / 2 + EAVES;
    }

    boolean walked(int blockX, int blockZ, int margin) {
        int ahead = forward(blockX, blockZ);
        return Math.abs(side(blockX, blockZ) - door) <= margin && ahead > building.depth() / 2 && ahead <= walk;
    }

    boolean beside(int blockX, int blockZ) {
        return Math.abs(side(blockX, blockZ)) == building.width() / 2 + EAVES + 1
                && Math.abs(forward(blockX, blockZ)) < building.depth() / 2;
    }

    boolean shaded(int blockX, int blockZ) {
        return forward(blockX, blockZ) == -building.depth() / 2 - SHADE
                && side(blockX, blockZ) == ((x + z) % 2 == 0 ? 1 : -1) * building.width() / 2;
    }

    int forward(int blockX, int blockZ) {
        return (blockX - x) * front.getStepX() + (blockZ - z) * front.getStepZ();
    }

    int side(int blockX, int blockZ) {
        return (blockX - x) * -front.getStepZ() + (blockZ - z) * front.getStepX();
    }

    BlockPos at(int blockSide, int blockForward) {
        return new BlockPos(x + front.getStepX() * blockForward - front.getStepZ() * blockSide, floor,
                z + front.getStepZ() * blockForward + front.getStepX() * blockSide);
    }

    double away(int blockX, int blockZ) {
        return Math.hypot(Math.max(0, Math.abs(side(blockX, blockZ)) - building.width() / 2),
                Math.max(0, Math.abs(forward(blockX, blockZ)) - building.depth() / 2));
    }

    double ground(double away, int natural) {
        return away > BLEND ? natural : Mth.lerp(Terrain.ease((away - EAVES) / (BLEND - EAVES)), floor, natural);
    }

    void build(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, SettlementType type, BoundingBox area) {
        int reach = Math.max(Math.max(walk, building.half() + EAVES), building.wheel()
                .map(wheel -> Math.max(wheel.radius(), building.width() / 2 + WHEEL_OUT + 1)).orElse(0));
        for (int blockX = Math.max(area.minX(), x - reach); blockX <= Math.min(area.maxX(), x + reach); blockX++) {
            for (int blockZ = Math.max(area.minZ(), z - reach); blockZ <= Math.min(area.maxZ(), z + reach); blockZ++) {
                RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(blockX, 1, blockZ));
                int column = blockX;
                int row = blockZ;
                if (walked(blockX, blockZ, 0) && (building.layout().isPresent() || !covers(blockX, blockZ))
                        && decay.filter(fall -> fall.ruin().overgrown(level.getSeed(), column, row)).isEmpty()) {
                    BlockPos ground = new BlockPos(blockX, terrain.found(level, blockX, blockZ), blockZ);
                    level.setBlock(ground, type.road().look(level, ground, level.getBlockState(ground), 1.0).surface()
                            .getState(level, random, ground), 2);
                    level.setBlock(ground.above(), Blocks.AIR.defaultBlockState(), 2);
                }
                int side = side(blockX, blockZ);
                int forward = forward(blockX, blockZ);
                if (building.paving().isPresent() && Math.abs(side) <= building.width() / 2 && Math.abs(forward) <= building.depth() / 2
                        && building.rooms().stream().noneMatch(room -> room.holds(side, forward))) {
                    put(level, random, building.paving().get(), new BlockPos(blockX, floor, blockZ));
                }
                building.layout().ifPresent(layout -> draw(level, type, random, layout, new BlockPos(column, floor, row), side, forward));
                if (building.wheel().isPresent()) {
                    roll(level, random, building.wheel().get(), new BlockPos(blockX, floor, blockZ), side - building.width() / 2, forward);
                }
                for (int i = 0; i < building.rooms().size(); i++) {
                    if (!hidden(i, side, forward)) {
                        building.rooms().get(i).build(level, type, this, blockX, blockZ);
                    }
                }
            }
        }
        for (int i = 0; i < building.rooms().size(); i++) {
            building.rooms().get(i).furnish(level, this, i, area);
        }
        building.model().ifPresent(model -> building.place(level, model, x, floor, z, front, area));
        decay.ifPresent(fall -> fall.crumble(level, generator, this, area));
    }

    private boolean hidden(int index, int side, int forward) {
        List<Room> rooms = building.rooms();
        return rooms.subList(rooms.get(index).holds(side, forward) ? index + 1 : 0, rooms.size()).stream()
                .anyMatch(other -> other != rooms.get(index) && other.holds(side, forward));
    }

    private void draw(WorldGenLevel level, SettlementType type, RandomSource random, Layout layout, BlockPos ground, int side, int forward) {
        int across = building.width() / 2 - side;
        int deep = building.depth() / 2 - forward;
        if (across < 0 || deep < 0 || across >= layout.width() || deep >= layout.depth()) {
            return;
        }
        layout.column(level, ground, across, deep, front.getOpposite());
        layout.signed(across, deep).ifPresent(up -> building.type().ifPresent(holder -> type.signs().hang(level, random, ground.above(up), front, holder)));
    }

    private void roll(WorldGenLevel level, RandomSource random, BuildingType.Wheel wheel, BlockPos ground, int out, int forward) {
        if (forward == 0 && out > 0 && out <= WHEEL_OUT + 1) {
            BlockPos hub = ground.above(wheel.hub());
            level.setBlock(hub, wheel.axle().getState(level, random, hub).trySetValue(BlockStateProperties.AXIS, front.getClockWise().getAxis()), 2);
        }
        if (out != WHEEL_OUT) {
            return;
        }
        for (int up = -wheel.radius(); up <= wheel.radius(); up++) {
            double away = Math.hypot(up, forward);
            if (away > 0.0 && away < wheel.radius() + 0.5 && (away > wheel.radius() - 0.6 || up == 0 || forward == 0)) {
                Fence.soak(level, random, away > wheel.radius() - 0.6 ? wheel.rim() : wheel.spoke(), ground.above(wheel.hub() + up));
            }
        }
    }

    private static void put(WorldGenLevel level, RandomSource random, BlockStateProvider blocks, BlockPos pos) {
        level.setBlock(pos, blocks.getState(level, random, pos), 2);
    }
}
