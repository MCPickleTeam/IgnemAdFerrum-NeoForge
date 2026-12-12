package net.picklejar.ignemadferrum.timing.model;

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

/**
 * Factory for building InteractionContext instances.
 * Shared between server and client to ensure consistent Kind determination.
 *
 * Uses universal mechanisms:
 * - DataComponents for exemptions (CONSUMABLE, BLOCKS_ATTACKS, KINETIC_WEAPON, INSTRUMENT)
 * - BlockTags for seeds/saplings (CROPS, SAPLINGS)
 * - HangingEntityItem instanceof for hang (item frame, armor stand, painting)
 * - BlockEntity interfaces (Container, MenuProvider) for block classification
 *
 * The server uses this in BlockAdapter and EntityAdapter.
 * The client uses this in InteractionProgressBarRenderer to decide whether to intercept.
 */
public final class InteractionContextFactory {

    private InteractionContextFactory() {}

    // context for a block right click, null if no level.
    // item can do something to the block (tool, seeds, bucket) -> ITEM_ON_BLOCK, else BLOCK_USE. shift-click is vanillas business
    public static InteractionContext forBlockClick(
            Player player, InteractionHand hand, ItemStack stack,
            BlockPos pos, BlockHitResult hitResult) {
        
        if (player.level() == null) return null;

        InteractionContext.Kind kind;
        if (!stack.isEmpty()) {
            BlockState state = player.level().getBlockState(pos);
            UseOnContext useCtx = new UseOnContext(player, hand, hitResult);

            // tool abilities first (hoe, shovel)
            if (state.getToolModifiedState(useCtx, ItemAbilities.HOE_TILL, false) != null) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else if (state.getToolModifiedState(useCtx, ItemAbilities.SHOVEL_FLATTEN, false) != null) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else if (isItemOnBlockItem(stack, state, hitResult)) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else {
                kind = InteractionContext.Kind.BLOCK_USE;
            }
        } else {
            // empty hand harvest is BLOCK_USE, vanilla calls useWithoutItem (berry bush etc)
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

    // harvest by empty hand right click: berry bush, glow lichen, modded stuff with AGE.
    // NOT crops - wheat and co are broken, not clicked
    public static boolean isHarvestableBlock(BlockState state) {
        if (state.getBlock() instanceof CropBlock) {
            return false;
        }
        // bonemealable + AGE > 0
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

    // can this item act on THIS block. true = ITEM_ON_BLOCK, timer ends with item.useOn (buckets, spawn eggs, bone meal).
    // only true when it really fits, seeds on farmland not on a chest, or useOn runs on random blocks
    public static boolean isItemOnBlockItem(ItemStack item, BlockState state, BlockHitResult hitResult) {
        // seeds: only if the soil takes them
        if (item.is(ItemTags.VILLAGER_PLANTABLE_SEEDS)) {
            if (canPlantOnBlock(state)) return true;
        }
        if (item.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock().defaultBlockState().is(BlockTags.CROPS)) {
                if (canPlantOnBlock(state)) return true;
            }
        }

        // saplings same
        if (item.is(ItemTags.SAPLINGS)) {
            if (canPlantOnBlock(state)) return true;
        }
        if (item.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock().defaultBlockState().is(BlockTags.SAPLINGS)) {
                if (canPlantOnBlock(state)) return true;
            }
        }

        // config timedItems (armor stand, bone meal) without a common interface
        if (InteractionPredicates.isConfigTimedItem(item)) {
            if (state.getBlock() instanceof BonemealableBlock) return true;
            // armor stand and co on anything, they spawn an entity
            if (!(item.getItem() instanceof BoneMealItem)) return true;
        }

        // buckets: empty one only on fluids, full one goes through as BLOCK_USE and vanilla pours
        if (InteractionPredicates.isBucketItem(item.getItem())) {
            // BUCKETS_EMPTY tag from neo
            boolean isEmpty = InteractionPredicates.isEmptyBucket(item);
            if (isEmpty) {
                return !state.getFluidState().isEmpty();
            } else {
                // full: not ITEM_ON_BLOCK so a chest still opens and a wall gets the water. bucket binding still catches it
                return false;
            }
        }

        // spawn eggs on plain solid blocks only, not chests
        // getMenuProvider(null, null) NPEs, don't
        if (InteractionPredicates.isSpawnEggItem(item)) {
            // no level+pos here so can't look at the block entity.
            // cheap rule: no BlockEntity = ok for eggs
            BlockEntity be = null;
            if (!state.hasBlockEntity()) {
                return true;
            }
        }

        // frames, paintings (armor stand is in the config)
        if (InteractionPredicates.isHangingEntityItem(item.getItem())) return true;

        // shears on a crop: SHEARS_DIG + neo IShearable on blocks
        if (InteractionPredicates.isShearsItem(item)) {
            if (state.getBlock() instanceof IShearable) return true;
        }

        return false;
    }

    // can this soil take seeds or saplings. used here and in BuiltInBindings
    public static boolean canPlantOnBlock(BlockState state) {
        if (state.is(BlockTags.SUPPORTS_CROPS)) return true;
        if (state.is(BlockTags.SUPPORTS_VEGETATION)) return true;
        if (state.is(BlockTags.GRASS_BLOCKS)) return true;
        if (state.is(BlockTags.DIRT)) return true;
        // mangrove
        if (state.is(BlockTags.MUD)) return true;
        if (state.is(BlockTags.MOSS_BLOCKS)) return true;
        // fungi
        if (state.is(BlockTags.NYLIUM)) return true;
        // modded soil
        if (state.getBlock() instanceof BonemealableBlock) return true;
        return false;
    }

    // shears on shearable, bucket on an animal
    public static boolean isItemOnEntityItem(ItemStack item, Entity target) {
        if (InteractionPredicates.isShearsItem(item)) {
            return InteractionPredicates.isShearable(target);
        }

        // empty bucket on cow/goat/mooshroom = milk timer. Animal not LivingEntity, less false hits
        if (InteractionPredicates.isBucketItem(item.getItem())) {
            return target instanceof Animal;
        }

        return false;
    }
}
