package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import net.minecraft.world.entity.player.Player;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

/**
 * Resolves timer bindings for interaction contexts.
 * Shared between server and client to avoid duplicate classification logic.
 *
 * Resolution order:
 * 1. Exemption (-1) for block/item/entity id or tag → null (vanilla behavior)
 * 2. Exact id match → binding
 * 3. Tag match → binding
 * 4. Item ability + target filter → binding
 * 5. No match → null (vanilla behavior)
 *
 * Duration formula: round(baseTicks × binding.multiplier × configClassMultiplier × configTargetMultiplier × globalMultiplier)
 */
public class TimerResolver {
    private static TimerResolver instance;

    public static TimerResolver instance() {
        if (instance == null) {
            instance = new TimerResolver();
            BuiltInBindings.registerAll(instance);
        }
        return instance;
    }

    private final List<TimerBinding> bindings = new ArrayList<>();
    private final List<Identifier> exemptBlockIds = new ArrayList<>();
    private final List<TagKey<Block>> exemptBlockTags = new ArrayList<>();
    private final List<Identifier> exemptItemIds = new ArrayList<>();
    private final List<TagKey<Item>> exemptItemTags = new ArrayList<>();
    private final List<Identifier> exemptEntityIds = new ArrayList<>();
    private final List<TagKey<EntityType<?>>> exemptEntityTags = new ArrayList<>();
    private final List<BiPredicate<ItemStack, Player>> exemptItemPredicates = new ArrayList<>();

    private final Map<String, Double> configClassMultipliers = new ConcurrentHashMap<>();
    private final Map<String, Double> configTargetMultipliers = new ConcurrentHashMap<>();
    private double globalMultiplier = 1.0;

    /**
     * Adds a timer binding.
     */
    public void addBinding(TimerBinding binding) {
        bindings.add(binding);
    }

    /** Adds a binding that is tried before all the others (a narrow case that must win over a broad one: a bench hewn from logs over stripping them). */
    public void addBindingFirst(TimerBinding binding) {
        priority.add(binding);
    }

    /** Bindings tried before everything, exemptions too (a narrow case over a broad exempt one). */
    private final List<TimerBinding> priority = new ArrayList<>();

    /**
     * Adds a block tag binding — all blocks in the tag get the given timer class.
     * This is the primary way for addon makers to add timer bindings via data packs.
     */
    public void addBindingByBlockTag(TagKey<Block> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .blockTag(tag).multiplier(multiplier).build());
    }

    /**
     * Adds an item tag binding — all items in the tag get the given timer class.
     */
    public void addBindingByItemTag(TagKey<Item> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .itemTag(tag).multiplier(multiplier).build());
    }

    /**
     * Adds an entity type tag binding — all entity types in the tag get the given timer class.
     */
    public void addBindingByEntityTypeTag(TagKey<EntityType<?>> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .entityTypeTag(tag).multiplier(multiplier).build());
    }

    /**
     * Adds a block exemption (vanilla behavior, no timer).
     */
    public void exemptBlock(Identifier id) {
        exemptBlockIds.add(id);
    }

    public void exemptBlock(TagKey<Block> tag) {
        exemptBlockTags.add(tag);
    }

    /**
     * Adds an item exemption (vanilla behavior, no timer).
     */
    public void exemptItem(Identifier id) {
        exemptItemIds.add(id);
    }

    public void exemptItem(TagKey<Item> tag) {
        exemptItemTags.add(tag);
    }

    /**
     * Adds an item exemption predicate (e.g., getUseDuration checks for universal item types).
     */
    public void exemptItemPredicate(BiPredicate<ItemStack, Player> predicate) {
        exemptItemPredicates.add(predicate);
    }

    /**
     * Adds an entity exemption (vanilla behavior, no timer).
     */
    public void exemptEntity(Identifier id) {
        exemptEntityIds.add(id);
    }

    public void exemptEntity(TagKey<EntityType<?>> tag) {
        exemptEntityTags.add(tag);
    }

    /**
     * Sets a config multiplier for a timer class.
     */
    public void setClassMultiplier(String className, double multiplier) {
        configClassMultipliers.put(className, multiplier);
    }

    /**
     * Sets a config multiplier for a target (block/item/entity id).
     */
    public void setTargetMultiplier(String targetId, double multiplier) {
        configTargetMultipliers.put(targetId, multiplier);
    }

    /**
     * Sets the global multiplier.
     */
    public void setGlobalMultiplier(double multiplier) {
        this.globalMultiplier = multiplier;
    }

    /**
     * Gets the class multipliers map.
     */
    public Map<String, Double> getClassMultipliers() {
        return configClassMultipliers;
    }

    /**
     * Gets the target multipliers map.
     */
    public Map<String, Double> getTargetMultipliers() {
        return configTargetMultipliers;
    }

    /**
     * Gets the global multiplier.
     */
    public double getGlobalMultiplier() {
        return globalMultiplier;
    }

    /**
     * Resolves the timer for the given interaction context.
     * Returns null if the interaction should use vanilla behavior (no timer).
     *
     * Resolution order:
     * 1. Exemption → null (vanilla behavior)
     * 2. Config timedItems check (items without universal interface)
     * 3. Addon tag check (iaf:timer/<class>) — highest priority for addon makers
     * 4. Built-in bindings (instanceof, ItemAbility, etc.)
     * 5. No match → null (vanilla behavior)
     */
    public TimerResolution resolve(InteractionContext context) {
        for (TimerBinding binding : priority) {
            if (binding.matches(context)) {
                TimerClass timerClass = binding.getTimerClass();
                double multiplier = binding.getMultiplier() * globalMultiplier;
                Double classMult = configClassMultipliers.get(timerClass.getId().getPath());
                if (classMult != null) {
                    multiplier *= classMult;
                }
                return new TimerResolution(timerClass, multiplier, Math.max(0, (int) Math.round(timerClass.getBaseTicks() * multiplier)));
            }
        }
        // Check exemptions first
        if (isExempt(context)) {
            return null;
        }

        // Check config timedItems — items without universal interface (armor_stand, bone_meal, etc.)
        TimerResolution configResult = resolveByConfigTimedItem(context);
        if (configResult != null) return configResult;

        // Check addon tags first — addon makers can add blocks/items/entities to iaf:timer/<class>
        TimerResolution tagResult = resolveByTag(context);
        if (tagResult != null) return tagResult;

        // Try to find a matching binding
        for (TimerBinding binding : bindings) {
            if (binding.matches(context)) {
                TimerClass timerClass = binding.getTimerClass();
                int baseTicks = timerClass.getBaseTicks();

                // Apply multipliers
                double multiplier = binding.getMultiplier();
                String className = timerClass.getId().getPath();
                Double classMult = configClassMultipliers.get(className);
                if (classMult != null) {
                    multiplier *= classMult;
                }
                multiplier *= globalMultiplier;

                int ticks = Math.max(0, (int)Math.round(baseTicks * multiplier));
                return new TimerResolution(timerClass, multiplier, ticks);
            }
        }

        return null; // No match — vanilla behavior
    }

    /**
     * Checks if the item in hand is listed in the config timedItems map.
     * This is for items without a universal interface (armor_stand, bone_meal, etc.)
     * that need to be timed on any useOn interaction regardless of target.
     */
    private TimerResolution resolveByConfigTimedItem(InteractionContext context) {
        if (context.stack().isEmpty()) return null;

        Item item = context.stack().getItem();
        Identifier itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        String itemIdString = itemId.toString();

        Map<String, String> timedItems = ModConfigs.getTiming().getTimedItems();
        String timerClassId = timedItems.get(itemIdString);
        if (timerClassId == null) return null;

        TimerClass timerClass = TimerClass.getById(Identifier.tryParse(timerClassId));
        if (timerClass == null) {
            org.slf4j.LoggerFactory.getLogger(TimerResolver.class)
                    .warn("Unknown timer class '{}' for timed item '{}'", timerClassId, itemIdString);
            return null;
        }

        return createResolution(timerClass, 1.0);
    }

    /**
     * Checks if the block, item, or entity belongs to any iaf:timer/<class> tag.
     * This is the primary expansion point for addon makers.
     */
    private TimerResolution resolveByTag(InteractionContext context) {
        for (TimerClass timerClass : TimerClass.values()) {
            // Check block tags
            if (context.hasBlockTarget()) {
                var blockState = context.player().level().getBlockState(context.targetPos());
                if (blockState.is(timerClass.getBlockTag())) {
                    return createResolution(timerClass, 1.0);
                }
            }
            // Check item tags
            if (!context.stack().isEmpty() && context.stack().is(timerClass.getItemTag())) {
                return createResolution(timerClass, 1.0);
            }
            // Check entity type tags
            if (context.hasEntityTarget()) {
                var entity = context.targetEntity();
                if (entity.getType().builtInRegistryHolder().is(timerClass.getEntityTypeTag())) {
                    return createResolution(timerClass, 1.0);
                }
            }
        }
        return null;
    }

    private TimerResolution createResolution(TimerClass timerClass, double bindingMultiplier) {
        int baseTicks = timerClass.getBaseTicks();
        double multiplier = bindingMultiplier;
        String className = timerClass.getId().getPath();
        Double classMult = configClassMultipliers.get(className);
        if (classMult != null) {
            multiplier *= classMult;
        }
        multiplier *= globalMultiplier;
        int ticks = Math.max(0, (int)Math.round(baseTicks * multiplier));
        return new TimerResolution(timerClass, multiplier, ticks);
    }

    private boolean isExempt(InteractionContext context) {
        if (context.hasBlockTarget()) {
            var blockState = context.player().level().getBlockState(context.targetPos());
            Identifier blockId = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(blockState.getBlock());
            if (exemptBlockIds.contains(blockId)) return true;
            for (TagKey<Block> tag : exemptBlockTags) {
                if (blockState.is(tag)) return true;
            }
        }
        if (!context.stack().isEmpty()) {
            Item item = context.stack().getItem();
            Identifier itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            if (exemptItemIds.contains(itemId)) return true;
            for (TagKey<Item> tag : exemptItemTags) {
                if (context.stack().is(tag)) return true;
            }
            for (BiPredicate<ItemStack, Player> predicate : exemptItemPredicates) {
                if (predicate.test(context.stack(), context.player())) return true;
            }
        }
        if (context.hasEntityTarget()) {
            Identifier entityId = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(context.targetEntity().getType());
            if (exemptEntityIds.contains(entityId)) return true;
        }
        return false;
    }

    /**
     * Result of timer resolution.
     */
    public record TimerResolution(TimerClass timerClass, double multiplier, int ticks) {
    }
}
