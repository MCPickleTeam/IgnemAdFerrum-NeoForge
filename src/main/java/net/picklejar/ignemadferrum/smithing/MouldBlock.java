package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A clay ingot mould: a molten crucible held in tongs pours an ingot into it (a right click), which comes out of it
 * glowing; tongs take it out hot, a hand once it is cool. A ceramic crucible may crack as it pours.
 */
public class MouldBlock extends BaseEntityBlock {
    public static final MapCodec<MouldBlock> CODEC = simpleCodec(MouldBlock::new);
    private static final VoxelShape SHAPE = Block.box(3, 0, 4, 13, 2, 12);

    public MouldBlock(Properties properties) {
        super(properties.noOcclusion());
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MouldBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MouldBlockEntity mould)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        ItemStack tongs = TongsItem.in(player, stack);
        if (tongs == null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server) {
            ItemStack held = TongsItem.held(tongs);
            if (Crucibles.is(held) && mould.ingot().isEmpty()) {
                ItemStack ingot = Crucibles.pour(held, level.getGameTime());
                if (ingot.isEmpty()) {
                    Smithing.tell(player, "smithing.iaf.crucible_not_molten");
                } else {
                    mould.setIngot(ingot);
                    server.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 1.0F, 0.8F);
                    server.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 3, 0.1, 0.02, 0.1, 0);
                    if (held.getItem() instanceof Crucibles.CrucibleItem kind && kind.brittle && server.getRandom().nextFloat() < 0.1F) {
                        held = ItemStack.EMPTY;                // the ceramic cracked
                        server.playSound(null, pos, SoundEvents.DECORATED_POT_SHATTER, SoundSource.BLOCKS, 0.8F, 1.2F);
                        Smithing.tell(player, "smithing.iaf.crucible_cracked");
                    }
                    TongsItem.hold(tongs, held);
                }
            } else if (held.isEmpty() && !mould.ingot().isEmpty()) {
                TongsItem.hold(tongs, mould.ingot());
                mould.setIngot(ItemStack.EMPTY);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (TongsItem.in(player, ItemStack.EMPTY) != null) {
            return useItemOn(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, hit);
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MouldBlockEntity mould && !mould.ingot().isEmpty()) {
            if (Heat.burns(mould.ingot(), level.getGameTime())) {
                Smithing.burn(player);
            } else {
                player.getInventory().placeItemBackInInventory(mould.ingot());
                mould.setIngot(ItemStack.EMPTY);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
