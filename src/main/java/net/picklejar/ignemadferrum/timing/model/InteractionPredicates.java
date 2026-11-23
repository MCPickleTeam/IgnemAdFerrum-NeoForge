package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ArmorStandItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.HangingEntityItem;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * Shared predicates for item and entity type checks.
 *
 * Consolidates checks that are used in both InteractionContextFactory (Kind determination)
 * and BuiltInBindings (timer binding resolution) to avoid duplication.
 *
 * All checks use instanceof or interfaces — no explicit IDs or tags.
 */
public final class InteractionPredicates {

    private InteractionPredicates() {}

    // ==================== Item checks ====================

    /**
     * Returns true if the item places a hanging entity (item frame, glow item frame, painting).
     * Note: ArmorStandItem does NOT extend HangingEntityItem in 26.1.2 — it extends Item directly.
     */
    public static boolean isHangingEntityItem(net.minecraft.world.item.Item item) {
        return item instanceof HangingEntityItem;
    }

    /**
     * Returns true if the item is an armor stand.
     * ArmorStandItem extends Item directly, not HangingEntityItem.
     */
    public static boolean isArmorStandItem(net.minecraft.world.item.Item item) {
        return item instanceof ArmorStandItem;
    }

    /**
     * Returns true if the item stack is a spawn egg (has ENTITY_DATA component).
     * Universal mechanism: DataComponents.ENTITY_DATA.
     * Covers: vanilla spawn eggs and any modded item that uses ENTITY_DATA component.
     */
    public static boolean isSpawnEggItem(net.minecraft.world.item.ItemStack stack) {
        return stack.has(DataComponents.ENTITY_DATA);
    }

    /**
     * Returns true if the item is bone meal.
     */
    public static boolean isBoneMealItem(net.minecraft.world.item.Item item) {
        return item instanceof BoneMealItem;
    }

    /**
     * Returns true if the item is a bucket-like item (can fill/empty fluids).
     * Universal mechanism: DispensibleContainerItem interface.
     * Covers: vanilla buckets (water, lava, powder snow, mob buckets) and
     * modded buckets that implement DispensibleContainerItem.
     */
    public static boolean isBucketItem(net.minecraft.world.item.Item item) {
        return item instanceof net.minecraft.world.item.DispensibleContainerItem;
    }

    /**
     * Returns true if the item stack can perform shears-like actions (dig, harvest, carve, disarm, trim).
     * Universal mechanism: canPerformAction(SHEARS_DIG) via IItemExtension.
     * Covers: vanilla shears and any modded item that registers shears abilities.
     */
    public static boolean isShearsItem(net.minecraft.world.item.ItemStack stack) {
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
