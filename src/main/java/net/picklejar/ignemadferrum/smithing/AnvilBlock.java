package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A smith's anvil: a piece is laid on it (hot with tongs, cold by hand) and beaten with a hammer (a right click, see
 * {@link Strikes}). The tongs or the hand take it off again.
 */
public class AnvilBlock extends BaseEntityBlock {
    public static final MapCodec<AnvilBlock> CODEC = simpleCodec(AnvilBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** The vanilla anvil's shape, by the axis it faces along. */
    private static final java.util.Map<Direction.Axis, VoxelShape> SHAPES = Shapes.rotateHorizontalAxis(Shapes.or(
            Block.column(12.0, 0.0, 4.0), Block.column(8.0, 10.0, 4.0, 5.0), Block.column(4.0, 8.0, 5.0, 10.0),
            Block.column(10.0, 16.0, 10.0, 16.0)));

    public AnvilBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING).getAxis());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AnvilBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        boolean hammer = Hammers.is(stack);
        if (!Smithing.at(player, pos)) {
            // tongs (or a cold piece) lay and take at once; a hammer or empty hands step up to the anvil to work at it
            boolean tongs = !hammer && TongsItem.in(player, stack) != null;
            boolean cold = !hammer && (Metals.of(stack) != null || AnvilWork.of(stack) != null);
            if (!tongs && !cold) {
                if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) {
                    Smithing.openStation.accept(pos);
                }
                return InteractionResult.SUCCESS;
            }
        } else if (hammer && TongsItem.in(player, ItemStack.EMPTY) == null) {
            return InteractionResult.PASS;                     // at the anvil the hammer strikes (a left click)
        }
        if (!(level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        ItemStack tongs = TongsItem.in(player, stack);
        if (tongs != null) {
            if (!level.isClientSide()) {
                ItemStack held = TongsItem.held(tongs);
                if (!held.isEmpty() && anvil.piece().isEmpty()) {
                    anvil.setPiece(held);
                    TongsItem.hold(tongs, ItemStack.EMPTY);
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
                } else if (!held.isEmpty() && anvil.join(held)) {
                    // another bloom onto the heap, to be welded together
                    TongsItem.hold(tongs, ItemStack.EMPTY);
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
                } else if (!held.isEmpty() && anvil.addExtra(held)) {
                    // a plate laid on the ingot (or nuggets on a blade), to be welded in as the work is finished
                    TongsItem.hold(tongs, held);
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
                } else if (held.isEmpty() && !anvil.piece().isEmpty()) {
                    // the tongs take one piece off the heap (the top one), the rest stay
                    ItemStack heap = anvil.piece().copy();
                    TongsItem.hold(tongs, heap.split(1));
                    anvil.setPiece(heap);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (anvil.piece().isEmpty() && (Metals.of(stack) != null || AnvilWork.of(stack) != null) && !Heat.burns(stack, level.getGameTime())) {
            if (!level.isClientSide()) {
                anvil.setPiece(stack.split(1));
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
            }
            return InteractionResult.SUCCESS;
        }
        if (!anvil.piece().isEmpty() && !Heat.burns(stack, level.getGameTime())) {
            // what the picked work welds in (a plate onto an ingot or rod, nuggets onto a blade): laid on the piece
            AnvilWork.Work work = AnvilWork.of(anvil.piece());
            if (work != null && work.with() != null
                    && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(work.with())) {
                if (!level.isClientSide() && anvil.addExtra(stack)) {
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (!anvil.piece().isEmpty() && !Heat.burns(stack, level.getGameTime()) && stack.getItem() == anvil.piece().getItem()) {
            // another of the same laid on (a form that takes two plates: a helmet bowl raised from two)
            if (!level.isClientSide() && anvil.join(stack.copyWithCount(1))) {
                stack.shrink(1);
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!Smithing.at(player, pos) && TongsItem.in(player, ItemStack.EMPTY) == null) {
            if (level.isClientSide()) {
                Smithing.openStation.accept(pos);                // empty hands: steps up to the anvil
            }
            return InteractionResult.SUCCESS;
        }
        if (TongsItem.in(player, ItemStack.EMPTY) != null) {
            return useItemOn(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, hit);   // tongs in the other hand
        }
        if (!(level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil) || anvil.piece().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (Heat.burns(anvil.piece(), level.getGameTime())) {
                Smithing.burn(player);                         // bare hand on hot iron
            } else {
                player.getInventory().placeItemBackInInventory(anvil.piece());
                anvil.setPiece(ItemStack.EMPTY);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
