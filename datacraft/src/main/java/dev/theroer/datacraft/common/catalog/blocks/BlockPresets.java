package dev.theroer.datacraft.common.catalog.blocks;

import java.util.List;

import dev.theroer.datacraft.common.data.OverlayHost;
import dev.theroer.datacraft.common.data.OverlayHostSpec;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import dev.theroer.datacraft.common.spec.ToolTier;

/**
 * Pre-built block entry presets for common block types.
 * Provides ore(), decorative(), and storage() builders with sensible defaults
 * for tool requirements, tags, strength, and drop behavior.
 */
public final class BlockPresets {
    /**
     * Default overlay hosts for overworld/nether/deepslate ores.
     */
    public static final List<OverlayHostSpec> DEFAULT_ORE_HOSTS = List.of(
            OverlayHost.STONE,
            OverlayHost.DIORITE,
            OverlayHost.GRANITE,
            OverlayHost.ANDESITE,
            OverlayHost.TUFF,
            OverlayHost.NETHERRACK,
            OverlayHost.BASALT,
            OverlayHost.DEEPSLATE);

    private BlockPresets() {
    }

    /**
     * Creates a builder for a standard ore: overlay variants, stone tier, pickaxe tags.
     */
    public static BlockEntry.Builder ore(String id) {
        return ore(id, DEFAULT_ORE_HOSTS);
    }

    public static BlockEntry.Builder ore(String id, List<OverlayHostSpec> hosts) {
        return BlockEntry.builder(id)
                .hosts(hosts)
                .strength(1.5f, 6.0f)
                .needsTool(ToolTier.STONE)
                .mineableWith(MineableTool.PICKAXE)
                .blockTag(MineableTool.PICKAXE.tagPath())
                .blockTag(needsToolTag(ToolTier.STONE));
    }

    /**
     * Creates a storage block builder (raw block style) with compression recipe.
     */
    public static BlockEntry.Builder storage(String id, String ingredientItemId) {
        return BlockEntry.builder(id)
                .dropSelf()
                .compressionFrom(ingredientItemId)
                .strength(5.0f, 6.0f)
                .baseBlock("minecraft:raw_iron_block")
                .needsTool(ToolTier.STONE)
                .mineableWith(MineableTool.PICKAXE)
                .blockTag(MineableTool.PICKAXE.tagPath())
                .blockTag(needsToolTag(ToolTier.STONE));
    }

    /**
     * Creates a decorative block builder with base block inheritance and tool requirements.
     */
    public static BlockEntry.Builder decorative(String id, String baseBlockId, ToolTier tier, float hardness,
            float resistance) {
        return BlockEntry.builder(id)
                .dropSelf()
                .baseBlock(baseBlockId)
                .strength(hardness, resistance)
                .needsTool(tier)
                .mineableWith(MineableTool.PICKAXE)
                .blockTag(MineableTool.PICKAXE.tagPath())
                .blockTag(needsToolTag(tier));
    }

    /**
     * Namespaced needs-* tool tag for a given tier (null for NONE).
     */
    public static String needsToolTag(ToolTier tier) {
        return switch (tier) {
            case NONE -> null;
            case STONE, IRON, DIAMOND -> "minecraft:needs_" + tier.name().toLowerCase() + "_tool";
        };
    }
}
