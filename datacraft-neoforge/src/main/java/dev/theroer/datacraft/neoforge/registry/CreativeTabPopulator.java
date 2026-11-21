package dev.theroer.datacraft.neoforge.registry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

final class CreativeTabPopulator {
    private final String defaultNamespace;
    private final Map<ResourceKey<CreativeModeTab>, List<TabContent>> contents = new LinkedHashMap<>();

    CreativeTabPopulator(String defaultNamespace) {
        this.defaultNamespace = Objects.requireNonNull(defaultNamespace, "defaultNamespace");
    }

    void add(CreativeTabEntry entry, Supplier<? extends ItemLike> supplier) {
        if (entry == null || supplier == null) {
            return;
        }
        Identifier tabLocation = parse(entry.tabId());
        ResourceKey<CreativeModeTab> key = ResourceKey.create(Registries.CREATIVE_MODE_TAB, tabLocation);
        contents.computeIfAbsent(key, __ -> new ArrayList<>()).add(new TabContent(entry, supplier));
    }

    void populate(BuildCreativeModeTabContentsEvent event) {
        List<TabContent> tabContents = contents.get(event.getTabKey());
        if (tabContents == null || tabContents.isEmpty()) {
            return;
        }
        tabContents.forEach(content -> {
            ItemLike item = content.itemSupplier().get();
            if (item != null) {
                event.accept(item);
            }
        });
    }

    private Identifier parse(String value) {
        if (value == null || value.isBlank()) {
            return Identifier.fromNamespaceAndPath(defaultNamespace, "unknown");
        }
        return value.contains(":")
                ? Identifier.parse(value)
                : Identifier.fromNamespaceAndPath(defaultNamespace, value);
    }

    private record TabContent(CreativeTabEntry entry, Supplier<? extends ItemLike> itemSupplier) {}
}
