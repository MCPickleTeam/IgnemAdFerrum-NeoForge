package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.Tags;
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
     *
     * Logic: if the item can act on the block (tool ability, seeds, bucket, etc.) → ITEM_ON_BLOCK.
     * Otherwise → BLOCK_USE (open chest, use lever, etc.).
     * Shift-click priority is handled by vanilla on the client side, not here.
     */
    public static InteractionContext forBlockClick(
            Player player, InteractionHand hand, net.minecraft.world.item.ItemStack stack,
            BlockPos pos, BlockHitResult hitResult) {
        
        if (player.level() == null) return null;

        InteractionContext.Kind kind;
        if (!stack.isEmpty()) {
            BlockState state = player.level().getBlockState(pos);
            UseOnContext useCtx = new UseOnContext(player, hand, hitResult);

            // Check tool abilities first (hoe, shovel) — these always use ITEM_ON_BLOCK
            if (state.getToolModifiedState(useCtx, ItemAbilities.HOE_TILL, false) != null) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else if (state.getToolModifiedState(useCtx, ItemAbilities.SHOVEL_FLATTEN, false) != null) {
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else if (isItemOnBlockItem(stack, state, hitResult)) {
                // Item has specific behavior on blocks (seeds, bucket, spawn egg, bone meal, etc.)
                kind = InteractionContext.Kind.ITEM_ON_BLOCK;
            } else {
                // Default: block interaction (open chest, use lever, place block, etc.)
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
     * 
     * IMPORTANT: Only return true if the item can actually act on THIS specific block.
     * For example, seeds should only return true on farmland/soil, not on chests.
     * This prevents the timer from executing item.useOn() on wrong blocks.
     */
    public static boolean isItemOnBlockItem(net.minecraft.world.item.ItemStack item, BlockState state, BlockHitResult hitResult) {
        // Seeds — only if the block below can accept seeds (farmland, soul sand, etc.)
        if (item.is(ItemTags.VILLAGER_PLANTABLE_SEEDS)) {
            if (canPlantOnBlock(state)) return true;
        }
        if (item.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock().builtInRegistryHolder().is(BlockTags.CROPS)) {
                if (canPlantOnBlock(state)) return true;
            }
        }

        // Saplings — only if the block below can accept saplings (dirt, grass, etc.)
        if (item.is(ItemTags.SAPLINGS)) {
            if (canPlantOnBlock(state)) return true;
        }
        if (item.getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock().builtInRegistryHolder().is(BlockTags.SAPLINGS)) {
                if (canPlantOnBlock(state)) return true;
            }
        }

        // Config timedItems (armor_stand, bone_meal, etc.) — items without universal interface.
        // Bone meal only on bonemealable blocks; armor stand on any solid block.
        if (InteractionPredicates.isConfigTimedItem(item)) {
            // Bone meal — only on bonemealable blocks
            if (state.getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock) return true;
            // Armor stand and other config items — on any block (they place entities, not modify blocks)
            // Check if it's NOT bone meal (bone meal already handled above)
            String itemId = BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
            if (!itemId.equals("minecraft:bone_meal")) return true;
        }

        // Buckets (water, lava, powder snow) — only on blocks where the bucket can actually act:
        // - Empty bucket: fluid blocks (water, lava, powder snow) for collecting
        // - Filled bucket: let it pass through as BLOCK_USE — vanilla handles pouring logic
        if (InteractionPredicates.isBucketItem(item.getItem())) {
            // Check if the bucket is empty (can collect) or filled (can pour)
            // NeoForge tag BUCKETS_EMPTY covers the empty bucket item
            boolean isEmpty = item.is(Tags.Items.BUCKETS_EMPTY);
            if (isEmpty) {
                // Empty bucket — only on fluid blocks (water, lava, powder snow)
                return state.getFluidState().getType() != net.minecraft.world.level.material.Fluids.EMPTY;
            } else {
                // Filled bucket — don't mark as ITEM_ON_BLOCK. Let it be BLOCK_USE so that
                // on GUI blocks (chests, furnaces) the GUI opens, and on walls the bucket pours.
                // The bucket timer binding in BuiltInBindings will still catch it.
                return false;
            }
        }

        // Spawn eggs — only on solid blocks (not on GUI blocks like chests/workstations)
        // Use BlockEntity check instead of getMenuProvider(null, null) which causes NPE
        if (InteractionPredicates.isSpawnEggItem(item)) {
            // If the block has a BlockEntity that is a Container or MenuProvider, it's a GUI block
            // Spawn eggs should not use item.useOn on such blocks — the block interaction takes priority
            net.minecraft.world.level.block.entity.BlockEntity be = null;
            // We can't check BlockEntity here without Level+BlockPos, so use a simple heuristic:
            // spawn eggs work on any solid block that is not a container-like block
            // The actual spawn egg logic checks if the block is solid and not a GUI block
            // For safety, only allow spawn eggs on blocks without BlockEntity
            if (!state.hasBlockEntity()) {
                return true;
            }
        }

        // Wall hangables — HangingEntityItem (item_frame, painting)
        // ArmorStandItem is handled by config timedItems
        if (InteractionPredicates.isHangingEntityItem(item.getItem())) return true;

        // Shears on crop (harvest) — universal: canPerformAction(SHEARS_DIG) + NeoForge IShearable for BLOCKS
        if (InteractionPredicates.isShearsItem(item)) {
            if (state.getBlock() instanceof net.neoforged.neoforge.common.IShearable) return true;
        }

        return false;
    }

    /**
     * Check if a block can accept planting (seeds, saplings).
     * Uses universal mechanisms: BlockTags for soil types and BonemealableBlock for modded soil.
     * Called by both InteractionContextFactory and BuiltInBindings.
     */
    public static boolean canPlantOnBlock(BlockState state) {
        // Supports crops — farmland (seeds)
        if (state.is(BlockTags.SUPPORTS_CROPS)) return true;
        // Supports vegetation — substrate_overworld + farmland (seeds and saplings)
        if (state.is(BlockTags.SUPPORTS_VEGETATION)) return true;
        // Grass blocks — saplings and some seeds (grass_block, mycelium, podzol)
        if (state.is(BlockTags.GRASS_BLOCKS)) return true;
        // Dirt variants — saplings (dirt, coarse_dirt, rooted_dirt)
        if (state.is(BlockTags.DIRT)) return true;
        // Mud variants — mangrove saplings (mud, muddy_mangrove_roots)
        if (state.is(BlockTags.MUD)) return true;
        // Moss blocks — some saplings (moss_block, pale_moss_block)
        if (state.is(BlockTags.MOSS_BLOCKS)) return true;
        // Nylium — warped/crimson fungi
        if (state.is(BlockTags.NYLIUM)) return true;
        // Bonemealable blocks — modded soil that can grow plants
        if (state.getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock) return true;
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
