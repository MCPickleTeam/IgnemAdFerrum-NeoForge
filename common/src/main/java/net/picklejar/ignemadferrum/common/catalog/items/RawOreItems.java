package net.picklejar.ignemadferrum.common.catalog.items;

import java.util.List;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry.Builder;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec.ItemStackSpec;
import dev.theroer.datacraft.common.spec.ItemEntry;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * Catalog of raw ore items (raw tin, raw silver, raw_poor_*, etc.).
 */
public final class RawOreItems {
    private RawOreItems() {}

    private static final List<CreativeTabEntry> TABS = List.of(
            CatalogTabs.METALS_IAF,
            CatalogTabs.INGREDIENTS_VANILLA);

    public enum Entry implements ItemDefinition {
        RAW_TIN("raw_tin", "iaf:tin_ingot", 0.7f, 200, 100),
        RAW_SILVER("raw_silver", "iaf:silver_ingot", 0.7f, 200, 100),
        RAW_POOR_TIN("raw_poor_tin", "iaf:tin_nugget", 0.1f, 100, 50),
        RAW_POOR_SILVER("raw_poor_silver", "iaf:silver_nugget", 0.1f, 100, 50),
        RAW_POOR_COPPER("raw_poor_copper", "minecraft:copper_nugget", 0.1f, 100, 50),
        RAW_POOR_IRON("raw_poor_iron", "minecraft:iron_nugget", 0.1f, 100, 50),
        RAW_POOR_GOLD("raw_poor_gold", "minecraft:gold_nugget", 0.1f, 100, 50);

        private final String id;
        private final String smeltResult;
        private final float exp;
        private final int smeltTime;
        private final int blastTime;

        Entry(String id, String smeltResult, float exp, int smeltTime, int blastTime) {
            this.id = id;
            this.smeltResult = smeltResult;
            this.exp = exp;
            this.smeltTime = smeltTime;
            this.blastTime = blastTime;
        }

        public String id() { return id; }
        public ItemStackSpec stack(int count) {
            return new ItemStackSpec(id, count);
        }

        public ItemStackSpec stack() {
            return stack(1);
        }

        public void applyCookingRecipes(Builder builder) {
            // ore is not smelted in a furnace: it goes through the bloomery and the anvil (smithing)
        }

        @Override public ItemEntry toItemEntry() {
            return new ItemEntry(id, id, false, TABS, List.of("iaf:raw_materials"));
        }
    }
}
