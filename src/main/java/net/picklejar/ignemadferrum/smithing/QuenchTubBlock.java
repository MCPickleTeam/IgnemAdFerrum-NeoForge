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
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A quench tub: a wooden tub of water by the anvil. A bucket fills it; a hot piece held in tongs is plunged into it
 * with a right click and comes out cold, in a hiss of steam, and the water slowly boils away (LEVEL 3 full .. 0
 * empty). When blades are forged (stage C), the plunge hardens them, by how hot they were.
 */
public class QuenchTubBlock extends Block {
    public static final MapCodec<QuenchTubBlock> CODEC = simpleCodec(QuenchTubBlock::new);
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 3);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 11, 15);

    public QuenchTubBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        int water = state.getValue(LEVEL);
        if (stack.is(Items.WATER_BUCKET) && water < 3) {
            if (!level.isClientSide()) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
                level.setBlock(pos, state.setValue(LEVEL, 3), 3);
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        ItemStack tongs = TongsItem.in(player, stack);
        if (tongs == null || TongsItem.held(tongs).isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (water == 0) {
            if (!level.isClientSide()) {
                Smithing.tell(player, "smithing.iaf.tub_empty");
            }
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel server) {
            ItemStack piece = TongsItem.held(tongs);
            float t = Heat.of(piece, level.getGameTime());
            if (t > 100) {
                server.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.9F + server.getRandom().nextFloat() * 0.2F);
                server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 10 + (int) (t / 100),
                        0.2, 0.1, 0.2, 0.03);
                server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 8, 0.2, 0.05, 0.2, 0.1);
                if (server.getRandom().nextFloat() < Math.min(0.4F, t / 3000)) {
                    level.setBlock(pos, state.setValue(LEVEL, water - 1), 3);   // boiled away
                }
            } else {
                server.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.2F);
            }
            Heat.set(piece, Heat.AIR, level.getGameTime());
            TongsItem.hold(tongs, piece);
        }
        return InteractionResult.SUCCESS;
    }
}
