package net.picklejar.ignemadferrum.wood;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.combat.Stamina;

public class ChoppingBlock extends BaseEntityBlock {
    public static final MapCodec<ChoppingBlock> CODEC = simpleCodec(ChoppingBlock::new);
    public static final double TOP = 10.0;
    private static final VoxelShape SHAPE = Block.column(14.0, 0.0, TOP);

    public ChoppingBlock(Properties properties) {
        super(properties.noOcclusion());
    }

    @Override
    protected MapCodec<ChoppingBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChoppingBlockEntity(pos, state);
    }

    public static boolean ready(Level level, BlockPos pos, ItemStack tool) {
        return Woodwork.isAxe(tool) && level.getBlockEntity(pos) instanceof ChoppingBlockEntity block && Woodwork.chop(block.held()) != null;
    }

    private static int room(ItemStack stack) {
        return stack.getItem() instanceof BlockItem block && block.getBlock() instanceof FirewoodBlock ? FirewoodBlock.MOST : 1;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ChoppingBlockEntity block)) {
            return InteractionResult.PASS;
        }
        if (ready(level, pos, stack)) {
            if (level instanceof ServerLevel server) {
                split(server, pos, block, player, stack, hand);
            }
            return InteractionResult.SUCCESS;
        }
        if (Woodwork.chop(stack) == null) {
            return stack.isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
        }
        ItemStack held = block.held();
        int free = held.isEmpty() ? room(stack) : ItemStack.isSameItemSameComponents(held, stack) ? room(stack) - held.getCount() : 0;
        int moved = Math.min(free, stack.getCount());
        if (moved > 0 && !level.isClientSide()) {
            block.hold(stack.copyWithCount(held.getCount() + moved));
            stack.consume(moved, player);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    private static void split(ServerLevel level, BlockPos pos, ChoppingBlockEntity block, Player player, ItemStack axe, InteractionHand hand) {
        ItemStack held = block.held();
        Woodwork.Chop chop = Woodwork.chop(held);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(held)), pos.getX() + 0.5,
                pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.15, 0.2, 0.15, 0.05);
        level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F);
        block.hold(held.copyWithCount(held.getCount() - 1));
        Block.popResource(level, pos.above(), chop.roll(level.getRandom()));
        axe.hurtAndBreak(ModConfigs.getTiming().getChoppingWear(), player, hand);
        if (player instanceof ServerPlayer && !player.getAbilities().instabuild) {
            Stamina.spend(player, ModConfigs.getTiming().getChoppingStamina());
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ChoppingBlockEntity block) || block.held().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack held = block.held();
            block.hold(ItemStack.EMPTY);
            player.getInventory().placeItemBackInInventory(held);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }
}
