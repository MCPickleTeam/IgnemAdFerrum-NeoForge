package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
}
