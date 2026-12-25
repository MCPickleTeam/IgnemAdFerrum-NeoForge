package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;

record YardPlan(int street, int side, double start, double end, int back, int depth, Building building, int x, int z, int floor,
                Direction front, int walk, int door, boolean fenced, int nearBed, int farBed, boolean outlying) {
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
                farBed, true);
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

    void build(WorldGenLevel level, Terrain terrain, SettlementType type, BoundingBox area) {
        int reach = Math.max(Math.max(walk, building.half() + EAVES), Math.max(building.sails().map(BuildingType.Sails::radius).orElse(0),
                building.wheel().map(wheel -> Math.max(wheel.radius(), building.width() / 2 + WHEEL_OUT + 1)).orElse(0)));
        for (int blockX = Math.max(area.minX(), x - reach); blockX <= Math.min(area.maxX(), x + reach); blockX++) {
            for (int blockZ = Math.max(area.minZ(), z - reach); blockZ <= Math.min(area.maxZ(), z + reach); blockZ++) {
                RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(blockX, 1, blockZ));
                if (walked(blockX, blockZ, 0) && !covers(blockX, blockZ)) {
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
                if (building.sails().isPresent()) {
                    turn(level, random, building.sails().get(), new BlockPos(blockX, floor, blockZ), side, forward);
                }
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
    }

    private boolean hidden(int index, int side, int forward) {
        List<Room> rooms = building.rooms();
        return rooms.subList(rooms.get(index).holds(side, forward) ? index + 1 : 0, rooms.size()).stream()
                .anyMatch(other -> other != rooms.get(index) && other.holds(side, forward));
    }

    private void turn(WorldGenLevel level, RandomSource random, BuildingType.Sails sails, BlockPos ground, int side,
                      int forward) {
        Room tower = building.rooms().getLast();
        int ahead = forward - building.depth() / 2;
        int hub = tower.size().height() - 1;
        if (ahead == 1 && side == tower.side()) {
            put(level, random, sails.axle(), ground.above(hub));
        } else if (ahead == 2) {
            for (int up = -sails.radius(); up <= sails.radius(); up++) {
                int across = side - tower.side();
                if (across == 0 && up == 0) {
                    put(level, random, sails.axle(), ground.above(hub));
                } else if (across == 0 && Math.abs(up) <= sails.radius() || up == 0 && Math.abs(across) <= sails.radius()) {
                    Fence.put(level, random, sails.frame(), ground.above(hub + up));
                } else if (across == Integer.signum(up) && Math.abs(up) > 1 || up == -Integer.signum(across)
                        && Math.abs(across) > 1 && Math.abs(across) <= sails.radius()) {
                    put(level, random, sails.cloth(), ground.above(hub + up));
                }
            }
        }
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
