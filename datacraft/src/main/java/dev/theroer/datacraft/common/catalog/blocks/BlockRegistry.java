package dev.theroer.datacraft.common.catalog.blocks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.BlockEntry.DerivedShapeSpec;

/**
 * Central registry storing every {@link BlockEntry} definition.
 * Supports namespace-aware registration for addon mods.
 * Each block entry is associated with a namespace (mod id) for proper resource path generation.
 */
public final class BlockRegistry {
    private static final List<BlockEntry> ENTRIES = new ArrayList<>();
    private static final Map<String, BlockEntry> BY_ID = new LinkedHashMap<>();
    // Namespace -> list of block entries registered under that namespace
    private static final Map<String, List<BlockEntry>> BY_NAMESPACE = new LinkedHashMap<>();

    private BlockRegistry() {
    }

    public static void register(BlockDefinition definition) {
        register(definition.toEntry());
    }

    public static void register(BlockEntry entry) {
        registerSingle(entry);
        if (entry.derivedShapes() != null) {
            entry.derivedShapes().forEach(spec -> registerSingle(derive(entry, spec)));
        }
    }

    public static void registerCatalog(BlockDefinition[] definitions) {
        Arrays.stream(definitions).forEach(BlockRegistry::register);
    }

    /**
     * Register a catalog of blocks under a specific namespace (mod id).
     * Used by addon mods to register their own blocks with proper namespace separation.
     * @param namespace the mod id / namespace for these blocks (e.g. "iaf", "myaddon")
     * @param definitions array of block definitions to register
     */
    public static void registerCatalog(String namespace, BlockDefinition[] definitions) {
        for (BlockDefinition def : definitions) {
            BlockEntry entry = def.toEntry();
            registerWithNamespace(namespace, entry);
        }
    }

    /**
     * Register a single block entry under a specific namespace.
     */
    private static void registerWithNamespace(String namespace, BlockEntry entry) {
        registerSingleWithNamespace(namespace, entry);
        if (entry.derivedShapes() != null) {
            entry.derivedShapes().forEach(spec -> registerSingleWithNamespace(namespace, derive(entry, spec)));
        }
    }

    public static List<BlockEntry> all() {
        return List.copyOf(ENTRIES);
    }

    /**
     * Get all block entries registered under a specific namespace.
     * @param namespace the mod id / namespace
     * @return list of block entries for this namespace
     */
    public static List<BlockEntry> allByNamespace(String namespace) {
        return List.copyOf(BY_NAMESPACE.getOrDefault(namespace, List.of()));
    }

    /**
     * Get all registered namespaces (mod ids).
     * @return list of namespace strings
     */
    public static List<String> namespaces() {
        return List.copyOf(BY_NAMESPACE.keySet());
    }

    public static BlockEntry get(String id) {
        return BY_ID.get(id);
    }

    private static void registerSingle(BlockEntry entry) {
        if (BY_ID.putIfAbsent(entry.id(), entry) != null) {
            throw new IllegalStateException("Duplicate block id: " + entry.id());
        }
        ENTRIES.add(entry);
    }

    private static void registerSingleWithNamespace(String namespace, BlockEntry entry) {
        if (BY_ID.putIfAbsent(entry.id(), entry) != null) {
            throw new IllegalStateException("Duplicate block id: " + entry.id());
        }
        ENTRIES.add(entry);
        BY_NAMESPACE.computeIfAbsent(namespace, k -> new ArrayList<>()).add(entry);
    }

    private static BlockEntry derive(BlockEntry base, DerivedShapeSpec spec) {
        String derivedId = base.id() + spec.suffix();
        BlockEntry.Builder builder = BlockEntry.builder(derivedId)
                .texture(spec.texture() != null && !spec.texture().isBlank() ? spec.texture() : base.texture())
                .shape(spec.shape())
                .baseBlock(base.getBaseBlockId())
                .strength(base.getHardness(), base.getResistance())
                .needsTool(base.getToolTier())
                .mineableWith(base.getMineableTools().toArray(new dev.theroer.datacraft.common.spec.MineableTool[0]))
                .dropSelf();

        base.getCreativeTabs().forEach(builder::creativeTab);
        base.getBlockTags().forEach(builder::blockTag);
        base.getItemTags().forEach(builder::itemTag);
        spec.blockTags().forEach(builder::blockTag);
        spec.itemTags().forEach(builder::itemTag);
        spec.craftingRecipes().forEach(builder::craftingRecipe);
        if (base.getFlammabilityIgnition() != null && base.getFlammabilityBurn() != null) {
            builder.flammable(base.getFlammabilityIgnition(), base.getFlammabilityBurn());
        }
        return builder.build();
    }
}
