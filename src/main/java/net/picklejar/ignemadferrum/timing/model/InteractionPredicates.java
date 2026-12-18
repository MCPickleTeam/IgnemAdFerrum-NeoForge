package net.picklejar.ignemadferrum.timing.model;

import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.IShearable;
import net.minecraft.world.item.DispensibleContainerItem;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ItemAbilities;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

public final class InteractionPredicates {
    private static final TagKey<Item> EMPTY_BUCKETS = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath("c", "buckets/empty"));

    private InteractionPredicates() {}

    public static boolean isConfigTimedItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        String itemIdString = itemId.toString();
        Map<String, String> timedItems = ModConfigs.getTiming().getTimedItems();
        return timedItems.containsKey(itemIdString);
    }

    public static boolean isHangingEntityItem(Item item) {
        return item instanceof HangingEntityItem;
    }

    public static boolean isSpawnEggItem(ItemStack stack) {
        return stack.has(DataComponents.ENTITY_DATA);
    }

    public static boolean isBucketItem(Item item) {
        return item instanceof DispensibleContainerItem;
    }

    public static boolean isEmptyBucket(ItemStack stack) {
        return stack.is(EMPTY_BUCKETS);
    }

    public static boolean isShearsItem(ItemStack stack) {
        return stack.canPerformAction(ItemAbilities.SHEARS_DIG);
    }

    public static boolean isShearable(Entity entity) {
        return entity instanceof IShearable;
    }
}
