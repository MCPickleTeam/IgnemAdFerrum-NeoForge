package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

public class LeadedPaneBlock extends IronBarsBlock {
    public LeadedPaneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        BlockGetter level = context.getLevel();
        for (Direction way : Direction.Plane.HORIZONTAL) {
            state = meet(state, way, level.getBlockState(context.getClickedPos().relative(way)));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction way,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        BlockState updated = super.updateShape(state, level, ticks, pos, way, neighbourPos, neighbour, random);
        return way.getAxis().isHorizontal() ? meet(updated, way, neighbour) : updated;
    }

    private static BlockState meet(BlockState state, Direction way, BlockState neighbour) {
        return neighbour.getBlock() instanceof CasementBlock && neighbour.getValue(CasementBlock.FACING).getAxis() != way.getAxis()
                ? state.setValue(PROPERTY_BY_DIRECTION.get(way), true) : state;
    }
}
