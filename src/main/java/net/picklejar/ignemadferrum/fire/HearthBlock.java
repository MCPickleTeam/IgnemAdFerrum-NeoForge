package net.picklejar.ignemadferrum.fire;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.picklejar.ignemadferrum.furniture.ChimneyBlock;
import org.jspecify.annotations.Nullable;

public class HearthBlock extends CampfireBlock {
    public static final MapCodec<HearthBlock> CODEC = simpleCodec(HearthBlock::new);
    public static final BooleanProperty EMBERS = BooleanProperty.create("embers");
    private static final float DRAUGHT = 0.2F;
    private static final float EMBER_DRAUGHT = 0.03F;
    private static final VoxelShape SHAPE = Block.column(14.0, 0.0, 9.0);
    private static final RecipeManager.CachedCheck<SingleRecipeInput, CampfireCookingRecipe> COOKING = RecipeManager.createCheck(RecipeType.CAMPFIRE_COOKING);

    public HearthBlock(Properties properties) {
        super(true, 1, properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(EMBERS, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(EMBERS);
    }

    @Override
    public MapCodec<CampfireBlock> codec() {
        return (MapCodec) CODEC;
    }

    @Override
    public MutableComponent getName() {
        return Component.translatable("block.iaf.hearth");
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(LIT, false);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof HearthBlockEntity hearth) {
            if (!level.isClientSide()) {
                hearth.disturb();
            }
            if (stack.is(asItem())) {
                if (!level.isClientSide() && hearth.addBrushwood()) {
                    stack.consume(1, player);
                    level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
                }
                return InteractionResult.SUCCESS;
            }
            if (Hearths.fuel(stack) != null) {
                if (!level.isClientSide() && hearth.add(stack)) {
                    stack.consume(1, player);
                    level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 1.1F);
                }
                return InteractionResult.SUCCESS;
            }
            if (stack.has(DataComponents.FOOD) || level.recipeAccess().propertySet(RecipePropertySet.CAMPFIRE_INPUT).test(stack)) {
                if (level instanceof ServerLevel server && hearth.placeFood(server, player, stack, COOKING)) {
                    player.awardStat(Stats.INTERACT_WITH_CAMPFIRE);
                    return InteractionResult.SUCCESS_SERVER;
                }
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof HearthBlockEntity hearth && hearth.getItems().stream().anyMatch(s -> !s.isEmpty())) {
            if (!level.isClientSide()) {
                ItemStack food = hearth.takeFood(player);
                if (!player.getInventory().add(food)) {
                    player.drop(food, false);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3F, 1.2F);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        if (ability != ItemAbilities.FIRESTARTER_LIGHT || state.getValue(LIT) || state.getValue(EMBERS) || state.getValue(WATERLOGGED)) {
            return null;
        }
        if (!simulate && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HearthBlockEntity hearth) {
            hearth.kindle(context.getPlayer());
        }
        return state;
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (level instanceof ServerLevel && projectile.isOnFire() && projectile.mayInteract((ServerLevel) level, hit.getBlockPos())
                && level.getBlockEntity(hit.getBlockPos()) instanceof HearthBlockEntity hearth) {
            hearth.kindle(projectile.getOwner());
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HearthBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != Hearths.HEARTH_ENTITY.get()) {
            return null;
        }
        if (level instanceof ServerLevel serverLevel) {
            return (l, p, s, e) -> {
                HearthBlockEntity hearth = (HearthBlockEntity) e;
                if (s.getValue(LIT)) {
                    hearth.cook(serverLevel, p, s, COOKING);
                } else {
                    hearth.cool();
                }
                HearthBlockEntity.serverTick(serverLevel, p, s, hearth);
            };
        }
        return state.getValue(LIT) || state.getValue(EMBERS) ? (l, p, s, e) -> {
            if (ChimneyBlock.above(l, p)) {
                ChimneyBlock.draw(l, p, s.getValue(LIT) ? DRAUGHT : EMBER_DRAUGHT);
            } else if (s.getValue(LIT)) {
                CampfireBlockEntity.particleTick(l, p, s, (HearthBlockEntity) e);
            }
        } : null;
    }
}
