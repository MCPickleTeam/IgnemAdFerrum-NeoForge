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
    /** Ores (every variant on every host rock) go in the mod's ores and metals tab. */
    private static final List<CreativeTabEntry> TABS = List.of(CatalogTabs.METALS_IAF);

    private OreBlocks() {
    }

    public enum Entry implements dev.theroer.datacraft.common.catalog.blocks.BlockDefinition {
        TIN_ORE("tin_ore", "iaf:stony_tin_ore", "iaf:tin_ingot"),
        POOR_TIN_ORE("poor_tin_ore", "iaf:small_stony_tin_ore", "iaf:tin_nugget"),
        SILVER_ORE("silver_ore", "iaf:stony_silver_ore", "iaf:silver_ingot"),
        POOR_SILVER_ORE("poor_silver_ore", "iaf:small_stony_silver_ore", "iaf:silver_nugget"),
        POOR_IRON_ORE("poor_iron_ore", "iaf:small_stony_iron_ore", "minecraft:iron_nugget"),
        POOR_COPPER_ORE("poor_copper_ore", "iaf:small_stony_copper_ore", "minecraft:copper_nugget"),
        POOR_GOLD_ORE("poor_gold_ore", "iaf:small_stony_gold_ore", "minecraft:gold_nugget");

        private final String id;
        /** What it gives when mined: stony ore (smithing). */
        private final String drop;
        private final String smeltResult;

        Entry(String id, String drop, String smeltResult) {
            this.id = id;
            this.drop = drop;
            this.smeltResult = smeltResult;
        }

        @NonNull public String id() { return id; }

        public BlockEntry toEntry() {
            BlockEntry.Builder builder = BlockPresets.ore(id)
                    .dropItem(drop);
            builder.creativeTabs(TABS);
            return builder.build();
        }
    }
}
