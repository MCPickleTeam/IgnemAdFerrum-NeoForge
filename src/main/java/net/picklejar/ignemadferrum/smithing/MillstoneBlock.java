package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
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
import net.picklejar.ignemadferrum.combat.Stamina;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * A hand millstone (quern): what can be ground goes in with a right click (up to 16 of a kind), an empty hand turns
 * its handle, each turn a little breath; ground through, each piece drops what it gives (charcoal: two or three of
 * dust). Crouching with an empty hand takes back what is in it. What it grinds is {@link Milling} (Create's form).
 */
public class MillstoneBlock extends BaseEntityBlock {
    public static final MapCodec<MillstoneBlock> CODEC = simpleCodec(MillstoneBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 11, 15);
    private static final double TURN_COST = 2.0;

    public MillstoneBlock(Properties properties) {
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
        return new MillstoneBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MillstoneBlockEntity mill) || Milling.of(stack) == null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            int moved = mill.add(stack);
            if (moved > 0) {
                stack.shrink(moved);
                level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.6F, 1.2F);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MillstoneBlockEntity mill) || mill.input().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            if (player.isShiftKeyDown()) {
                player.getInventory().placeItemBackInInventory(mill.takeAll());
                return InteractionResult.SUCCESS;
            }
            float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
            if (!Stamina.spend(player, TURN_COST * (1 - 0.5 * skill))) {
                Smithing.tell(player, "smithing.iaf.out_of_breath");
                return InteractionResult.SUCCESS;
            }
            ItemStack grinding = mill.input().copy();
            server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.5F, 0.6F + server.getRandom().nextFloat() * 0.2F);
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, grinding.getItem()), pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5,
                    4, 0.2, 0.05, 0.2, 0.03);
            mill.turn();
        }
        return InteractionResult.SUCCESS;
    }
}
