package net.picklejar.epos.furniture;

import java.util.List;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class WeaponRackBlock extends Block implements EntityBlock, Stand {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty WALL = BooleanProperty.create("wall");
    private static final double MIDDLE = 9.5 / 16;

    public WeaponRackBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(WALL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WALL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getClickedFace();
        BlockState state = side.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, side).setValue(WALL, true)
                : defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction out = state.getValue(WALL) ? state.getValue(FACING) : Direction.UP;
        BlockPos held = pos.relative(out.getOpposite());
        return level.getBlockState(held).isFaceSturdy(level, held, out);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return canSurvive(state, level, pos) ? super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random)
                : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        double from = state.getValue(WALL) ? 0 : 3;
        double to = state.getValue(WALL) ? 5 : 14;
        return switch (state.getValue(FACING)) {
            case SOUTH -> Block.box(0, 0, from, 16, 16, to);
            case NORTH -> Block.box(0, 0, 16 - to, 16, 16, 16 - from);
            case EAST -> Block.box(from, 0, 0, to, 16, 16);
            default -> Block.box(16 - to, 0, 0, 16 - from, 16, 16);
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StandBlockEntity(pos, state);
    }

    @Override
    public int places() {
        return 2;
    }

    static List<Integer> near(double high) {
        return high > MIDDLE ? List.of(0, 1) : List.of(1, 0);
    }

    @Override
    public List<Integer> toPut(ItemStack stack, Vec3 at) {
        return Stand.weapon(stack) ? near(at.y) : List.of();
    }

    @Override
    public List<Integer> toTake(Vec3 at) {
        return near(at.y);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return Stand.put(this, stack, state, level, pos, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return Stand.take(this, state, level, pos, player, hit);
    }
}
