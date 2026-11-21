package net.picklejar.ignemadferrum.common.catalog.blocks;

import java.util.List;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.blocks.BlockPresets;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.BlockEntry.DerivedShapeSpec;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import dev.theroer.datacraft.common.spec.ToolTier;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * Decorative/building blocks catalog.
 */
public final class BuildingBlocks {
    private BuildingBlocks() {}

    private static final CreativeTabEntry TAB_IAF_BLOCKS = CatalogTabs.BLOCKS_IAF;
    private static final CreativeTabEntry TAB_BUILDING_BLOCKS = CatalogTabs.BLOCKS_BUILDING;

    public enum Entry implements BlockDefinition {
        // red slate variants
        RED_SLATE("red_slate"),
        POLISHED_RED_SLATE("polished_red_slate"),
        RED_SLATE_BRICKS("red_slate_bricks", "minecraft:stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        RED_SLATE_TILES_BRICKS("red_slate_tiles_bricks", "minecraft:stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        MOSSY_RED_SLATE_BRICKS("mossy_red_slate_bricks", "minecraft:mossy_stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        // alabaster variants
        ALABASTER_BLOCK("alabaster_block"),
        POLISHED_ALABASTER("polished_alabaster"),
        ALABASTER_BRICKS("alabaster_bricks", "minecraft:stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        ALABASTER_TILES_BRICKS("alabaster_tiles_bricks", "minecraft:stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        CRACKED_ALABASTER_TILES_BRICKS("cracked_alabaster_tiles_bricks", "minecraft:cracked_stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        MOSSY_ALABASTER_BRICKS("mossy_alabaster_bricks", "minecraft:mossy_stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        // grey granite variants
        GREY_GRANITE("grey_granite"),
        POLISHED_GREY_GRANITE("polished_grey_granite"),
        GREY_GRANITE_BRICKS("grey_granite_bricks", "minecraft:stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        GREY_GRANITE_TILES_BRICKS("grey_granite_tiles_bricks", "minecraft:stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        MOSSY_GREY_GRANITE_BRICKS("mossy_grey_granite_bricks", "minecraft:mossy_stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),

        // autumn slate variants
        AUTUMN_SLATE("autumn_slate"),
        POLISHED_AUTUMN_SLATE("polished_autumn_slate"),
        AUTUMN_SLATE_BRICKS("autumn_slate_bricks", "minecraft:stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        AUTUMN_SLATE_TILES_BRICKS("autumn_slate_tiles_bricks", "minecraft:stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),
        MOSSY_AUTUMN_SLATE_BRICKS("mossy_autumn_slate_bricks", "minecraft:mossy_stone_bricks",
                ToolTier.STONE, 2.5f, 3.0f),

        QUAGMIRE("quagmire", "minecraft:clay", ToolTier.NONE, 0.5f, 0.5f),

        // wood column
        ROTTEN_LOG("rotten_log", "minecraft:oak_log", ToolTier.NONE, 2.0f, 3.0f),

        // stone columns
        ALABASTER_COLUMN("alabaster_column", "minecraft:quartz_pillar", ToolTier.NONE, 2.5f, 3.5f),
        RED_SLATE_COLUMN("red_slate_column", "minecraft:quartz_pillar", ToolTier.NONE, 2.5f, 3.5f),
        GREY_GRANITE_COLUMN("grey_granite_column", "minecraft:quartz_pillar", ToolTier.NONE, 2.5f, 3.5f),
        AUTUMN_SLATE_COLUMN("autumn_slate_column", "minecraft:quartz_pillar", ToolTier.NONE, 2.5f, 3.5f);

        private final String id;
        private final BlockEntry entry;

        Entry(String id) {
            this(id, "minecraft:stone", ToolTier.STONE, 3.0f, 4.0f);
        }

        Entry(String id, String baseBlockId, ToolTier toolTier, float hardness, float resistance) {
            this.id = id;
            BlockEntry.Builder builder = switch (id) {
                case "rotten_log" -> rottenLog(id, baseBlockId, toolTier, hardness, resistance);
                case "alabaster_column" -> column(id, baseBlockId, toolTier, hardness, resistance,
                        "alabaster_column", "alabaster_block");
                case "red_slate_column" -> column(id, baseBlockId, toolTier, hardness, resistance,
                        "red_slate_column", "red_slate");
                case "grey_granite_column" -> column(id, baseBlockId, toolTier, hardness, resistance,
                        "grey_granite_column", "grey_granite");
                case "autumn_slate_column" -> column(id, baseBlockId, toolTier, hardness, resistance,
                        "autumn_slate_column", "autumn_slate");
                default -> decorative(id, baseBlockId, toolTier, hardness, resistance);
            };
            if (isDecorative(id)) {
                if (isArtificialStone(id)) {
                    // Artificial stone (bricks, tiles, mossy, cracked): slab, stairs, wall, fence
                    builder.derivedShapes(DerivedShapeSpec.artificialStone(id));
                } else {
                    // Natural stone: slab, stairs, wall, fence, button, pressure_plate
                    builder.derivedShapes(DerivedShapeSpec.stoneLike(id));
                }
            }
            this.entry = withTabs(builder).build();
        }

        @Override
        public String id() { return id; }

        @Override
        public BlockEntry toEntry() { return entry; }

        private static boolean isDecorative(String id) {
            return !"quagmire".equals(id) && !"rotten_log".equals(id)
                    && !id.endsWith("_column");
        }

        /** Artificial stone blocks (bricks, tiles, mossy, cracked) — no button/plate/door/trapdoor. */
        private static boolean isArtificialStone(String id) {
            return id.contains("_bricks") || id.contains("_tiles");
        }
    }

    private static BlockEntry.Builder decorative(String id, String baseBlockId, ToolTier toolTier,
                                                 float hardness, float resistance) {
        return BlockPresets.decorative(id, baseBlockId, toolTier, hardness, resistance);
    }

    private static BlockEntry.Builder column(String id, String baseBlockId, ToolTier toolTier,
                                             float hardness, float resistance,
                                             String sideTexture, String endTexture) {
        return decorative(id, baseBlockId, toolTier, hardness, resistance)
                .texture(sideTexture)
                .pillarTextures(sideTexture, endTexture);
    }

    private static BlockEntry.Builder rottenLog(String id, String baseBlockId, ToolTier toolTier,
                                                float hardness, float resistance) {
        return BlockEntry.builder(id)
                .dropSelf()
                .strength(hardness, resistance)
                .baseBlock(baseBlockId)
                .needsTool(toolTier)
                .mineableWith(MineableTool.AXE)
                .blockTag(MineableTool.AXE.tagPath())
                .blockTag("minecraft:logs")
                .blockTag("minecraft:logs_that_burn")
                .flammable(5, 5)
                .pillarTextures();
    }

    private static BlockEntry.Builder chair(String id, String baseBlockId, float hardness, float resistance) {
        return BlockEntry.builder(id)
                .dropSelf()
                .strength(hardness, resistance)
                .baseBlock(baseBlockId)
                .mineableWith(MineableTool.AXE)
                .blockTag(MineableTool.AXE.tagPath());
    }

    private static BlockEntry.Builder withTabs(BlockEntry.Builder builder) {
        return builder
                .creativeTab(TAB_IAF_BLOCKS)
                .creativeTab(TAB_BUILDING_BLOCKS);
    }
}
