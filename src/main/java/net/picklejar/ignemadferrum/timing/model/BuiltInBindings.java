package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DispensibleContainerItem;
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
 * modded blocks that implement these interfaces are automatically detected.
 * 2. Use ItemAbility (NeoForge) for tools - hoe_till, shovel_flatten work with any modded tool.
 * 3. Use DataComponents for item exemptions - CONSUMABLE, BLOCKS_ATTACKS, KINETIC_WEAPON, INSTRUMENT.
 * 4. Use BlockTags for seeds/saplings - CROPS, SAPLINGS tags cover vanilla and modded plants.
 * 5. Use HangingEntityItem instanceof for hang - covers item frame, armor stand, painting.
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

    // all builtin bindings. order matters, narrow first catch-alls last
    public static void registerAll(TimerResolver resolver) {
        // blocks

        // containers: BlockEntity is a Container (chests barrels hoppers shulkers...), modded ones too
        resolver.addBinding(TimerBinding.builder().target(TimerClass.CONTAINER)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    return isContainer(ctx.player().level(), ctx.targetPos());
                }).build());

        // workstations: BlockEntity is a MenuProvider (furnaces anvils loom brewing etc), modded too
        resolver.addBinding(TimerBinding.builder().target(TimerClass.WORKSTATION)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    return isWorkstation(ctx.player().level(), ctx.targetPos());
                }).build());

        // beds
        resolver.addBinding(TimerBinding.builder().target(TimerClass.BED)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return isBed(state);
                }).build());

        // item on block

        // hoe, any modded one through ItemAbility
        resolver.addBinding(TimerBinding.builder().target(TimerClass.TILL)
                .itemAbility(Identifier.fromNamespaceAndPath("minecraft", "hoe_till"), (ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    UseOnContext useCtx = new UseOnContext(ctx.player(), ctx.hand(), ctx.hitResult());
                    return state.getToolModifiedState(useCtx, ItemAbilities.HOE_TILL, false) != null;
                }).build());

        // shovel same
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PATH)
                .itemAbility(Identifier.fromNamespaceAndPath("minecraft", "shovel_flatten"), (ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    UseOnContext useCtx = new UseOnContext(ctx.player(), ctx.hand(), ctx.hitResult());
                    return state.getToolModifiedState(useCtx, ItemAbilities.SHOVEL_FLATTEN, false) != null;
                }).build());

        // frames and paintings. armor stand and co are in config timedItems
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HANG)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "hang"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    return InteractionPredicates.isHangingEntityItem(ctx.stack().getItem());
                }).build());

        // spawn eggs (ENTITY_DATA), not on blocks with a BlockEntity
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HANG)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "spawn_egg"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isSpawnEggItem(ctx.stack())) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    if (state.hasBlockEntity()) return false;
                    return true;
                }).build());

        // seeds only where they can be planted, same rule as InteractionContextFactory.canPlantOnBlock
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLANT)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "seeds"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    boolean isSeed = ctx.stack().is(ItemTags.VILLAGER_PLANTABLE_SEEDS);
                    if (!isSeed && ctx.stack().getItem() instanceof BlockItem blockItem) {
                        isSeed = blockItem.getBlock().defaultBlockState().is(BlockTags.CROPS);
                    }
                    if (!isSeed) return false;
                    return InteractionContextFactory.canPlantOnBlock(state);
                }).build());

        // saplings same
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLANT)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "saplings"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    boolean isSapling = ctx.stack().is(ItemTags.SAPLINGS);
                    if (!isSapling && ctx.stack().getItem() instanceof BlockItem blockItem) {
                        isSapling = blockItem.getBlock().defaultBlockState().is(BlockTags.SAPLINGS);
                    }
                    if (!isSapling) return false;
                    return InteractionContextFactory.canPlantOnBlock(state);
                }).build());

        // bone meal is in the config (minecraft:bone_meal: iaf:bone_meal)

        // empty hand harvest
        resolver.addBinding(TimerBinding.builder().target(TimerClass.HARVEST)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.stack().isEmpty()) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return InteractionContextFactory.isHarvestableBlock(state);
                }).build());

        // entities

        // mounts are server side, MountMountHandler. client just reacts to ConfirmStartS2C

        // shears (SHEARS_DIG)
        resolver.addBinding(TimerBinding.builder().target(TimerClass.SHEAR)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "shears"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isShearsItem(ctx.stack())) return false;
                    if (!ctx.hasEntityTarget()) return false;
                    return InteractionPredicates.isShearable(ctx.targetEntity());
                }).build());

        // empty bucket on cow/goat/mooshroom = milk. Animal so less false hits
        resolver.addBinding(TimerBinding.builder().target(TimerClass.MILK)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bucket_milk"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isBucketItem(ctx.stack().getItem())) return false;
                    if (!ctx.hasEntityTarget()) return false;
                    return ctx.targetEntity() instanceof Animal;
                }).build());

        // placing

        // buckets: empty only on fluids, full only with air on that face. else no timer
        resolver.addBinding(TimerBinding.builder().target(TimerClass.BUCKET)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bucket"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isBucketItem(ctx.stack().getItem())) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    // BUCKETS_EMPTY tag from neo
                    boolean isEmpty = InteractionPredicates.isEmptyBucket(ctx.stack());
                    if (isEmpty) {
                        return !state.getFluidState().isEmpty();
                    } else {
                        if (ctx.hitResult() instanceof BlockHitResult hit) {
                            BlockPos above = ctx.targetPos().relative(hit.getDirection());
                            BlockState aboveState = ctx.player().level().getBlockState(above);
                            if (aboveState.isAir()) return true;
                        }
                        return false;
                    }
                }).build());

        // any BlockItem on a face. after the specific ones so they win
        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLACE_BLOCK)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "place_block"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!(ctx.stack().getItem() instanceof BlockItem)) return false;
                    // buckets have their own class
                    if (ctx.stack().getItem() instanceof DispensibleContainerItem) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    return true;
                }).build());

        // exemptions

        // stuff with its own use (getUseDuration): shield bow crossbow trident spyglass horn food potions + modded
        resolver.exemptItemPredicate(BlockPredicates::isExempt);
    }
}
