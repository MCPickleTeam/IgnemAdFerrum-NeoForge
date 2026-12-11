package net.picklejar.ignemadferrum.timing.api;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.BiPredicate;
import java.util.function.Predicate;

import net.minecraft.world.entity.player.Player;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.TimerBinding;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;

/**
 * Public API for addon makers to register timer bindings.
 *
 * <h2>Usage Example</h2>
 * <pre>
 * // All blocks in a custom tag get the container timer (25 ticks)
 * TimerBindings.forBlockTag(
 *     TagKey.create(Block.BLOCK_TAG_KEY, Identifier.fromNamespaceAndPath("mymod", "timed_containers")),
 *     TimerClass.CONTAINER, 1.0
 * );
 *
 * // All items matching a predicate get the workstation timer
 * TimerBindings.forItem(
 *     TimerClass.WORKSTATION, 1.0,
 *     (stack, ctx) -> stack.getItem() instanceof MyCustomItem
 * );
 *
 * // All entities matching a predicate get the mount timer
 * TimerBindings.forEntity(
 *     TimerClass.MOUNT, 1.0,
 *     (entity, ctx) -> entity instanceof MyCustomMount
 * );
 * </pre>
 *
 * <h2>Tags for Addon Makers</h2>
 * Each {@link TimerClass} has programmatic tag keys:
 * <ul>
 *   <li>{@code iaf:timer/container} (blocks) — add your block to this tag via data pack</li>
 *   <li>{@code iaf:timer/container} (items) — add your item to this tag via data pack</li>
 *   <li>{@code iaf:timer/container} (entity types) — add your entity to this tag via data pack</li>
 * </ul>
 * No JSON files are shipped with IAF — addon makers create their own data packs.
 *
 * <h2>Config for Items Without Universal Interface</h2>
 * If an item has no detectable interface (like armor_stand or bone_meal),
 * add it to the {@code timedItems} section in {@code ignemadferrum/timing.yml}:
 * <pre>
 * timedItems:
 *   mymod:custom_item: iaf:place_block
 * </pre>
 *
 * @see TimerResolver
 * @see TimerClass
 */
public final class TimerBindings {

    private TimerBindings() {}

    // ==================== Block bindings ====================

    /**
     * Registers all blocks in the given tag to use the specified timer class.
     * This is the primary way for addon makers to add timer bindings via data packs.
     *
     * @param tag the block tag key (e.g., {@code TagKey.create(Block.BLOCK_TAG_KEY, Identifier.fromNamespaceAndPath("mymod", "my_tag"))})
     * @param timerClass the timer class (determines base duration and executor type)
     * @param multiplier duration multiplier (1.0 = normal, 0.5 = half, 2.0 = double)
     */
    public static void forBlockTag(TagKey<Block> tag, TimerClass timerClass, double multiplier) {
        TimerResolver.instance().addBindingByBlockTag(tag, timerClass, multiplier);
    }

    /**
     * Registers blocks matching the given predicate to use the specified timer class.
     *
     * @param timerClass the timer class
     * @param multiplier duration multiplier
     * @param predicate returns true if the block state should be timed
     */
    /** As {@link #forBlock}, tried before every other binding. */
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

    // ==================== Item bindings ====================

    /**
     * Registers all items in the given tag to use the specified timer class.
     *
     * @param tag the item tag key
     * @param timerClass the timer class
     * @param multiplier duration multiplier
     */
    public static void forItemTag(TagKey<Item> tag, TimerClass timerClass, double multiplier) {
        TimerResolver.instance().addBindingByItemTag(tag, timerClass, multiplier);
    }

    /**
     * Registers items matching the given predicate to use the specified timer class.
     *
     * @param timerClass the timer class
     * @param multiplier duration multiplier
     * @param predicate returns true if the item stack should be timed
     */
    public static void forItem(TimerClass timerClass, double multiplier, BiPredicate<ItemStack, InteractionContext> predicate) {
        TimerResolver.instance().addBinding(TimerBinding.builder()
                .target(timerClass)
                .multiplier(multiplier)
                .targetFilter((ctx, binding) -> {
                    if (ctx.stack().isEmpty()) return false;
                    return predicate.test(ctx.stack(), ctx);
                }).build());
    }

    // ==================== Entity bindings ====================

    /**
     * Registers all entity types in the given tag to use the specified timer class.
     *
     * @param tag the entity type tag key
     * @param timerClass the timer class
     * @param multiplier duration multiplier
     */
    public static void forEntityTypeTag(TagKey<EntityType<?>> tag, TimerClass timerClass, double multiplier) {
        TimerResolver.instance().addBindingByEntityTypeTag(tag, timerClass, multiplier);
    }

    /**
     * Registers entities matching the given predicate to use the specified timer class.
     *
     * @param timerClass the timer class
     * @param multiplier duration multiplier
     * @param predicate returns true if the entity should be timed
     */
    public static void forEntity(TimerClass timerClass, double multiplier, BiPredicate<net.minecraft.world.entity.Entity, InteractionContext> predicate) {
        TimerResolver.instance().addBinding(TimerBinding.builder()
                .target(timerClass)
                .multiplier(multiplier)
                .targetFilter((ctx, binding) -> {
                    if (!ctx.hasEntityTarget()) return false;
                    return predicate.test(ctx.targetEntity(), ctx);
                }).build());
    }

    // ==================== Exemptions ====================

    /**
     * Exempts a block from timing (vanilla behavior, no timer).
     *
     * @param blockTag the block tag key
     */
    public static void exemptBlock(TagKey<Block> blockTag) {
        TimerResolver.instance().exemptBlock(blockTag);
    }

    /**
     * Exempts an item from timing (vanilla behavior, no timer).
     *
     * @param itemTag the item tag key
     */
    public static void exemptItem(TagKey<Item> itemTag) {
        TimerResolver.instance().exemptItem(itemTag);
    }

    /**
     * Exempts an entity type from timing (vanilla behavior, no timer).
     *
     * @param entityTypeTag the entity type tag key
     */
    public static void exemptEntity(TagKey<EntityType<?>> entityTypeTag) {
        TimerResolver.instance().exemptEntity(entityTypeTag);
    }

    // ==================== Multipliers ====================

    /**
     * Sets a duration multiplier for a timer class.
     *
     * @param className the timer class name (e.g., "container", "workstation")
     * @param multiplier the multiplier (1.0 = normal, 0.5 = half, 2.0 = double)
     */
    public static void setClassMultiplier(String className, double multiplier) {
        TimerResolver.instance().setClassMultiplier(className, multiplier);
    }

    /**
     * Sets the global duration multiplier for all timers.
     *
     * @param multiplier the global multiplier
     */
    public static void setGlobalMultiplier(double multiplier) {
        TimerResolver.instance().setGlobalMultiplier(multiplier);
    }
}
