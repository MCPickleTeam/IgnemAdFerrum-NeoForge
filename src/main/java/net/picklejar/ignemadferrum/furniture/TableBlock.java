package net.picklejar.ignemadferrum.furniture;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TableBlock extends Block implements EntityBlock, Boarded {
    private static final Map<Direction, BooleanProperty> JOINED = PipeBlock.PROPERTY_BY_DIRECTION;
    private static final Layout LAYOUT = new Layout(3, 3, 1.0F / 3, 14.0F / 16, 1.0F);
    private static final VoxelShape TOP = Block.box(0, 13, 0, 16, 16, 16);

    public TableBlock(Properties properties) {
        super(properties.noOcclusion());
        BlockState state = stateDefinition.any();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = state.setValue(JOINED.get(side), false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        Direction.Plane.HORIZONTAL.forEach(side -> builder.add(JOINED.get(side)));
    }

    @Override
    public Layout layout() {
        return LAYOUT;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = state.setValue(JOINED.get(side), context.getLevel().getBlockState(context.getClickedPos().relative(side)).is(this));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return direction.getAxis().isHorizontal() ? state.setValue(JOINED.get(direction), neighbour.is(this)) : state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(JOINED.get(rotation.rotate(side)), state.getValue(JOINED.get(side)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(JOINED.get(mirror.mirror(side)), state.getValue(JOINED.get(side)));
        }
        return turned;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = TOP;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction next = side.getClockWise();
            if (!state.getValue(JOINED.get(side)) && !state.getValue(JOINED.get(next))) {
                int x = side.getStepX() + next.getStepX() > 0 ? 12 : 1;
                int z = side.getStepZ() + next.getStepZ() > 0 ? 12 : 1;
                shape = Shapes.or(shape, Block.box(x, 0, z, x + 3, 13, z + 3));
            }
        }
        return shape;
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
