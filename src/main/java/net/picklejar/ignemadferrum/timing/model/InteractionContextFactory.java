package net.picklejar.ignemadferrum.timing.model;

import net.picklejar.ignemadferrum.wood.Woodwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.ItemAbilities;

public final class InteractionContextFactory {
    private InteractionContextFactory() {}

    public static InteractionContext forBlockClick(
            Player player, InteractionHand hand, ItemStack stack,
            BlockPos pos, BlockHitResult hitResult) {
        
        if (player.level() == null) return null;

        InteractionContext.Kind kind;
        if (!stack.isEmpty()) {
            BlockState state = player.level().getBlockState(pos);
            UseOnContext useCtx = new UseOnContext(player, hand, hitResult);

            if (state.getToolModifiedState(useCtx, ItemAbilities.HOE_TILL, false) != null) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else if (state.getToolModifiedState(useCtx, ItemAbilities.SHOVEL_FLATTEN, false) != null) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else if (Woodwork.hews(useCtx) || isItemOnBlockItem(stack, state, hitResult)) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else {
                kind = InteractionContext.Kind.BLOCK_USE;
            }
        } else {
            kind = InteractionContext.Kind.BLOCK_USE;
        }

        return new InteractionContext(
                kind, player, hand, stack.copy(),
                pos, hitResult, null);
    }

    public static InteractionContext forEntityClick(
            Player player, InteractionHand hand, ItemStack stack,
            Entity target) {
        
        InteractionContext.Kind kind;
        if (!stack.isEmpty()) {
            if (isItemOnEntityItem(stack, target)) {
                kind = InteractionContext.Kind.ENTITY_ITEM;
            } else {
                kind = InteractionContext.Kind.ENTITY_USE;
            }
        } else {
            kind = InteractionContext.Kind.ENTITY_USE;
        }

        return new InteractionContext(
                kind, player, hand, stack.copy(),
                null, null, target);
    }

    public static boolean isHarvestableBlock(BlockState state) {
        if (state.getBlock() instanceof CropBlock) {
            return false;
        }
        if (state.getBlock() instanceof BonemealableBlock) {
            for (IntegerProperty prop : 
                new IntegerProperty[]{
                    BlockStateProperties.AGE_1,
                    BlockStateProperties.AGE_2,
                    BlockStateProperties.AGE_3,
                    BlockStateProperties.AGE_5,
                    BlockStateProperties.AGE_7
                }) {
                if (state.hasProperty(prop) && state.getValue(prop) > 0) return true;
            }
        }
        return false;
    }

    public static boolean isItemOnBlockItem(ItemStack item, BlockState state, BlockHitResult hitResult) {
        if (item.is(ItemTags.VILLAGER_PLANTABLE_SEEDS)) {
            if (canPlantOnBlock(state)) return true;
        }
        if (item.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock().defaultBlockState().is(BlockTags.CROPS)) {
                if (canPlantOnBlock(state)) return true;
            }
        }

        if (item.is(ItemTags.SAPLINGS)) {
            if (canPlantOnBlock(state)) return true;
        }
        if (item.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock().defaultBlockState().is(BlockTags.SAPLINGS)) {
                if (canPlantOnBlock(state)) return true;
            }
        }

        if (InteractionPredicates.isConfigTimedItem(item)) {
            if (state.getBlock() instanceof BonemealableBlock) return true;
            if (!(item.getItem() instanceof BoneMealItem)) return true;
        }

        if (InteractionPredicates.isBucketItem(item.getItem())) {
            boolean isEmpty = InteractionPredicates.isEmptyBucket(item);
            if (isEmpty) {
                return !state.getFluidState().isEmpty();
            } else {
                return false;
            }
        }

        if (InteractionPredicates.isSpawnEggItem(item)) {
            BlockEntity be = null;
            if (!state.hasBlockEntity()) {
                return true;
            }
        }

        if (InteractionPredicates.isHangingEntityItem(item.getItem())) return true;

        if (InteractionPredicates.isShearsItem(item)) {
            if (state.getBlock() instanceof IShearable) return true;
        }

        return false;
    }

    public static boolean canPlantOnBlock(BlockState state) {
        if (state.is(BlockTags.SUPPORTS_CROPS)) return true;
        if (state.is(BlockTags.SUPPORTS_VEGETATION)) return true;
        if (state.is(BlockTags.GRASS_BLOCKS)) return true;
        if (state.is(BlockTags.DIRT)) return true;
        if (state.is(BlockTags.MUD)) return true;
        if (state.is(BlockTags.MOSS_BLOCKS)) return true;
        if (state.is(BlockTags.NYLIUM)) return true;
        if (state.getBlock() instanceof BonemealableBlock) return true;
        return false;
    }

    public static boolean isItemOnEntityItem(ItemStack item, Entity target) {
        if (InteractionPredicates.isShearsItem(item)) {
            return InteractionPredicates.isShearable(target);
        }

        if (InteractionPredicates.isBucketItem(item.getItem())) {
            return target instanceof Animal;
        }

        return false;
    }
}
