package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockPresets;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import lombok.NonNull;

import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;
import net.picklejar.ignemadferrum.common.catalog.items.RawOreItems;

import java.util.List;

/**
 * Catalog of ore blocks expressed as an enum for easy reuse.
 * Ores use BlockPresets.ore(id) without explicit hosts — they will be expanded
 * onto ALL registered ore hosts (vanilla + custom) at RegisterEvent via OreHostRegistry.
 */
public final class OreBlocks {
    private static final CreativeTabEntry TAB_IAF_ORES = CatalogTabs.ORES_IAF;
    private static final CreativeTabEntry TAB_NATURAL_BLOCKS = CatalogTabs.ORES_NATURAL;
    private static final List<CreativeTabEntry> TABS = List.of(TAB_IAF_ORES, TAB_NATURAL_BLOCKS);

    private OreBlocks() {
    }

    public enum Entry implements dev.theroer.datacraft.common.catalog.blocks.BlockDefinition {
        TIN_ORE("tin_ore", RawOreItems.Entry.RAW_TIN, "iaf:tin_ingot"),
        POOR_TIN_ORE("poor_tin_ore", RawOreItems.Entry.RAW_POOR_TIN, "iaf:tin_nugget"),
        SILVER_ORE("silver_ore", RawOreItems.Entry.RAW_SILVER, "iaf:silver_ingot"),
        POOR_SILVER_ORE("poor_silver_ore", RawOreItems.Entry.RAW_POOR_SILVER, "iaf:silver_nugget"),
        POOR_IRON_ORE("poor_iron_ore", RawOreItems.Entry.RAW_POOR_IRON, "minecraft:iron_nugget"),
        POOR_COPPER_ORE("poor_copper_ore", RawOreItems.Entry.RAW_POOR_COPPER, "minecraft:copper_nugget"),
        POOR_GOLD_ORE("poor_gold_ore", RawOreItems.Entry.RAW_POOR_GOLD, "minecraft:gold_nugget");

        private final String id;
        private final RawOreItems.Entry drop;
        private final String smeltResult;

        Entry(String id, RawOreItems.Entry drop, String smeltResult) {
            this.id = id;
            this.drop = drop;
            this.smeltResult = smeltResult;
        }

        @NonNull public String id() { return id; }

        public BlockEntry toEntry() {
            BlockEntry.Builder builder = BlockPresets.ore(id)
                    .creativeTabs(TABS)
                    .dropItem(drop.id())
                    .smelting(id, smeltResult, 0.7f, 200, 100);
            drop.applyCookingRecipes(builder);
            return builder.build();
        }
    }
}
