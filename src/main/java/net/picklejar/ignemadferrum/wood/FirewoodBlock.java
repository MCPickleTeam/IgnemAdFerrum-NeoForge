package net.picklejar.ignemadferrum.wood;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Function;
import net.picklejar.ignemadferrum.timing.model.BlockPredicates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FirewoodBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<FirewoodBlock> CODEC = simpleCodec(FirewoodBlock::new);
    public static final int MOST = 9;
    public static final IntegerProperty COUNT = IntegerProperty.create("count", 1, MOST);
    private static final int ROW = 3;
    private static final double PIECE = 16.0 / ROW;
    private final Function<BlockState, VoxelShape> shapes;

    public FirewoodBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COUNT, 1));
        shapes = getShapeForEachState(FirewoodBlock::shape);
    }

    private static VoxelShape shape(BlockState state) {
        int count = state.getValue(COUNT);
        int full = count / ROW;
        int over = count % ROW;
        VoxelShape shape = full == 0 ? Shapes.empty() : Block.box(0, 0, 0, 16, full * PIECE, 16);
        if (over > 0) {
            double wide = over * PIECE;
            double low = full * PIECE;
            double high = low + PIECE;
            shape = Shapes.or(shape, switch (state.getValue(FACING)) {
                case NORTH -> Block.box(0, low, 0, wide, high, 16);
                case SOUTH -> Block.box(16 - wide, low, 0, 16, high, 16);
                case EAST -> Block.box(0, low, 0, 16, high, wide);
                default -> Block.box(0, low, 16 - wide, 16, high, 16);
            });
        }
        return shape;
    }

    @Override
    protected MapCodec<FirewoodBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COUNT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.apply(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState there = context.getLevel().getBlockState(context.getClickedPos());
        return there.is(this) ? there.setValue(COUNT, Math.min(MOST, there.getValue(COUNT) + 1))
                : defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    public boolean takes(BlockState state, ItemStack stack) {
        return state.getValue(COUNT) < MOST && stack.is(asItem());
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return takes(state, context.getItemInHand()) && (context.replacingClickedOnBlock() || context.getClickedFace() == Direction.UP)
                || super.canBeReplaced(state, context);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return stack.is(asItem()) || BlockPredicates.builds(stack) ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            player.getInventory().placeItemBackInInventory(new ItemStack(this, state.getValue(COUNT)));
            level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this, state.getValue(COUNT)));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }
}
