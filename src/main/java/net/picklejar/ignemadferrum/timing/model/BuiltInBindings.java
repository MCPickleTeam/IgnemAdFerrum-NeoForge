package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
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

        // Entity placeables: HangingEntityItem (item frame, painting) + ArmorStandItem (extends Item directly)
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HANG)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "hang"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    return InteractionPredicates.isHangingEntityItem(ctx.stack().getItem())
                        || InteractionPredicates.isArmorStandItem(ctx.stack().getItem());
                }).build());

        // Spawn eggs — entity placeables (universal: DataComponents.ENTITY_DATA)
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HANG)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "spawn_egg"), (ctx, binding) -> {
                    return !ctx.stack().isEmpty() && InteractionPredicates.isSpawnEggItem(ctx.stack());
                }).build());

        // Book on shelf/chiseled bookshelf — shelf (multiplier 2.0 for 20 ticks)
        // Uses ItemTags.BOOKSHELF_BOOKS for universal book detection.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.SHELF)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bookshelf_book"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!ctx.stack().is(ItemTags.BOOKSHELF_BOOKS)) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return isShelf(state);
                }).multiplier(2.0).build());

        // Seeds: BlockItem whose block is in BlockTags.CROPS — universal for modded crops
        // Also covers VILLAGER_PLANTABLE_SEEDS tag for items that are seeds but not BlockItem.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLANT)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "seeds"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    // Vanilla tag for seeds (wheat, beetroot, pumpkin, melon seeds)
                    if (ctx.stack().is(ItemTags.VILLAGER_PLANTABLE_SEEDS)) return true;
                    // BlockItem whose block is in CROPS tag (lily, torchflower, pitcher, modded crops)
                    if (ctx.stack().getItem() instanceof BlockItem blockItem) {
                        if (blockItem.getBlock().builtInRegistryHolder().is(BlockTags.CROPS)) return true;
                    }
                    return false;
                }).build());

        // Saplings: BlockItem whose block is in BlockTags.SAPLINGS — universal for modded saplings
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLANT)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "saplings"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    // Vanilla tag covers all vanilla and modded saplings
                    if (ctx.stack().is(ItemTags.SAPLINGS)) return true;
                    // BlockItem whose block is in SAPLINGS tag
                    if (ctx.stack().getItem() instanceof BlockItem blockItem) {
                        if (blockItem.getBlock().builtInRegistryHolder().is(BlockTags.SAPLINGS)) return true;
                    }
                    return false;
                }).build());

        // Bone meal
        resolver.addBinding(TimerBinding.builder().target(TimerClass.BONE_MEAL)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bone_meal"), (ctx, binding) -> {
                    return !ctx.stack().isEmpty() && InteractionPredicates.isBoneMealItem(ctx.stack().getItem());
                }).build());

        // Harvest: empty hand on harvestable blocks (CropBlock at max age, SweetBerryBushBlock, etc.)
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HARVEST)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.stack().isEmpty()) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return InteractionContextFactory.isHarvestableBlock(state);
                }).build());

        // === Entity bindings ===

        // Mounts: universal instanceof (Boat, Minecart, AbstractHorse, Llama, Camel, Pig, Strider).
        // Modded entities extending these classes are automatically detected.
        resolver.addBinding(TimerBinding.builder().target(TimerClass.MOUNT)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasEntityTarget()) return false;
                    return isMount(ctx.targetEntity());
                }).build());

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
        resolver.addBinding(TimerBinding.builder().target(TimerClass.BUCKET)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bucket"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isBucketItem(ctx.stack().getItem())) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    return true;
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
