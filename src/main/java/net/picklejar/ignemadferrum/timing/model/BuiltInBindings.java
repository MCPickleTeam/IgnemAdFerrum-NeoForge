package net.picklejar.ignemadferrum.timing.model;

import net.picklejar.ignemadferrum.wood.Woodwork;
import net.picklejar.ignemadferrum.wood.FirewoodBlock;
import net.picklejar.ignemadferrum.worldgen.GroundLitterBlock;
import net.picklejar.ignemadferrum.wood.ChoppingBlock;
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

public class BuiltInBindings {
    public static void registerAll(TimerResolver resolver) {
        resolver.addBindingFirst(TimerBinding.builder().target(TimerClass.CHOP)
                .targetFilter((ctx, binding) -> ctx.hasBlockTarget()
                        && ChoppingBlock.ready(ctx.player().level(), ctx.targetPos(), ctx.stack())).build());

        resolver.addBindingFirst(TimerBinding.builder().target(TimerClass.HEW)
                .targetFilter((ctx, binding) -> ctx.hasBlockTarget() && Woodwork.isAxe(ctx.stack())
                        && Woodwork.hews(new UseOnContext(ctx.player(), ctx.hand(), ctx.hitResult()))).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.GATHER)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget() || builds(ctx.stack()) || ctx.player().isSecondaryUseActive() && !ctx.stack().isEmpty()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return state.is(GATHERED) && !(state.getBlock() instanceof FirewoodBlock && ctx.stack().is(state.getBlock().asItem()))
                            && !(state.getBlock() instanceof GroundLitterBlock litter && litter.heaps(ctx.stack()));
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.CONTAINER)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    return isContainer(ctx.player().level(), ctx.targetPos());
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.WORKSTATION)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    return isWorkstation(ctx.player().level(), ctx.targetPos());
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.BED)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return isBed(state);
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.TILL)
                .itemAbility(Identifier.fromNamespaceAndPath("minecraft", "hoe_till"), (ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    UseOnContext useCtx = new UseOnContext(ctx.player(), ctx.hand(), ctx.hitResult());
                    return state.getToolModifiedState(useCtx, ItemAbilities.HOE_TILL, false) != null;
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.PATH)
                .itemAbility(Identifier.fromNamespaceAndPath("minecraft", "shovel_flatten"), (ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    UseOnContext useCtx = new UseOnContext(ctx.player(), ctx.hand(), ctx.hitResult());
                    return state.getToolModifiedState(useCtx, ItemAbilities.SHOVEL_FLATTEN, false) != null;
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.HANG)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "hang"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    return InteractionPredicates.isHangingEntityItem(ctx.stack().getItem());
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.HANG)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "spawn_egg"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isSpawnEggItem(ctx.stack())) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    if (state.hasBlockEntity()) return false;
                    return true;
                }).build());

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

        resolver.addBinding(TimerBinding.builder().target(TimerClass.HARVEST)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.stack().isEmpty()) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return InteractionContextFactory.isHarvestableBlock(state);
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.SHEAR)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "shears"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isShearsItem(ctx.stack())) return false;
                    if (!ctx.hasEntityTarget()) return false;
                    return InteractionPredicates.isShearable(ctx.targetEntity());
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.MILK)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bucket_milk"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isBucketItem(ctx.stack().getItem())) return false;
                    if (!ctx.hasEntityTarget()) return false;
                    return ctx.targetEntity() instanceof Animal;
                }).build());

        resolver.addBinding(TimerBinding.builder().target(TimerClass.BUCKET)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "bucket"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!InteractionPredicates.isBucketItem(ctx.stack().getItem())) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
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

        resolver.addBinding(TimerBinding.builder().target(TimerClass.PLACE_BLOCK)
                .itemAbility(Identifier.fromNamespaceAndPath("iaf", "place_block"), (ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    if (!(ctx.stack().getItem() instanceof BlockItem)) return false;
                    if (ctx.stack().getItem() instanceof DispensibleContainerItem) return false;
                    if (!ctx.hasBlockTarget()) return false;
                    return !ctx.player().level().getBlockState(ctx.targetPos()).hasBlockEntity();
                }).build());

        resolver.exemptItemPredicate(BlockPredicates::isExempt);
    }
}
