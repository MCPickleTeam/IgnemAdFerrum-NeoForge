package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.picklejar.ignemadferrum.common.worldgen.TreeGrowth.Cell;
import net.picklejar.ignemadferrum.common.worldgen.TreeGrowth;

public final class GrownTreeFeature extends Feature<GrownTreeConfiguration> {
    private static final TagKey<Block> GROUND =
            TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("substrate_overworld"));
    private static final int ROOT_DEPTH = 5;
    private static final int VINE_LENGTH = 5;
    private static final int NEST_LEAST = 3;
    private static final int NEST_WAIT = 599;
    private static final double CROWDING = 0.6;
    private static final int OPEN = Integer.MIN_VALUE;

    public GrownTreeFeature(Codec<GrownTreeConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<GrownTreeConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        GrownTreeConfiguration config = context.config();
        BlockPos origin = context.origin();
        double size = config.trunk().size(random::nextDouble);
        if (!level.getBlockState(origin.below()).is(GROUND) || crowded(level, random, origin, config, size)) {
            return false;
        }
        Long2IntOpenHashMap roofs = new Long2IntOpenHashMap();
        TreeGrowth tree = TreeGrowth.grow(config.trunk(), config.crown(), config.foliage(), size,
                random::nextDouble);
        for (int y = 0; y < tree.height(); y++) {
            if (!free(level, origin.above(y), roofs, config.roots().isPresent())) {
                return false;
            }
        }
        Set<Cell> wood = new HashSet<>();
        for (Map.Entry<Cell, TreeGrowth.Grain> entry : tree.wood().entrySet()) {
            BlockPos pos = at(origin, entry.getKey());
            if (free(level, pos, roofs, config.roots().isPresent())) {
                wood.add(entry.getKey());
            }
        }
        Set<Cell> leaves = new HashSet<>();
        for (Cell cell : tree.leaves().keySet()) {
            if (free(level, at(origin, cell), roofs, false)) {
                leaves.add(cell);
            }
        }
        for (Cell cell : wood) {
            BlockState log = config.log().defaultBlockState()
                    .trySetValue(RotatedPillarBlock.AXIS, Direction.Axis.valueOf(tree.wood().get(cell).name()));
            BlockPos pos = at(origin, cell);
            level.setBlock(pos, log, 2);
            if (cell.y() == 0) {
                sink(level, pos, log);
            }
        }
        BlockState leaf = config.leaves().defaultBlockState();
        Map<Cell, Integer> reached = TreeGrowth.distances(wood, leaves);
        BlockState blossom = config.blossom().map(flowers -> flowers.block().defaultBlockState()).orElse(leaf);
        double blooming = config.blossom().map(GrownTreeConfiguration.Blossom::chance).orElse(0.0);
        for (Cell cell : tree.leaves().keySet()) {
            Integer distance = reached.get(cell);
            if (distance != null) {
                BlockState state = blooming > 0.0 && random.nextDouble() < blooming ? blossom : leaf;
                level.setBlock(at(origin, cell), state.trySetValue(LeavesBlock.DISTANCE, distance), 2);
            }
        }
        if (config.vines() > 0.0) {
            for (Cell cell : tree.leaves().keySet()) {
                if (reached.containsKey(cell)) {
                    vines(level, random, at(origin, cell), config.vines());
                }
            }
        }
        config.strands().ifPresent(strands -> {
            for (Cell cell : tree.leaves().keySet()) {
                if (reached.containsKey(cell) && random.nextDouble() < strands.chance()) {
                    strands(level, random, at(origin, cell).below(), strands);
                }
            }
        });
        config.roots().ifPresent(roots -> roots(level, random, origin, roots));
        if (random.nextDouble() < config.nest()) {
            nest(level, random, origin, tree);
        }
        return true;
    }

    private static void nest(WorldGenLevel level, RandomSource random, BlockPos origin, TreeGrowth tree) {
        tree.wood().keySet().stream().filter(cell -> cell.y() >= NEST_LEAST)
                .sorted(Comparator.comparingInt(Cell::y).thenComparingInt(Cell::x).thenComparingInt(Cell::z))
                .flatMap(cell -> Stream.of(Direction.EAST, Direction.WEST, Direction.SOUTH).map(at(origin, cell)::relative))
                .filter(pos -> level.isEmptyBlock(pos) && level.isEmptyBlock(pos.south()))
                .findFirst().ifPresent(pos -> {
                    level.setBlock(pos, Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.FACING, Direction.SOUTH), 2);
                    level.getBlockEntity(pos, BlockEntityType.BEEHIVE).ifPresent(nest -> {
                        for (int bees = 2 + random.nextInt(2); bees > 0; bees--) {
                            nest.storeBee(BeehiveBlockEntity.Occupant.create(random.nextInt(NEST_WAIT)));
                        }
                    });
                });
    }

    private static boolean crowded(WorldGenLevel level, RandomSource random, BlockPos origin, GrownTreeConfiguration config, double size) {
        int room = Math.max(1, (int) Math.round((config.crown().spread() * CROWDING * random.nextDouble() + config.trunk().thickness()) * size));
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-room, 2, -room), origin.offset(room, 2, room))) {
            if (level.getBlockState(pos).is(BlockTags.LOGS)) {
                return true;
            }
        }
        return false;
    }

    private static boolean free(WorldGenLevel level, BlockPos pos, Long2IntOpenHashMap roofs, boolean wet) {
        long column = BlockPos.asLong(pos.getX(), 0, pos.getZ());
        if (!roofs.containsKey(column)) {
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
            boolean tree = level.getBlockState(new BlockPos(pos.getX(), top - 1, pos.getZ())).is(BlockTags.LOGS);
            roofs.put(column, tree ? OPEN : top);
        }
        if (pos.getY() < roofs.get(column)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.is(BlockTags.LEAVES) || state.is(Blocks.VINE)
                || state.canBeReplaced() && (wet || state.getFluidState().isEmpty());
    }

    private static void sink(WorldGenLevel level, BlockPos foot, BlockState log) {
        BlockPos.MutableBlockPos pos = foot.mutable();
        for (int i = 0; i < ROOT_DEPTH; i++) {
            BlockState state = level.getBlockState(pos.move(Direction.DOWN));
            if (!state.isAir() && !state.canBeReplaced()) {
                return;
            }
            level.setBlock(pos, log, 2);
        }
    }

    private static void vines(WorldGenLevel level, RandomSource random, BlockPos leaf, double chance) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (random.nextDouble() >= chance) {
                continue;
            }
            BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side.getOpposite()), true);
            BlockPos.MutableBlockPos pos = leaf.relative(side).mutable();
            int length = 1 + random.nextInt(VINE_LENGTH);
            for (int i = 0; i < length && level.isEmptyBlock(pos); i++) {
                level.setBlock(pos, vine, 2);
                pos.move(Direction.DOWN);
            }
        }
    }

    private static void strands(WorldGenLevel level, RandomSource random, BlockPos top, GrownTreeConfiguration.Strands strands) {
        BlockPos.MutableBlockPos pos = top.mutable();
        int length = 1 + random.nextInt(strands.longest());
        int hung = 0;
        while (hung < length && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.below())) {
            level.setBlock(pos, strands.block().defaultBlockState().trySetValue(BlockStateProperties.TIP, false), 2);
            pos.move(Direction.DOWN);
            hung++;
        }
        if (hung > 0) {
            level.setBlock(pos.move(Direction.UP), strands.block().defaultBlockState().trySetValue(BlockStateProperties.TIP, true), 2);
        }
    }

    private static void roots(WorldGenLevel level, RandomSource random, BlockPos origin, GrownTreeConfiguration.Roots roots) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos.MutableBlockPos pos = origin.relative(side, 2).above(random.nextInt(2)).mutable();
            for (int i = 0; i < ROOT_DEPTH; i++) {
                BlockState state = level.getBlockState(pos);
                if (!state.isAir() && !state.canBeReplaced()) {
                    break;
                }
                level.setBlock(pos, roots.block().defaultBlockState().trySetValue(BlockStateProperties.WATERLOGGED,
                        level.getFluidState(pos).is(FluidTags.WATER)), 2);
                pos.move(Direction.DOWN);
            }
            if (level.getBlockState(pos).is(Blocks.MUD)) {
                level.setBlock(pos, roots.muddy().defaultBlockState(), 2);
            }
        }
    }

    private static BlockPos at(BlockPos origin, Cell cell) {
        return origin.offset(cell.x(), cell.y(), cell.z());
    }
}
