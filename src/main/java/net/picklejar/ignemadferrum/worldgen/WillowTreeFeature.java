package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

/**
 * Weeping willow: a straight trunk; from its upper part branches spread all round, each rising a
 * little as it goes and ending in a loose ball of leaves; vines hang from the crown; roots arch out from the foot of
 * the trunk down to the ground. Proportions: trunk 7..12 (config), 6..10 branches of 2..6 blocks, crown balls
 * of radius 3, vines 2..6 long. Roots are mangrove roots (waterlogged in water), muddy roots where they reach mud.
 */
public final class WillowTreeFeature extends Feature<WillowTreeConfiguration> {
    /** Natural ground: dirt, grass, podzol, mud, moss. */
    private static final TagKey<Block> GROUND =
            TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("substrate_overworld"));
    private static final int CROWN_RADIUS = 3;

    public WillowTreeFeature(Codec<WillowTreeConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<WillowTreeConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        WillowTreeConfiguration config = context.config();
        BlockPos origin = context.origin();
        int height = config.minHeight() + random.nextInt(Math.max(1, config.maxHeight() - config.minHeight() + 1));

        BlockState ground = level.getBlockState(origin.below());
        if (!ground.is(GROUND)) {
            return false;
        }
        for (int dy = 0; dy <= height + 1; dy++) {
            int range = dy == 0 ? 0 : dy >= height - 1 ? 2 : 1;
            for (int dx = -range; dx <= range; dx++) {
                for (int dz = -range; dz <= range; dz++) {
                    if (!replaceable(level, origin.offset(dx, dy, dz))) {
                        return false;
                    }
                }
            }
        }

        Set<BlockPos> logs = new HashSet<>();
        List<BlockPos> crowns = new ArrayList<>();
        Map<BlockPos, BlockState> leaves = new HashMap<>();

        // trunk
        for (int dy = 0; dy < height; dy++) {
            BlockPos pos = origin.above(dy);
            setLog(level, pos, config.log(), Direction.Axis.Y);
            logs.add(pos);
        }
        crowns.add(origin.above(height - 1));

        // branches all round, from the upper part of the trunk
        int angle = random.nextInt(40);
        while (angle < 360) {
            double radians = Math.toRadians(angle);
            double cos = Math.cos(radians);
            double sin = Math.sin(radians);
            int x = origin.getX();
            int y = origin.getY() + height - 3 - random.nextInt(3);
            int z = origin.getZ();
            int length = 2 + random.nextInt(5);
            for (int step = 0; step < length; step++) {
                Direction.Axis axis = Direction.Axis.Y;
                if (step > 0 && (step % 3 == 0 || random.nextInt(3) == 0)) {
                    y++;
                }
                if (random.nextFloat() < Math.abs(cos)) {
                    x += (int) Math.signum(cos);
                    axis = Direction.Axis.X;
                }
                if (random.nextFloat() < Math.abs(sin)) {
                    z += (int) Math.signum(sin);
                    axis = axis == Direction.Axis.X && Math.abs(sin) > Math.abs(cos) ? Direction.Axis.Z
                            : axis == Direction.Axis.Y ? Direction.Axis.Z : axis;
                }
                BlockPos pos = new BlockPos(x, y, z);
                if (replaceable(level, pos)) {
                    setLog(level, pos, config.log(), axis);
                    logs.add(pos);
                }
            }
            crowns.add(new BlockPos(x, y, z));
            angle += 36 + random.nextInt(30);
        }

        // crowns: loose balls of leaves
        int radiusSq = CROWN_RADIUS * CROWN_RADIUS;
        double innerSq = (CROWN_RADIUS - 0.5) * (CROWN_RADIUS - 0.5);
        for (BlockPos centre : crowns) {
            for (int dx = -CROWN_RADIUS; dx <= CROWN_RADIUS; dx++) {
                for (int dy = -CROWN_RADIUS + 1; dy <= CROWN_RADIUS - 1; dy++) {
                    for (int dz = -CROWN_RADIUS; dz <= CROWN_RADIUS; dz++) {
                        int dist = dx * dx + dy * dy + dz * dz;
                        int taxicab = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if (taxicab > 4 || dist >= radiusSq || (dist >= innerSq && random.nextInt(3) == 0)) {
                            continue;
                        }
                        BlockPos pos = centre.offset(dx, dy, dz);
                        if (logs.contains(pos) || leaves.containsKey(pos) || !replaceable(level, pos)) {
                            continue;
                        }
                        leaves.put(pos, config.leaves());
                    }
                }
            }
        }
        placeLeaves(level, leaves, logs);

        // hanging vines from the crown
        for (BlockPos leaf : leaves.keySet()) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (random.nextInt(3) != 0) {
                    continue;
                }
                BlockPos start = leaf.relative(side);
                if (!level.isEmptyBlock(start)) {
                    continue;
                }
                BlockState vine = config.vine();
                if (vine.getBlock() instanceof VineBlock) {
                    vine = vine.setValue(VineBlock.getPropertyForFace(side.getOpposite()), true);
                }
                int length = 2 + random.nextInt(5);
                BlockPos.MutableBlockPos pos = start.mutable();
                for (int i = 0; i < length && level.isEmptyBlock(pos); i++) {
                    level.setBlock(pos, vine, 2);
                    pos.move(Direction.DOWN);
                }
            }
        }

        // roots arching out of the foot of the trunk down to the ground
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos.MutableBlockPos pos = origin.relative(side).above(1 + random.nextInt(2)).mutable();
            int count = 0;
            int max = 4 + random.nextInt(3);
            while (count < max && rootSpace(level, pos)) {
                BlockState root = config.roots();
                if (root.hasProperty(BlockStateProperties.WATERLOGGED)) {
                    root = root.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).is(FluidTags.WATER));
                }
                level.setBlock(pos, root, 2);
                pos.move(Direction.DOWN);
                count++;
            }
            if (level.getBlockState(pos).is(Blocks.MUD)) {
                level.setBlock(pos, config.muddyRoots(), 2);
            }
        }
        return true;
    }

    /** Sets leaf distances from the logs (as a vanilla tree does), so the crown does not decay. */
    private static void placeLeaves(WorldGenLevel level, Map<BlockPos, BlockState> leaves, Set<BlockPos> logs) {
        Map<BlockPos, Integer> distance = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos log : logs) {
            for (Direction direction : Direction.values()) {
                BlockPos next = log.relative(direction);
                if (leaves.containsKey(next) && !distance.containsKey(next)) {
                    distance.put(next, 1);
                    queue.add(next);
                }
            }
        }
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            int d = distance.get(pos);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (leaves.containsKey(next) && !distance.containsKey(next) && d + 1 <= 7) {
                    distance.put(next, d + 1);
                    queue.add(next);
                }
            }
        }
        for (Map.Entry<BlockPos, BlockState> entry : leaves.entrySet()) {
            Integer d = distance.get(entry.getKey());
            if (d == null || d > 6) {
                continue;                          // would decay at once
            }
            BlockState state = entry.getValue();
            if (state.hasProperty(LeavesBlock.DISTANCE)) {
                state = state.setValue(LeavesBlock.DISTANCE, d);
            }
            level.setBlock(entry.getKey(), state, 2);
        }
    }

    private static void setLog(WorldGenLevel level, BlockPos pos, BlockState log, Direction.Axis axis) {
        BlockState state = log.hasProperty(RotatedPillarBlock.AXIS) ? log.setValue(RotatedPillarBlock.AXIS, axis) : log;
        level.setBlock(pos, state, 2);
    }

    private static boolean replaceable(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.is(BlockTags.LEAVES) || state.canBeReplaced() || state.is(Blocks.VINE);
    }

    private static boolean rootSpace(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced() || state.is(Blocks.WATER);
    }
}
