package net.picklejar.ignemadferrum.timing.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import org.slf4j.LoggerFactory;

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

    public void addBinding(TimerBinding binding) {
        bindings.add(binding);
    }

    // tried before the rest (narrow case beats a broad one)
    public void addBindingFirst(TimerBinding binding) {
        priority.add(binding);
    }

    // before everything incl exemptions
    private final List<TimerBinding> priority = new ArrayList<>();

    // block tag binding, main way for addons via datapacks
    public void addBindingByBlockTag(TagKey<Block> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .blockTag(tag).multiplier(multiplier).build());
    }

    public void addBindingByItemTag(TagKey<Item> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .itemTag(tag).multiplier(multiplier).build());
    }

    public void addBindingByEntityTypeTag(TagKey<EntityType<?>> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .entityTypeTag(tag).multiplier(multiplier).build());
    }

    public void exemptBlock(Identifier id) {
        exemptBlockIds.add(id);
    }

    public void exemptBlock(TagKey<Block> tag) {
        exemptBlockTags.add(tag);
    }

    public void exemptItem(Identifier id) {
        exemptItemIds.add(id);
    }

    public void exemptItem(TagKey<Item> tag) {
        exemptItemTags.add(tag);
    }

    // exempt by predicate (getUseDuration and such)
    public void exemptItemPredicate(BiPredicate<ItemStack, Player> predicate) {
        exemptItemPredicates.add(predicate);
    }

    public void exemptEntity(Identifier id) {
        exemptEntityIds.add(id);
    }

    public void exemptEntity(TagKey<EntityType<?>> tag) {
        exemptEntityTags.add(tag);
    }

    public void setClassMultiplier(String className, double multiplier) {
        configClassMultipliers.put(className, multiplier);
    }

    // by target id
    public void setTargetMultiplier(String targetId, double multiplier) {
        configTargetMultipliers.put(targetId, multiplier);
    }

    public void setGlobalMultiplier(double multiplier) {
        this.globalMultiplier = multiplier;
    }

    public Map<String, Double> getClassMultipliers() {
        return configClassMultipliers;
    }

    public Map<String, Double> getTargetMultipliers() {
        return configTargetMultipliers;
    }

    public double getGlobalMultiplier() {
        return globalMultiplier;
    }

    // null = vanilla. order: exemption, config timedItems, addon tags (iaf:timer/<class>), builtin bindings, nothing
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
        if (isExempt(context)) {
            return null;
        }

        // timedItems (armor stand, bone meal)
        TimerResolution configResult = resolveByConfigTimedItem(context);
        if (configResult != null) return configResult;

        // addon tags
        TimerResolution tagResult = resolveByTag(context);
        if (tagResult != null) return tagResult;

        for (TimerBinding binding : bindings) {
            if (binding.matches(context)) {
                TimerClass timerClass = binding.getTimerClass();
                int baseTicks = timerClass.getBaseTicks();

                // multipliers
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

        return null;  // vanilla
    }

    // item in config timedItems = timed on any useOn whatever the target
    private TimerResolution resolveByConfigTimedItem(InteractionContext context) {
        if (context.stack().isEmpty()) return null;

        Item item = context.stack().getItem();
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        String itemIdString = itemId.toString();

        Map<String, String> timedItems = ModConfigs.getTiming().getTimedItems();
        String timerClassId = timedItems.get(itemIdString);
        if (timerClassId == null) return null;

        TimerClass timerClass = TimerClass.getById(Identifier.tryParse(timerClassId));
        if (timerClass == null) {
            LoggerFactory.getLogger(TimerResolver.class)
                    .warn("Unknown timer class '{}' for timed item '{}'", timerClassId, itemIdString);
            return null;
        }

        return createResolution(timerClass, 1.0);
    }

    // in any iaf:timer/<class> tag? main thing for addons
    private TimerResolution resolveByTag(InteractionContext context) {
        for (TimerClass timerClass : TimerClass.values()) {
            if (context.hasBlockTarget()) {
                var blockState = context.player().level().getBlockState(context.targetPos());
                if (blockState.is(timerClass.getBlockTag())) {
                    return createResolution(timerClass, 1.0);
                }
            }
            if (!context.stack().isEmpty() && context.stack().is(timerClass.getItemTag())) {
                return createResolution(timerClass, 1.0);
            }
            if (context.hasEntityTarget()) {
                var entity = context.targetEntity();
                if (entity.typeHolder().is(timerClass.getEntityTypeTag())) {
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
            Identifier blockId = BuiltInRegistries.BLOCK.getKey(blockState.getBlock());
            if (exemptBlockIds.contains(blockId)) return true;
            for (TagKey<Block> tag : exemptBlockTags) {
                if (blockState.is(tag)) return true;
            }
        }
        if (!context.stack().isEmpty()) {
            Item item = context.stack().getItem();
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            if (exemptItemIds.contains(itemId)) return true;
            for (TagKey<Item> tag : exemptItemTags) {
                if (context.stack().is(tag)) return true;
            }
            for (BiPredicate<ItemStack, Player> predicate : exemptItemPredicates) {
                if (predicate.test(context.stack(), context.player())) return true;
            }
        }
        if (context.hasEntityTarget()) {
            Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(context.targetEntity().getType());
            if (exemptEntityIds.contains(entityId)) return true;
        }
        return false;
    }

    public record TimerResolution(TimerClass timerClass, double multiplier, int ticks) {
    }
}
