package net.picklejar.ignemadferrum.furniture;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

public class CasementBlock extends HorizontalDirectionalBlock {
    public enum Part implements StringRepresentable {
        SINGLE("single"), LOWER("lower"), UPPER("upper");

        private final String title;

        Part(String title) {
            this.title = title;
        }

        @Override
        public String getSerializedName() {
            return title;
        }
    }

    public static final MapCodec<CasementBlock> CODEC = simpleCodec(CasementBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final EnumProperty<DoorHingeSide> HINGE = BlockStateProperties.DOOR_HINGE;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final Map<Direction, VoxelShape> OPENED = Shapes.rotateHorizontal(Block.box(0, 0, 13, 16, 16, 16));
    private static final Map<Direction.Axis, VoxelShape> CLOSED = Shapes.rotateHorizontalAxis(Block.box(0, 0, 6.5, 16, 16, 9.5));

    public CasementBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.SINGLE)
                .setValue(HINGE, DoorHingeSide.LEFT).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, HINGE, OPEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        if (!state.getValue(OPEN)) {
            return CLOSED.get(facing.getAxis());
        }
        return OPENED.get(state.getValue(HINGE) == DoorHingeSide.LEFT ? facing.getClockWise() : facing.getCounterClockWise());
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && state.getValue(OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        BlockState below = level.getBlockState(pos.below());
        if (matches(state, below) && below.getValue(PART) == Part.SINGLE) {
            return joined(state, below, Part.UPPER);
        }
        BlockState above = level.getBlockState(pos.above());
        if (matches(state, above) && above.getValue(PART) == Part.SINGLE) {
            return joined(state, above, Part.LOWER);
        }
        return state.setValue(HINGE, hinge(context, state));
    }

    private static DoorHingeSide hinge(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction right = state.getValue(FACING).getClockWise();
        if (hinged(state, level.getBlockState(pos.relative(right.getOpposite())), DoorHingeSide.LEFT)) {
            return DoorHingeSide.RIGHT;
        }
        if (hinged(state, level.getBlockState(pos.relative(right)), DoorHingeSide.RIGHT)) {
            return DoorHingeSide.LEFT;
        }
        double off = (context.getClickLocation().x - pos.getX() - 0.5) * right.getStepX()
                + (context.getClickLocation().z - pos.getZ() - 0.5) * right.getStepZ();
        return off > 0 ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
    }

    private static boolean matches(BlockState state, BlockState other) {
        return other.getBlock() instanceof CasementBlock && other.getValue(FACING) == state.getValue(FACING);
    }

    private static boolean hinged(BlockState state, BlockState other, DoorHingeSide side) {
        return matches(state, other) && other.getValue(HINGE) == side;
    }

    private static BlockState joined(BlockState state, BlockState partner, Part part) {
        return state.setValue(PART, part).setValue(HINGE, partner.getValue(HINGE)).setValue(OPEN, partner.getValue(OPEN));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction way,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (way.getAxis().isHorizontal()) {
            return state;
        }
        Part mine = way == Direction.UP ? Part.LOWER : Part.UPPER;
        Part theirs = way == Direction.UP ? Part.UPPER : Part.LOWER;
        boolean partner = matches(state, neighbour) && neighbour.getValue(PART) == theirs;
        if (partner && (state.getValue(PART) == mine || state.getValue(PART) == Part.SINGLE)) {
            return joined(state, neighbour, mine);
        }
        return state.getValue(PART) == mine ? state.setValue(PART, Part.SINGLE) : state;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        return Block.byItem(stack.getItem()) instanceof CasementBlock && hit.getDirection().getAxis().isVertical()
                ? InteractionResult.PASS : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        boolean open = !state.getValue(OPEN);
        level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        boolean left = state.getValue(HINGE) == DoorHingeSide.LEFT;
        Direction right = state.getValue(FACING).getClockWise();
        BlockPos beside = pos.relative(left ? right : right.getOpposite());
        BlockState twin = level.getBlockState(beside);
        if (hinged(state, twin, left ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT) && twin.getValue(OPEN) != open) {
            level.setBlock(beside, twin.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        }
        level.playSound(player, pos, open ? SoundEvents.COPPER_TRAPDOOR_OPEN : SoundEvents.COPPER_TRAPDOOR_CLOSE, SoundSource.BLOCKS,
                0.8F, 1.1F + level.getRandom().nextFloat() * 0.1F);
        level.gameEvent(player, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : state.rotate(mirror.getRotation(state.getValue(FACING))).cycle(HINGE);
    }
}
