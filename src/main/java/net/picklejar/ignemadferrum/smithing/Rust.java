package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.common.catalog.items.MetalCatalog;
public final class Rust {
    private Rust() {
    }
    public static String rusted(String item) {
        MetalCatalog metal = MetalCatalog.ofItem(item);
        if (metal == null || metal.rustedFrom != null) {
            return item;
        }
        MetalCatalog rusted = null;
        for (MetalCatalog candidate : MetalCatalog.values()) {
            if (candidate.rustedFrom != null && (rusted == null || candidate.rustedFrom.equals(metal.id))) {
                rusted = candidate;
            }
        }
        if (rusted == null) {
            return item;
        }
        String result = "iaf:" + rusted.id + item.substring(4 + metal.id.length());
        return BuiltInRegistries.ITEM.containsKey(Identifier.parse(result)) ? result : item;
    }
    public static ItemStack migrate(ItemStack stack) {
        if (!Boolean.TRUE.equals(stack.get(Smithing.RUSTED.get()))) {
            return stack;
        }
        String id = rusted(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        ItemStack result = stack.transmuteCopy(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), stack.getCount());
        result.remove(Smithing.RUSTED.get());
        result.remove(DataComponents.ITEM_NAME);
        return result;
    }
}
