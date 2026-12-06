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

    private static final List<CreativeTabEntry> STONE_TABS = List.of(CatalogTabs.STONE_IAF, CatalogTabs.BLOCKS_BUILDING);
    private static final List<CreativeTabEntry> WOOD_TABS = List.of(CatalogTabs.WOOD_IAF, CatalogTabs.BLOCKS_BUILDING);
    private static final List<CreativeTabEntry> NATURE_TABS = List.of(CatalogTabs.NATURE_IAF, CatalogTabs.NATURAL_VANILLA);

    /** Each block in the tab of its kind: stone, wood (and what is made of it), or nature. */
    static List<CreativeTabEntry> tabsFor(BlockType type) {
        return switch (type.name()) {
            case "LOG", "PLANKS" -> WOOD_TABS;
            case "NATURAL_STONE", "ARTIFICIAL_STONE", "COLUMN" -> STONE_TABS;
            default -> NATURE_TABS;
        };
    }

    private record SaplingDrop(String itemId) {}
    /** BUDDING: the crystal block it grows; CRYSTAL: the shard item a full cluster drops. */
    private record Linked(String id) {}

    public enum Entry implements BlockCatalogEntry.Data {
        // red slate variants
        RED_SLATE("red_slate", BlockType.NATURAL_STONE, true),
        RED_SLATE_POLISHED("red_slate_polished", BlockType.ARTIFICIAL_STONE),
        RED_SLATE_BRICKS("red_slate_bricks", BlockType.ARTIFICIAL_STONE),
        RED_SLATE_TILES_BRICKS("red_slate_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        RED_SLATE_BRICKS_MOSSY("red_slate_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        // alabaster variants
        ALABASTER_BLOCK("alabaster_block", BlockType.NATURAL_STONE, true),
        ALABASTER_POLISHED("alabaster_polished", BlockType.ARTIFICIAL_STONE),
        ALABASTER_BRICKS("alabaster_bricks", BlockType.ARTIFICIAL_STONE),
        ALABASTER_TILES_BRICKS("alabaster_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        ALABASTER_TILES_BRICKS_CRACKED("alabaster_tiles_bricks_cracked", BlockType.ARTIFICIAL_STONE, "minecraft:cracked_stone_bricks"),
        ALABASTER_BRICKS_MOSSY("alabaster_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        // grey granite variants
        GREY_GRANITE("grey_granite", BlockType.NATURAL_STONE, true),
        GREY_GRANITE_POLISHED("grey_granite_polished", BlockType.ARTIFICIAL_STONE),
        GREY_GRANITE_BRICKS("grey_granite_bricks", BlockType.ARTIFICIAL_STONE),
        GREY_GRANITE_TILES_BRICKS("grey_granite_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        GREY_GRANITE_BRICKS_MOSSY("grey_granite_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        // autumn slate variants
        AUTUMN_SLATE("autumn_slate", BlockType.NATURAL_STONE, true),
        AUTUMN_SLATE_POLISHED("autumn_slate_polished", BlockType.ARTIFICIAL_STONE),
        AUTUMN_SLATE_BRICKS("autumn_slate_bricks", BlockType.ARTIFICIAL_STONE),
        AUTUMN_SLATE_TILES_BRICKS("autumn_slate_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        AUTUMN_SLATE_BRICKS_MOSSY("autumn_slate_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        // limestone variants
        LIMESTONE("limestone", BlockType.NATURAL_STONE, true),
        LIMESTONE_POLISHED("limestone_polished", BlockType.ARTIFICIAL_STONE),
        LIMESTONE_BRICKS("limestone_bricks", BlockType.ARTIFICIAL_STONE),
        LIMESTONE_BRICKS_MOSSY("limestone_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        LIMESTONE_TILES_BRICKS("limestone_tiles_bricks", BlockType.ARTIFICIAL_STONE),

        QUAGMIRE("quagmire", BlockType.QUICKSAND),
        CATTAIL("cattail", BlockType.WATER_BASED_PLANT),
        BULRUSH("bulrush", BlockType.WATER_BASED_PLANT),
        PONDWEED("pondweed", BlockType.SUBMERGED_PLANT),
        LAVENDER("lavender", BlockType.PLANT),
        FEATHER_GRASS("feather_grass", BlockType.PLANT),

        // salt flats
        SALT_SAND("salt_sand", BlockType.FALLING),
        SALT_SANDSTONE("salt_sandstone", BlockType.NATURAL_STONE, "minecraft:sandstone", ToolTier.NONE, 0.8f, 0.8f),
        SALT_SANDSTONE_BUDDING("salt_sandstone_budding", BlockType.BUDDING, new Linked("salt_crystal")),
        SALT_CRYSTAL("salt_crystal", BlockType.CRYSTAL, new Linked("salt_shard")),
        ROTTEN_LOG("rotten_log", BlockType.LOG),

        // tree logs, planks, and leaves
        ASPEN_LOG("aspen_log", BlockType.LOG),
        ASPEN_PLANKS("aspen_planks", BlockType.PLANKS),
        ASPEN_LEAVES("aspen_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:birch_sapling")),
        BAOBAB_LOG("baobab_log", BlockType.LOG),
        BAOBAB_PLANKS("baobab_planks", BlockType.PLANKS),
        BAOBAB_LEAVES("baobab_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:acacia_sapling")),
        CEDAR_LOG("cedar_log", BlockType.LOG),
        CEDAR_PLANKS("cedar_planks", BlockType.PLANKS),
        CEDAR_LEAVES("cedar_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:spruce_sapling")),
        CYPRESS_LOG("cypress_log", BlockType.LOG),
        CYPRESS_PLANKS("cypress_planks", BlockType.PLANKS),
        CYPRESS_LEAVES("cypress_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:spruce_sapling")),
        FIR_LOG("fir_log", BlockType.LOG),
        FIR_PLANKS("fir_planks", BlockType.PLANKS),
        FIR_LEAVES("fir_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:spruce_sapling")),
        LARCH_LOG("larch_log", BlockType.LOG),
        LARCH_PLANKS("larch_planks", BlockType.PLANKS),
        LARCH_LEAVES("larch_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:spruce_sapling")),
        MAHOGANY_LOG("mahogany_log", BlockType.LOG),
        MAHOGANY_PLANKS("mahogany_planks", BlockType.PLANKS),
        MAHOGANY_LEAVES("mahogany_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:jungle_sapling")),
        MANGROVE_LOG("mangrove_log", BlockType.LOG),
        MANGROVE_PLANKS("mangrove_planks", BlockType.PLANKS),
        MANGROVE_LEAVES("mangrove_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:mangrove_propagule")),
        MAPLE_LOG("maple_log", BlockType.LOG),
        MAPLE_PLANKS("maple_planks", BlockType.PLANKS),
        MAPLE_LEAVES("maple_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:oak_sapling")),
        PINE_LOG("pine_log", BlockType.LOG),
        PINE_PLANKS("pine_planks", BlockType.PLANKS),
        PINE_LEAVES("pine_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:spruce_sapling")),
        REDWOOD_LOG("redwood_log", BlockType.LOG),
        REDWOOD_PLANKS("redwood_planks", BlockType.PLANKS),
        REDWOOD_LEAVES("redwood_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:spruce_sapling")),
        WILLOW_LOG("willow_log", BlockType.LOG),
        WILLOW_PLANKS("willow_planks", BlockType.PLANKS),
        WILLOW_LEAVES("willow_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:oak_sapling")),
        OLIVE_LOG("olive_log", BlockType.LOG),
        OLIVE_PLANKS("olive_planks", BlockType.PLANKS),
        OLIVE_LEAVES("olive_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:oak_sapling")),
        PALM_LOG("palm_log", BlockType.LOG),
        PALM_PLANKS("palm_planks", BlockType.PLANKS),
        PALM_LEAVES("palm_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:jungle_sapling")),

        // stone columns
        ALABASTER_COLUMN("alabaster_column", BlockType.COLUMN, "alabaster_column", "alabaster_block"),
        RED_SLATE_COLUMN("red_slate_column", BlockType.COLUMN, "red_slate_column", "red_slate"),
        GREY_GRANITE_COLUMN("grey_granite_column", BlockType.COLUMN, "grey_granite_column", "grey_granite"),
        AUTUMN_SLATE_COLUMN("autumn_slate_column", BlockType.COLUMN, "autumn_slate_column", "autumn_slate"),
        LIMESTONE_COLUMN("limestone_column", BlockType.COLUMN, "limestone_column", "limestone");

        private final String id;
        private final BlockType type;
        private final String baseBlock;
        private final ToolTier tier;
        private final float hardness;
        private final float resistance;
        private final boolean isOreHost;
        private final String sideTexture;
        private final String endTexture;
        /** Leaves: sapling item; budding: crystal block; crystal: shard item. */
        private final String linkedId;

        Entry(String id, BlockType type) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), false, null, null, null);
        }

        Entry(String id, BlockType type, boolean isOreHost) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), isOreHost, null, null, null);
        }

        Entry(String id, BlockType type, String baseBlock) {
            this(id, type, baseBlock, type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), false, null, null, null);
        }

        Entry(String id, BlockType type, String baseBlock, ToolTier tier, float hardness, float resistance) {
            this(id, type, baseBlock, tier, hardness, resistance, false, null, null, null);
        }

        Entry(String id, BlockType type, SaplingDrop saplingDrop) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(), type.defaultHardness(), type.defaultResistance(),
                    false, null, null, saplingDrop.itemId());
        }

        Entry(String id, BlockType type, Linked linked) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(), type.defaultHardness(), type.defaultResistance(),
                    false, null, null, linked.id());
        }

        Entry(String id, BlockType type, String sideTexture, String endTexture) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), false, sideTexture, endTexture, null);
        }

        Entry(String id, BlockType type, String baseBlock, ToolTier tier, float hardness, float resistance,
              boolean isOreHost, String sideTexture, String endTexture, String linkedId) {
            this.id = id;
            this.type = type;
            this.baseBlock = baseBlock;
            this.tier = tier;
            this.hardness = hardness;
            this.resistance = resistance;
            this.isOreHost = isOreHost;
            this.sideTexture = sideTexture;
            this.endTexture = endTexture;
            this.linkedId = linkedId;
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
        @Override public String saplingDropItemId() { return linkedId; }
        @Override public String linkedId() { return linkedId; }

        public BlockEntry toEntry() {
            return BlockCatalogEntry.build(this, tabsFor(type));
        }
    }
}
