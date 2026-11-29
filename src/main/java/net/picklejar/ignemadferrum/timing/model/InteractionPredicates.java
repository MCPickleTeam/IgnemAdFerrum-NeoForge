package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ItemAbilities;

import net.picklejar.ignemadferrum.common.config.ModConfigs;

import java.util.Map;

/**
 * Shared predicates for item and entity type checks.
 *
 * Consolidates checks that are used in both InteractionContextFactory (Kind determination)
 * and BuiltInBindings (timer binding resolution) to avoid duplication.
 *
 * Detection uses generic interfaces and tags rather than concrete content IDs.
 * For items without a universal interface (armor_stand, bone_meal), the config-based
 * timedItems map is used instead of instanceof.
 */
public final class InteractionPredicates {
    private static final TagKey<Item> EMPTY_BUCKETS = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath("c", "buckets/empty"));

    private InteractionPredicates() {}

    /**
     * Returns true if the item is listed in the config timedItems map.
     * This is for items without a universal interface (armor_stand, bone_meal, etc.)
     * that need to be timed on any useOn interaction regardless of target.
     */
    public static boolean isConfigTimedItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        String itemIdString = itemId.toString();
        Map<String, String> timedItems = ModConfigs.getTiming().getTimedItems();
        return timedItems.containsKey(itemIdString);
    }

    // ==================== Item checks ====================

    /**
     * Returns true if the item places a hanging entity (item frame, glow item frame, painting).
     * Note: ArmorStandItem does NOT extend HangingEntityItem in 26.1.2 — it extends Item directly.
     */
    public static boolean isHangingEntityItem(Item item) {
        return item instanceof HangingEntityItem;
    }

    /**
     * Returns true if the item stack is a spawn egg (has ENTITY_DATA component).
     * Universal mechanism: DataComponents.ENTITY_DATA.
     * Covers: vanilla spawn eggs and any modded item that uses ENTITY_DATA component.
     */
    public static boolean isSpawnEggItem(ItemStack stack) {
        return stack.has(DataComponents.ENTITY_DATA);
    }

    /**
     * Returns true if the item is a bucket-like item (can fill/empty fluids).
     * Universal mechanism: DispensibleContainerItem interface.
     * Covers: vanilla buckets (water, lava, powder snow, mob buckets) and
     * modded buckets that implement DispensibleContainerItem.
     */
    public static boolean isBucketItem(Item item) {
        return item instanceof net.minecraft.world.item.DispensibleContainerItem;
    }

    public static boolean isEmptyBucket(ItemStack stack) {
        return stack.is(EMPTY_BUCKETS);
    }

    /**
     * Returns true if the item stack can perform shears-like actions (dig, harvest, carve, disarm, trim).
     * Universal mechanism: canPerformAction(SHEARS_DIG) via IItemExtension.
     * Covers: vanilla shears and any modded item that registers shears abilities.
     */
    public static boolean isShearsItem(ItemStack stack) {
        return stack.canPerformAction(ItemAbilities.SHEARS_DIG);
    }

    // ==================== Entity checks ====================

    /**
     * Returns true if the entity can be sheared (vanilla Shearable interface).
     * Covers: sheep, snow golem, bogged, mooshroom.
     */
    public static boolean isShearable(Entity entity) {
        return entity instanceof net.minecraft.world.entity.Shearable;
    }
}
