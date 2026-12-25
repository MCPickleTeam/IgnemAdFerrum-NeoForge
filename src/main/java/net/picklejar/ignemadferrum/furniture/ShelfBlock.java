package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ShelfBlock extends PairBlock implements EntityBlock, Boarded {
    private static final Layout LAYOUT = new Layout(4, 2, 5.0F / 16, 7.0F / 16, 5.0F / 16, 13.0F / 16);
    private static final VoxelShape NORTH_SOUTH = Block.box(0, 0, 2, 16, 16, 14);
    private static final VoxelShape EAST_WEST = Block.box(2, 0, 0, 14, 16, 16);

    public ShelfBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Layout layout() {
        return LAYOUT;
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(FACING);
    }

    @Override
    protected boolean standsOn(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).getBlock() instanceof ShelfBlock || super.standsOn(level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NORTH_SOUTH : EAST_WEST;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShelfBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return ShelfBlockEntity.put(stack, level, pos, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return ShelfBlockEntity.take(level, pos, player, hit);
    }
}
