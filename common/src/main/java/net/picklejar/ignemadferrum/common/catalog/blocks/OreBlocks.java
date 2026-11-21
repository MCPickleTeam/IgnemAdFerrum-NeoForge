package net.picklejar.ignemadferrum.common.catalog.blocks;

import java.util.List;
import java.util.stream.Stream;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.blocks.BlockPresets;
import dev.theroer.datacraft.common.data.OverlayHostSpec;
import dev.theroer.datacraft.common.data.OverlayHosts;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import lombok.NonNull;

import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;
import net.picklejar.ignemadferrum.common.catalog.items.RawOreItems;

/**
 * Catalog of ore blocks expressed as an enum for easy reuse.
 */
public final class OreBlocks {
    private static final OverlayHostSpec RED_SLATE_HOST = OverlayHosts.custom(
            "red_slate_", "iaf:red_slate", "iaf:block/red_slate",
            "minecraft:stone_ore_replaceables");
    private static final OverlayHostSpec GREY_GRANITE_HOST = OverlayHosts.custom(
            "grey_granite_", "iaf:grey_granite", "iaf:block/grey_granite",
            "minecraft:stone_ore_replaceables");
    private static final List<OverlayHostSpec> ORE_HOSTS = Stream.concat(
            BlockPresets.DEFAULT_ORE_HOSTS.stream(),
            Stream.of(RED_SLATE_HOST, GREY_GRANITE_HOST)).toList();

    private static final CreativeTabEntry TAB_IAF_ORES = CatalogTabs.ORES_IAF;
    private static final CreativeTabEntry TAB_NATURAL_BLOCKS = CatalogTabs.ORES_NATURAL;

    private OreBlocks() {
    }

    public enum Entry implements BlockDefinition {
        TIN_ORE("tin_ore", RawOreItems.Entry.RAW_TIN, "iaf:tin_ingot"),
        POOR_TIN_ORE("poor_tin_ore", RawOreItems.Entry.RAW_POOR_TIN, "iaf:tin_nugget"),
        SILVER_ORE("silver_ore", RawOreItems.Entry.RAW_SILVER, "iaf:silver_ingot"),
        POOR_SILVER_ORE("poor_silver_ore", RawOreItems.Entry.RAW_POOR_SILVER, "iaf:silver_nugget"),
        POOR_IRON_ORE("poor_iron_ore", RawOreItems.Entry.RAW_POOR_IRON, "minecraft:iron_nugget"),
        POOR_COPPER_ORE("poor_copper_ore", RawOreItems.Entry.RAW_POOR_COPPER, "minecraft:copper_nugget"),
        POOR_GOLD_ORE("poor_gold_ore", RawOreItems.Entry.RAW_POOR_GOLD, "minecraft:gold_nugget");

        private final BlockEntry entry;

        Entry(String id, RawOreItems.Entry drop, String smeltResult) {
            BlockEntry.Builder builder = oreBuilder(id)
                    .dropItem(drop.id())
                    .smelting(id, smeltResult, 0.7f, 200, 100);
            drop.applyCookingRecipes(builder);
            this.entry = builder.build();
        }

        @Override
        public BlockEntry toEntry() {
            return entry;
        }

        public @NonNull String id() {
            return entry.id();
        }
    }

    private static BlockEntry.Builder oreBuilder(String id) {
        return BlockPresets.ore(id, ORE_HOSTS)
                .creativeTab(TAB_IAF_ORES)
                .creativeTab(TAB_NATURAL_BLOCKS);
    }
}
