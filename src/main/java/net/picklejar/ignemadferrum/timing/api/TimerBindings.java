package net.picklejar.ignemadferrum.timing.api;

import java.util.function.BiPredicate;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.TimerBinding;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;

public final class TimerBindings {
    private TimerBindings() {}

    public static void forBlockTag(TagKey<Block> tag, TimerClass timerClass, double multiplier) {
        TimerResolver.instance().addBindingByBlockTag(tag, timerClass, multiplier);
    }

    public static void forBlockFirst(TimerClass timerClass, double multiplier, BiPredicate<BlockState, InteractionContext> predicate) {
        TimerResolver.instance().addBindingFirst(TimerBinding.builder()
                .target(timerClass)
                .multiplier(multiplier)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return predicate.test(state, ctx);
                }).build());
    }

    public static void forBlock(TimerClass timerClass, double multiplier, BiPredicate<BlockState, InteractionContext> predicate) {
        TimerResolver.instance().addBinding(TimerBinding.builder()
                .target(timerClass)
                .multiplier(multiplier)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasBlockTarget()) return false;
                    BlockState state = ctx.player().level().getBlockState(ctx.targetPos());
                    return predicate.test(state, ctx);
                }).build());
    }

    public static void forItemTag(TagKey<Item> tag, TimerClass timerClass, double multiplier) {
        TimerResolver.instance().addBindingByItemTag(tag, timerClass, multiplier);
    }

    public static void forItem(TimerClass timerClass, double multiplier, BiPredicate<ItemStack, InteractionContext> predicate) {
        TimerResolver.instance().addBinding(TimerBinding.builder()
                .target(timerClass)
                .multiplier(multiplier)
                .targetFilter((ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    return predicate.test(ctx.stack(), ctx);
                }).build());
    }

    public static void forEntityTypeTag(TagKey<EntityType<?>> tag, TimerClass timerClass, double multiplier) {
        TimerResolver.instance().addBindingByEntityTypeTag(tag, timerClass, multiplier);
    }

    public static void forEntity(TimerClass timerClass, double multiplier, BiPredicate<Entity, InteractionContext> predicate) {
        TimerResolver.instance().addBinding(TimerBinding.builder()
                .target(timerClass)
                .multiplier(multiplier)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasEntityTarget()) return false;
                    return predicate.test(ctx.targetEntity(), ctx);
                }).build());
    }

    public static void exemptBlock(TagKey<Block> blockTag) {
        TimerResolver.instance().exemptBlock(blockTag);
    }

    public static void exemptItem(TagKey<Item> itemTag) {
        TimerResolver.instance().exemptItem(itemTag);
    }

    public static void exemptEntity(TagKey<EntityType<?>> entityTypeTag) {
        TimerResolver.instance().exemptEntity(entityTypeTag);
    }

    public static void setClassMultiplier(String className, double multiplier) {
        TimerResolver.instance().setClassMultiplier(className, multiplier);
    }

    public static void setGlobalMultiplier(double multiplier) {
        TimerResolver.instance().setGlobalMultiplier(multiplier);
    }
}
