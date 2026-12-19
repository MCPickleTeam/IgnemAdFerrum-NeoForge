package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

public class BloomeryBlock extends BaseEntityBlock {
    public static final MapCodec<BloomeryBlock> CODEC = simpleCodec(BloomeryBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
    private static final VoxelShape LOWER = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape UPPER = Block.box(3.5, 0, 3.5, 12.5, 12, 12.5);

    public BloomeryBlock(Properties properties) {
        super(properties.noOcclusion().lightLevel(state -> state.getValue(HALF) == DoubleBlockHalf.LOWER ? state.getValue(STAGE) * 6 : state.getValue(STAGE) * 3));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(STAGE, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, STAGE);
    }

    static BlockPos base(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    static @Nullable BloomeryBlockEntity at(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(base(pos, state)) instanceof BloomeryBlockEntity bloomery ? bloomery : null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        Level level = context.getLevel();
        if (above.getY() >= level.getMaxY() || !level.getBlockState(above).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        boolean lower = state.getValue(HALF) == DoubleBlockHalf.LOWER;
        if (direction == (lower ? Direction.UP : Direction.DOWN)) {
            boolean paired = neighbour.is(this) && neighbour.getValue(HALF) != state.getValue(HALF);
            if (!paired) {
                return Blocks.AIR.defaultBlockState();
            }
            return state.setValue(STAGE, neighbour.getValue(STAGE));
        }
        return state;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState lower = level.getBlockState(below);
            if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
                if (level.getBlockEntity(below) instanceof BloomeryBlockEntity bloomery) {
                    bloomery.spill();
                }
                level.setBlock(below, Blocks.AIR.defaultBlockState(), 35);
                level.levelEvent(player, 2001, below, Block.getId(lower));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new BloomeryBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || state.getValue(HALF) == DoubleBlockHalf.UPPER ? null
                : createTickerHelper(type, Smithing.BLOOMERY_ENTITY.get(), BloomeryBlockEntity::serverTick);
    }

    static boolean fire(ItemStack stack) {
        return stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE) || stack.is(Items.TORCH);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        BloomeryBlockEntity bloomery = at(level, pos, state);
        if (bloomery == null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        ItemStack tongs = TongsItem.in(player, stack);
        if (tongs != null) {
            if (!level.isClientSide() && TongsItem.held(tongs).isEmpty()) {
                ItemStack bloom = bloomery.takeBloom(player);
                if (!bloom.isEmpty()) {
                    TongsItem.hold(tongs, bloom);
                    level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 0.7F);
                }
            }
            return InteractionResult.SUCCESS;
        }
        boolean ore = BloomeryBlockEntity.smelts(stack);
        boolean coal = stack.is(ItemTags.COALS);
        boolean fire = fire(stack);
        if (!ore && !coal && !fire) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            if (ore && bloomery.addOre(stack)) {
                level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
            } else if (coal && bloomery.addCharcoal()) {
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.6F, 0.8F);
            } else if (fire && bloomery.light(player)) {
                if (stack.isDamageableItem()) {
                    stack.hurtAndBreak(1, player, hand);
                } else if (!stack.is(Items.TORCH)) {
                    stack.consume(1, player);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BloomeryBlockEntity bloomery = at(level, pos, state);
        if (bloomery == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (state.getValue(STAGE) != 0) {
                Smithing.burn(player);
            } else {
                ItemStack back = bloomery.takeBack();
                if (!back.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(back);
                    level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.5F, 1.1F);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        if (ability != ItemAbilities.FIRESTARTER_LIGHT || state.getValue(STAGE) != 0) {
            return null;
        }
        BloomeryBlockEntity bloomery = at(context.getLevel(), context.getClickedPos(), state);
        if (bloomery == null || !bloomery.ready()) {
            return null;
        }
        if (!simulate && !context.getLevel().isClientSide()) {
            bloomery.light(context.getPlayer());
        }
        return state;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER || !(level.getBlockEntity(pos) instanceof BloomeryBlockEntity bloomery)) {
            return;
        }
        int stage = state.getValue(STAGE);
        Direction facing = state.getValue(FACING);
        double mx = pos.getX() + 0.5 + facing.getStepX() * 0.52;
        double mz = pos.getZ() + 0.5 + facing.getStepZ() * 0.52;
        if (stage == 1) {
            float done = bloomery.progress();
            int smoke = Math.max(1, Math.round(4 * (1 - done)));
            for (int i = 0; i < smoke; i++) {
                level.addParticle(done < 0.5F ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.3, pos.getY() + 1.8, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.3,
                        0, 0.06 + random.nextDouble() * 0.03, 0);
            }
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.FLAME, mx, pos.getY() + 0.22, mz, 0, 0.01, 0);
            }
            if (random.nextInt(8) == 0) {
                level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() + 1.78, pos.getZ() + 0.5, 0, 0.02, 0);
            }
            if (random.nextInt(24) == 0) {
                level.playLocalSound(pos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.9F, 0.7F, false);
            }
            if (random.nextInt(40) == 0) {
                level.playLocalSound(pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.8F, 0.6F, false);
            }
        } else if (stage == 2 && random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, mx, pos.getY() + 0.18, mz, 0, 0.005, 0);
            if (random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.8, pos.getZ() + 0.5, 0, 0.03, 0);
            }
        }
    }
}
