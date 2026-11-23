package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;

import static net.picklejar.ignemadferrum.timing.model.BlockPredicates.*;
import static net.picklejar.ignemadferrum.timing.model.EntityPredicates.*;

/**
 * Built-in timer bindings for IAF.
 *
 * Design principles:
 * 1. Use BlockEntity interfaces (Container, MenuProvider) for universal block detection —
 *    modded blocks that implement these interfaces are automatically detected.
 * 2. Use ItemAbility (NeoForge) for tools — hoe_till, shovel_flatten work with any modded tool.
 * 3. Use DataComponents for item exemptions — CONSUMABLE, BLOCKS_ATTACKS, KINETIC_WEAPON, INSTRUMENT.
 * 4. Use BlockTags for seeds/saplings — CROPS, SAPLINGS tags cover vanilla and modded plants.
 * 5. Use HangingEntityItem instanceof for hang — covers item frame, armor stand, painting.
 * 6. Avoid explicit item/block/entity IDs.
 *
 * Universal mechanisms used:
 * - Blocks: BlockEntity instanceof Container (containers), MenuProvider (workstations)
 * - Entities: EntityPredicates (Boat, Minecart, AbstractHorse, Shearable, etc.)
 * - Items: ItemAbility, DataComponents, DispensibleContainerItem, HangingEntityItem
 * - Tags: BlockTags.CROPS/SAPLINGS for plants, minecraft:beds for beds
 * - Empty addon tags: iaf:timer_target/milkable (for modded milkable entities)
 */
public class BuiltInBindings {

    /**
     * Registers all built-in bindings with the given resolver.
     * Order matters: more specific bindings first, general catch-alls last.
     */
    public static void registerAll(TimerResolver resolver) {
        // === Block bindings (via BlockEntity interfaces) ===

        // Containers: BlockEntity instanceof Container (chests, barrels, hoppers, dispensers, shulkers, ender chests)
        // Universal: any modded block with Container BlockEntity is detected automatically.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.CONTAINER)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    return isContainer(ctx.player().level(), ctx.targetPos());
                }).build());

        // Workstations: BlockEntity instanceof MenuProvider (enchanting, loom, cartography, brewing,
        // crafter, lectern, furnaces, anvils, grinders, crafting table, stonecutter, smithing table)
        // Universal: any modded block with MenuProvider BlockEntity is detected automatically.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.WORKSTATION)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    return isWorkstation(ctx.player().level(), ctx.targetPos());
                }).build());

        // Beds: BedBlock instanceof + minecraft:beds tag — universal
        resolver.addBinding(TimerBinding.builder().target(TimerClass.BED)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return isBed(state);
                }).build());

        // === Item-on-block bindings ===

        // Hoe tilling — ItemAbility works with any modded hoe
        resolver.addBinding(TimerBinding.builder().target(TimerClass.TILL)
                .itemAbility(Identifier.fromNamespaceAndPath("minecraft", "hoe_till"), (ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    UseOnContext useCtx = new UseOnContext(ctx.player(), ctx.hand(), ctx.hitResult());
                    return state.getToolModifiedState(useCtx, ItemAbilities.HOE_TILL, false) != null;
                }).build());

        // Shovel pathing — ItemAbility works with any modded shovel
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PATH)
                .itemAbility(Identifier.fromNamespaceAndPath("minecraft", "shovel_flatten"), (ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    UseOnContext useCtx = new UseOnContext(ctx.player(), ctx.hand(), ctx.hitResult());
                    return state.getToolModifiedState(useCtx, ItemAbilities.SHOVEL_FLATTEN, false) != null;
                }).build());

        // Entity placeables: HangingEntityItem (item frame, painting)
        // ArmorStandItem and other items without universal interface are handled by config timedItems.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HANG)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "hang"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    return InteractionPredicates.isHangingEntityItem(ctx.stack().getItem());
                }).build());

        // Spawn eggs — entity placeables (universal: DataComponents.ENTITY_DATA)
        // Only on blocks without BlockEntity (not on GUI blocks like chests/workstations)
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HANG)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "spawn_egg"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isSpawnEggItem(ctx.stack())) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    // Spawn eggs cannot be placed on blocks with BlockEntity (containers, workstations)
                    if (state.hasBlockEntity()) return false;
                    return true;
                }).build());

        // Seeds: only on blocks that can accept planting (farmland, soil, etc.)
        // Uses the same logic as InteractionContextFactory.canPlantOnBlock for consistency.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLANT)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "seeds"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    // Check if this is a seed item
                    boolean isSeed = ctx.stack().is(ItemTags.VILLAGER_PLANTABLE_SEEDS);
                    if (!isSeed && ctx.stack().getItem() instanceof BlockItem blockItem) {
                        isSeed = blockItem.getBlock().builtInRegistryHolder().is(BlockTags.CROPS);
                    }
                    if (!isSeed) return false;
                    // Check if the block can accept planting
                    return InteractionContextFactory.canPlantOnBlock(state);
                }).build());

        // Saplings: only on blocks that can accept planting (dirt, grass, etc.)
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLANT)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "saplings"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    // Check if this is a sapling item
                    boolean isSapling = ctx.stack().is(ItemTags.SAPLINGS);
                    if (!isSapling && ctx.stack().getItem() instanceof BlockItem blockItem) {
                        isSapling = blockItem.getBlock().builtInRegistryHolder().is(BlockTags.SAPLINGS);
                    }
                    if (!isSapling) return false;
                    // Check if the block can accept planting
                    return InteractionContextFactory.canPlantOnBlock(state);
                }).build());

        // Bone meal — handled by config timedItems (no universal interface)
        // The config entry "minecraft:bone_meal: iaf:bone_meal" provides the binding.

        // Harvest: empty hand on harvestable blocks (CropBlock at max age, SweetBerryBushBlock, etc.)
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HARVEST)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.stack().isEmpty()) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return InteractionContextFactory.isHarvestableBlock(state);
                }).build());

        // === Entity bindings ===

        // Mounts: handled server-side by MountMountHandler via EntityMountEvent.
        // No client-side binding needed — client reacts to ConfirmStartS2C for mount timers.

        // Shears on shearable entities (universal: canPerformAction(SHEARS_DIG))
        resolver.addBinding(TimerBinding.builder().target(TimerClass.SHEAR)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "shears"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isShearsItem(ctx.stack())) return false;
                    if (!ctx.hasEntityTarget()) return false;
                    return InteractionPredicates.isShearable(ctx.targetEntity());
                }).build());

        // Bucket on animals — empty buckets trigger the milk timer (cow, goat, mooshroom).
        // Animal is narrower than LivingEntity, reducing false positives.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.MILK)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bucket_milk"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isBucketItem(ctx.stack().getItem())) return false;
                    if (!ctx.hasEntityTarget()) return false;
                    return ctx.targetEntity() instanceof net.minecraft.world.entity.animal.Animal;
                }).build());

        // === Block placement ===

        // Bucket interactions: water, lava, powder snow
        // Only on blocks where the bucket can actually do something:
        // - Empty bucket: only on fluid blocks (water, lava, powder snow) for collecting
        // - Filled bucket: only if there's air above the target block face (for pouring)
        // If neither condition is met, the bucket cannot act — no timer.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.BUCKET)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bucket"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isBucketItem(ctx.stack().getItem())) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    // Check if the bucket is empty (can collect) or filled (can pour)
                    // NeoForge tag BUCKETS_EMPTY covers the empty bucket item
                    boolean isEmpty = ctx.stack().is(Tags.Items.BUCKETS_EMPTY);
                    if (isEmpty) {
                        // Empty bucket — only on fluid blocks (water, lava, powder snow)
                        return state.getFluidState().getType() != net.minecraft.world.level.material.Fluids.EMPTY;
                    } else {
                        // Filled bucket — only if there's air above the target block face (for pouring)
                        if (ctx.hitResult() instanceof BlockHitResult hit) {
                            BlockPos above = ctx.targetPos().relative(hit.getDirection());
                            BlockState aboveState = ctx.player().level().getBlockState(above);
                            if (aboveState.isAir()) return true;
                        }
                        return false;
                    }
                }).build());

        // Place block: any BlockItem placed on a block face.
        // Placed after specific bindings (seeds, saplings, bone_meal, hang, bucket) so they take priority.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLACE_BLOCK)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "place_block"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!(ctx.stack().getItem() instanceof BlockItem)) return false;
                    // Exclude buckets (DispensibleContainerItem) — they have their own BUCKET timer class
                    if (ctx.stack().getItem() instanceof net.minecraft.world.item.DispensibleContainerItem) return false;
                    // Must have a block target
                    if (!ctx.hasBlockTarget()) return false;
                    return true;
                }).build());

        // === Exemptions ===

        // Items with their own use logic — exempt via getUseDuration (universal)
        // Covers: shield (72000), bow/crossbow (CONSUMABLE), trident (72000),
        // spyglass (CONSUMABLE), goat horn (CONSUMABLE), food (CONSUMABLE), potions (CONSUMABLE),
        // and any modded item with a use duration.
        resolver.exemptItemPredicate(BlockPredicates::isExempt);
    }
}
