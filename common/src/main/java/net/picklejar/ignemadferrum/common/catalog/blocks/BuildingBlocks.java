package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockCatalogEntry;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.BlockType;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

import java.util.List;

/**
 * Decorative/building blocks catalog.
 * Each enum element carries only its data. BlockCatalogEntry handles registration.
 */
public final class BuildingBlocks {
    private BuildingBlocks() {}

    private static final CreativeTabEntry TAB_IAF_BLOCKS = CatalogTabs.BLOCKS_IAF;
    private static final CreativeTabEntry TAB_BUILDING_BLOCKS = CatalogTabs.BLOCKS_BUILDING;
    private static final List<CreativeTabEntry> TABS = List.of(TAB_IAF_BLOCKS, TAB_BUILDING_BLOCKS);

    public enum Entry implements BlockCatalogEntry.Data {
        // red slate variants
        RED_SLATE("red_slate", BlockType.NATURAL_STONE, true),
        POLISHED_RED_SLATE("polished_red_slate", BlockType.ARTIFICIAL_STONE),
        RED_SLATE_BRICKS("red_slate_bricks", BlockType.ARTIFICIAL_STONE),
        RED_SLATE_TILES_BRICKS("red_slate_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        MOSSY_RED_SLATE_BRICKS("mossy_red_slate_bricks", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        // alabaster variants
        ALABASTER_BLOCK("alabaster_block", BlockType.NATURAL_STONE, true),
        POLISHED_ALABASTER("polished_alabaster", BlockType.ARTIFICIAL_STONE),
        ALABASTER_BRICKS("alabaster_bricks", BlockType.ARTIFICIAL_STONE),
        ALABASTER_TILES_BRICKS("alabaster_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        CRACKED_ALABASTER_TILES_BRICKS("cracked_alabaster_tiles_bricks", BlockType.ARTIFICIAL_STONE, "minecraft:cracked_stone_bricks"),
        MOSSY_ALABASTER_BRICKS("mossy_alabaster_bricks", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        // grey granite variants
        GREY_GRANITE("grey_granite", BlockType.NATURAL_STONE, true),
        POLISHED_GREY_GRANITE("polished_grey_granite", BlockType.ARTIFICIAL_STONE),
        GREY_GRANITE_BRICKS("grey_granite_bricks", BlockType.ARTIFICIAL_STONE),
        GREY_GRANITE_TILES_BRICKS("grey_granite_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        MOSSY_GREY_GRANITE_BRICKS("mossy_grey_granite_bricks", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        // autumn slate variants
        AUTUMN_SLATE("autumn_slate", BlockType.NATURAL_STONE, true),
        POLISHED_AUTUMN_SLATE("polished_autumn_slate", BlockType.ARTIFICIAL_STONE),
        AUTUMN_SLATE_BRICKS("autumn_slate_bricks", BlockType.ARTIFICIAL_STONE),
        AUTUMN_SLATE_TILES_BRICKS("autumn_slate_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        MOSSY_AUTUMN_SLATE_BRICKS("mossy_autumn_slate_bricks", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),

        QUAGMIRE("quagmire", BlockType.SIMPLE, "minecraft:clay", ToolTier.NONE, 0.5f, 0.5f),
        ROTTEN_LOG("rotten_log", BlockType.LOG),

        // stone columns
        ALABASTER_COLUMN("alabaster_column", BlockType.COLUMN, "alabaster_column", "alabaster_block"),
        RED_SLATE_COLUMN("red_slate_column", BlockType.COLUMN, "red_slate_column", "red_slate"),
        GREY_GRANITE_COLUMN("grey_granite_column", BlockType.COLUMN, "grey_granite_column", "grey_granite"),
        AUTUMN_SLATE_COLUMN("autumn_slate_column", BlockType.COLUMN, "autumn_slate_column", "autumn_slate");

        private final String id;
        private final BlockType type;
        private final String baseBlock;
        private final ToolTier tier;
        private final float hardness;
        private final float resistance;
        private final boolean isOreHost;
        private final String sideTexture;
        private final String endTexture;

        Entry(String id, BlockType type) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), false, null, null);
        }

        Entry(String id, BlockType type, boolean isOreHost) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), isOreHost, null, null);
        }

        Entry(String id, BlockType type, String baseBlock) {
            this(id, type, baseBlock, type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), false, null, null);
        }

        Entry(String id, BlockType type, String baseBlock, ToolTier tier, float hardness, float resistance) {
            this(id, type, baseBlock, tier, hardness, resistance, false, null, null);
        }

        Entry(String id, BlockType type, String sideTexture, String endTexture) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), false, sideTexture, endTexture);
        }

        Entry(String id, BlockType type, String baseBlock, ToolTier tier, float hardness, float resistance,
              boolean isOreHost, String sideTexture, String endTexture) {
            this.id = id;
            this.type = type;
            this.baseBlock = baseBlock;
            this.tier = tier;
            this.hardness = hardness;
            this.resistance = resistance;
            this.isOreHost = isOreHost;
            this.sideTexture = sideTexture;
            this.endTexture = endTexture;
        }

        @Override public String id() { return id; }
        @Override public BlockType type() { return type; }
        @Override public String baseBlock() { return baseBlock; }
        @Override public ToolTier tier() { return tier; }
        @Override public float hardness() { return hardness; }
        @Override public float resistance() { return resistance; }
        @Override public boolean isOreHost() { return isOreHost; }
        @Override public String sideTexture() { return sideTexture; }
        @Override public String endTexture() { return endTexture; }

        public BlockEntry toEntry() {
            return BlockCatalogEntry.build(this, TABS);
        }
    }
}
