package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PathSlabBlock extends SlabBlock {
    private static final VoxelShape LOW = Block.column(16.0, 0.0, 7.0);
    private static final VoxelShape HIGH = Block.column(16.0, 8.0, 15.0);
    private static final VoxelShape WHOLE = Block.column(16.0, 0.0, 15.0);

    public PathSlabBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(TYPE)) {
            case BOTTOM -> LOW;
            case TOP -> HIGH;
            case DOUBLE -> WHOLE;
        };
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        BlockState updated = super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
        return direction == Direction.UP && state.getValue(TYPE) != SlabType.BOTTOM && neighbour.isSolid()
                && !(neighbour.getBlock() instanceof FenceGateBlock) ? DirtSlabBlock.as("dirt_slab", updated) : updated;
    }
}
