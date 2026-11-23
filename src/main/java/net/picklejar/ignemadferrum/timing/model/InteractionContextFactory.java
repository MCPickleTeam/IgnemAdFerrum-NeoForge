package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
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

    /**
     * Build an InteractionContext for a block right-click event.
     * Returns null if the context cannot be built (e.g., missing level).
     */
    public static InteractionContext forBlockClick(
            Player player, InteractionHand hand, net.minecraft.world.item.ItemStack stack,
            BlockPos pos, BlockHitResult hitResult) {
        
        if (player.level() == null) return null;

        InteractionContext.Kind kind;
        if (!stack.isEmpty()) {
            BlockState state = player.level().getBlockState(pos);
            UseOnContext useCtx = new UseOnContext(player, hand, hitResult);

            // Check tool abilities first
            if (state.getToolModifiedState(useCtx, ItemAbilities.HOE_TILL, false) != null) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else if (state.getToolModifiedState(useCtx, ItemAbilities.SHOVEL_FLATTEN, false) != null) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else if (isItemOnBlockItem(stack, state)) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else {
                kind = InteractionContext.Kind.BLOCK_USE;
            }
        } else {
            // Empty hand — harvest uses BLOCK_USE because vanilla calls useWithoutItem(), not item.useOn().
            // For example, SweetBerryBushBlock.useWithoutItem() drops berries and reduces age.
            kind = InteractionContext.Kind.BLOCK_USE;
        }

        return new InteractionContext(
                kind, player, hand, stack.copy(),
                pos, hitResult, null);
    }

    /**
     * Build an InteractionContext for an entity interaction event.
     */
    public static InteractionContext forEntityClick(
            Player player, InteractionHand hand, net.minecraft.world.item.ItemStack stack,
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

    /**
     * Check if a block is harvestable with empty hand right-click.
     * Only blocks that actually respond to right-click with item drops.
     *
     * Important: CropBlock (wheat, carrots, potatoes, beetroots) is NOT included
     * because it is harvested by breaking, not by right-click.
     *
     * Covers: SweetBerryBushBlock (AGE_3 > 1), GlowLichenBlock (AGE_5 > 0),
     * and any modded block with AGE property that drops items on right-click.
     */
    public static boolean isHarvestableBlock(BlockState state) {
        // Blocks with AGE property that are harvested by right-click (berry bushes, etc.)
        // CropBlock is excluded — it's harvested by breaking, not right-click.
        if (state.getBlock() instanceof net.minecraft.world.level.block.CropBlock) {
            return false;
        }
        // SweetBerryBushBlock, GlowLichenBlock, and similar — BonemealableBlock with AGE property > 0
        if (state.getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock) {
            for (net.minecraft.world.level.block.state.properties.IntegerProperty prop : 
                new net.minecraft.world.level.block.state.properties.IntegerProperty[]{
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_1,
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_2,
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_3,
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_5,
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_7
                }) {
                if (state.hasProperty(prop) && state.getValue(prop) > 0) return true;
            }
        }
        return false;
    }

    /**
     * Check if an item can act on a block (item-on-block interaction).
     * Uses universal mechanisms: item tags, item abilities, and block filters.
     * 
     * Items that return true here will have Kind = ITEM_ON_BLOCK, so the timer completion
     * will use item.useOn() instead of useWithoutItem(). This is essential for items like
     * buckets (filling/emptying), spawn eggs (spawning entities), and bone meal.
     */
    public static boolean isItemOnBlockItem(net.minecraft.world.item.ItemStack item, BlockState state) {
        // Seeds — vanilla tag + BlockTags.CROPS for BlockItem whose block is a crop
        if (item.is(ItemTags.VILLAGER_PLANTABLE_SEEDS)) return true;
        if (item.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock().builtInRegistryHolder().is(BlockTags.CROPS)) return true;
        }

        // Saplings — vanilla tag + BlockTags.SAPLINGS for BlockItem whose block is a sapling
        if (item.is(ItemTags.SAPLINGS)) return true;
        if (item.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock().builtInRegistryHolder().is(BlockTags.SAPLINGS)) return true;
        }

        // Bone meal
        if (InteractionPredicates.isBoneMealItem(item.getItem())) return true;

        // Buckets (water, lava, powder snow)
        if (InteractionPredicates.isBucketItem(item.getItem())) return true;

        // Spawn eggs — universal: DataComponents.ENTITY_DATA
        if (InteractionPredicates.isSpawnEggItem(item)) return true;

        // Wall hangables — HangingEntityItem (item_frame, painting) + ArmorStandItem (extends Item directly)
        if (InteractionPredicates.isHangingEntityItem(item.getItem())) return true;
        if (InteractionPredicates.isArmorStandItem(item.getItem())) return true;

        // Book on shelf — ItemTags.BOOKSHELF_BOOKS for universal book detection
        if (item.is(ItemTags.BOOKSHELF_BOOKS)) {
            if (BlockPredicates.isShelf(state)) return true;
        }

        // Shears on crop (harvest) — universal: canPerformAction(SHEARS_DIG) + NeoForge IShearable for BLOCKS
        if (InteractionPredicates.isShearsItem(item)) {
            if (state.getBlock() instanceof net.neoforged.neoforge.common.IShearable) return true;
        }

        return false;
    }

    /**
     * Check if an item is a known item-on-entity item (shears on shearable, bucket on living entity).
     * Uses universal mechanisms: instanceof checks and class hierarchy.
     */
    public static boolean isItemOnEntityItem(net.minecraft.world.item.ItemStack item, Entity target) {
        // Shears on shearable entities (universal: canPerformAction(SHEARS_DIG))
        if (InteractionPredicates.isShearsItem(item)) {
            return InteractionPredicates.isShearable(target);
        }

        // Bucket on animals — empty buckets on animals trigger the milk timer (cow, goat, mooshroom).
        // Animal is narrower than LivingEntity, reducing false positives.
        if (InteractionPredicates.isBucketItem(item.getItem())) {
            return target instanceof net.minecraft.world.entity.animal.Animal;
        }

        return false;
    }
}
