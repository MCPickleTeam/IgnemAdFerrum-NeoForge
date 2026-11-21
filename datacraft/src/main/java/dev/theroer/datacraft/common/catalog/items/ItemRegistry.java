package dev.theroer.datacraft.common.catalog.items;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.theroer.datacraft.common.spec.ItemEntry;

/**
 * Central registry storing every {@link ItemEntry} definition.
 * Supports namespace-aware registration for addon mods.
 * Each item entry is associated with a namespace (mod id) for proper resource path generation.
 */
public final class ItemRegistry {
    private static final List<ItemEntry> ENTRIES = new ArrayList<>();
    private static final Map<String, ItemEntry> BY_ID = new LinkedHashMap<>();
    // Namespace -> list of item entries registered under that namespace
    private static final Map<String, List<ItemEntry>> BY_NAMESPACE = new LinkedHashMap<>();

    private ItemRegistry() {}

    public static void register(ItemDefinition definition) {
        register(definition.toItemEntry());
    }

    public static void register(ItemEntry entry) {
        if (BY_ID.putIfAbsent(entry.id(), entry) != null) {
            throw new IllegalStateException("Duplicate item id: " + entry.id());
        }
        ENTRIES.add(entry);
    }

    public static void registerCatalog(ItemDefinition[] definitions) {
        Arrays.stream(definitions).forEach(ItemRegistry::register);
    }

    /**
     * Register a catalog of items under a specific namespace (mod id).
     * Used by addon mods to register their own items with proper namespace separation.
     * @param namespace the mod id / namespace for these items (e.g. "iaf", "myaddon")
     * @param definitions array of item definitions to register
     */
    public static void registerCatalog(String namespace, ItemDefinition[] definitions) {
        for (ItemDefinition def : definitions) {
            ItemEntry entry = def.toItemEntry();
            if (BY_ID.putIfAbsent(entry.id(), entry) != null) {
                throw new IllegalStateException("Duplicate item id: " + entry.id());
            }
            ENTRIES.add(entry);
            BY_NAMESPACE.computeIfAbsent(namespace, k -> new ArrayList<>()).add(entry);
        }
    }

    public static List<ItemEntry> all() {
        return List.copyOf(ENTRIES);
    }

    /**
     * Get all item entries registered under a specific namespace.
     * @param namespace the mod id / namespace
     * @return list of item entries for this namespace
     */
    public static List<ItemEntry> allByNamespace(String namespace) {
        return List.copyOf(BY_NAMESPACE.getOrDefault(namespace, List.of()));
    }

    /**
     * Get all registered namespaces (mod ids).
     * @return list of namespace strings
     */
    public static List<String> namespaces() {
        return List.copyOf(BY_NAMESPACE.keySet());
    }

    public static ItemEntry get(String id) {
        return BY_ID.get(id);
    }
}
