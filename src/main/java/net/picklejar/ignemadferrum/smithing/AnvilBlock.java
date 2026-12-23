package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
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

public class AnvilBlock extends BaseEntityBlock {
    public static final MapCodec<AnvilBlock> CODEC = simpleCodec(AnvilBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final Map<Direction.Axis, VoxelShape> SHAPES = Shapes.rotateHorizontalAxis(Shapes.or(
            Block.column(10.0, 0.0, 7.0), Block.box(4.5, 7.0, 4.0, 11.5, 12.0, 12.0),
            Block.box(4.5, 12.0, 0.0, 11.5, 15.2, 16.0)));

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
        if (busy(player, pos)) {
            return InteractionResult.SUCCESS;
        }
        if (!Smithing.at(player, pos)) {
            boolean tongs = !hammer && TongsItem.in(player, stack) != null;
            boolean cold = !hammer && (Metals.of(stack) != null || AnvilWork.of(stack) != null);
            if (!tongs && !cold) {
                if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) {
                    Smithing.openStation.accept(pos);
                }
                return InteractionResult.SUCCESS;
            }
        } else if (hammer && TongsItem.in(player, ItemStack.EMPTY) == null) {
            return InteractionResult.PASS;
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
                    if (player instanceof ServerPlayer server) {
                        net.picklejar.ignemadferrum.guide.Guide.did(server, "metal_laid");
                    }
                    TongsItem.hold(tongs, ItemStack.EMPTY);
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
                } else if (!held.isEmpty() && anvil.join(held)) {
                    TongsItem.hold(tongs, ItemStack.EMPTY);
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
                } else if (!held.isEmpty() && anvil.addExtra(held)) {
                    while (!held.isEmpty() && anvil.addExtra(held)) {
                        continue;
                    }
                    TongsItem.hold(tongs, held);
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
                } else if (held.isEmpty() && !anvil.piece().isEmpty() && player instanceof ServerPlayer server) {
                    TongsItem.hold(tongs, lift(server, anvil));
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
        if (!Heat.burns(stack, level.getGameTime()) && anvil.takesMetal(stack)) {
            if (!level.isClientSide() && anvil.addExtra(stack)) {
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
            }
            return InteractionResult.SUCCESS;
        }
        if (!anvil.piece().isEmpty() && !Heat.burns(stack, level.getGameTime())) {
            AnvilWork.Work work = AnvilWork.of(anvil.piece());
            if (work != null && work.with() != null
                    && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(work.with())) {
                if (!level.isClientSide() && anvil.addExtra(stack)) {
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (!anvil.piece().isEmpty() && !Heat.burns(stack, level.getGameTime()) && stack.getItem() == anvil.piece().getItem()) {
            if (!level.isClientSide() && anvil.join(stack.copyWithCount(1))) {
                stack.shrink(1);
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    private static boolean busy(Player player, BlockPos pos) {
        if (!(player instanceof ServerPlayer server) || !Stations.takenByOther(player, pos)) {
            return false;
        }
        Smithing.tell(server, "smithing.iaf.station_taken");
        return true;
    }

    private static ItemStack lift(ServerPlayer player, AnvilBlockEntity anvil) {
        if (!anvil.extra().isEmpty()) {
            return anvil.takeExtra();
        }
        ItemStack[] rest = {ItemStack.EMPTY};
        ItemStack piece = Shaping.finish(player, anvil.piece().copy(), anvil.horn(), left -> rest[0] = left);
        anvil.setPiece(rest[0].isEmpty() ? ItemStack.EMPTY : piece);
        return rest[0].isEmpty() ? piece : rest[0];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (busy(player, pos)) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof AnvilBlockEntity turned && !turned.piece().isEmpty()) {
            turned.turn();
            return InteractionResult.SUCCESS;
        }
        if (!Smithing.at(player, pos) && TongsItem.in(player, ItemStack.EMPTY) == null) {
            if (level.isClientSide()) {
                Smithing.openStation.accept(pos);
            }
            return InteractionResult.SUCCESS;
        }
        if (TongsItem.in(player, ItemStack.EMPTY) != null) {
            return useItemOn(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, hit);
        }
        if (!(level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil) || anvil.piece().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack top = anvil.extra().isEmpty() ? anvil.piece() : anvil.extra();
            if (Heat.burns(top, level.getGameTime())) {
                Smithing.burn(player);
            } else if (player instanceof ServerPlayer server) {
                player.getInventory().placeItemBackInInventory(lift(server, anvil));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
