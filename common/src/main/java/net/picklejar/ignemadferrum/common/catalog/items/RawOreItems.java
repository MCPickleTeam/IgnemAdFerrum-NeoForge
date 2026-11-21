package net.picklejar.ignemadferrum.common.catalog.items;

import java.util.List;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.ItemPresets;
import dev.theroer.datacraft.common.spec.BlockEntry.Builder;
import dev.theroer.datacraft.common.spec.CookingRecipeSpec;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec.ItemStackSpec;
import dev.theroer.datacraft.common.spec.ItemEntry;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * Catalog of raw ore items (raw tin, raw silver, raw_poor_*, etc.).
 */
public final class RawOreItems {
    private RawOreItems() {}

    public enum Entry implements ItemDefinition {
        RAW_TIN("raw_tin", CookingRecipeSpecList.rawTin()),
        RAW_SILVER("raw_silver", CookingRecipeSpecList.rawSilver()),
        RAW_POOR_TIN("raw_poor_tin", CookingRecipeSpecList.rawPoorTin()),
        RAW_POOR_SILVER("raw_poor_silver", CookingRecipeSpecList.rawPoorSilver()),
        RAW_POOR_COPPER("raw_poor_copper", CookingRecipeSpecList.rawPoorCopper()),
        RAW_POOR_IRON("raw_poor_iron", CookingRecipeSpecList.rawPoorIron()),
        RAW_POOR_GOLD("raw_poor_gold", CookingRecipeSpecList.rawPoorGold());

        private final String id;
        private final List<CreativeTabEntry> tabs;
        private final List<String> itemTags;
        private final List<CookingRecipeSpec> cookingRecipes;

        Entry(String id, List<CookingRecipeSpec> cookingRecipes) {
            this(id, ingredientTabs(), List.of("iaf:raw_materials"), cookingRecipes);
        }

        Entry(String id, List<CreativeTabEntry> tabs, List<String> itemTags, List<CookingRecipeSpec> cookingRecipes) {
            this.id = id;
            this.tabs = tabs;
            this.itemTags = itemTags;
            this.cookingRecipes = cookingRecipes;
        }

        public String id() {
            return id;
        }

        public List<CreativeTabEntry> tabs() {
            return tabs;
        }

        public List<String> itemTags() {
            return itemTags;
        }

        public ItemStackSpec stack(int count) {
            return new ItemStackSpec(id, count);
        }

        public ItemStackSpec stack() {
            return stack(1);
        }

        public void applyCookingRecipes(Builder builder) {
            cookingRecipes.forEach(recipe -> builder.smelting(
                    recipe.input(),
                    recipe.result(),
                    recipe.experience(),
                    recipe.smeltTime(),
                    recipe.blastTime()));
        }

        @Override
        public ItemEntry toItemEntry() {
            return ItemPresets.material(id, id, itemTags, tabs);
        }
    }

    private static List<CreativeTabEntry> ingredientTabs() {
        return List.of(
                CatalogTabs.INGREDIENTS_IAF,
                CatalogTabs.INGREDIENTS_VANILLA);
    }

    private static final class CookingRecipeSpecList {
        private CookingRecipeSpecList() {}

        private static List<CookingRecipeSpec> rawTin() {
            return List.of(spec("raw_tin", "raw_tin", "iaf:tin_ingot", 0.7f, 200, 100));
        }

        private static List<CookingRecipeSpec> rawSilver() {
            return List.of(spec("raw_silver", "raw_silver", "iaf:silver_ingot", 0.7f, 200, 100));
        }

        private static List<CookingRecipeSpec> rawPoorTin() {
            return List.of(spec("raw_poor_tin", "raw_poor_tin", "iaf:tin_nugget", 0.1f, 100, 50));
        }

        private static List<CookingRecipeSpec> rawPoorSilver() {
            return List.of(spec("raw_poor_silver", "raw_poor_silver", "iaf:silver_nugget", 0.1f, 100, 50));
        }

        private static List<CookingRecipeSpec> rawPoorCopper() {
            return List.of(spec("raw_poor_copper", "raw_poor_copper", "minecraft:copper_nugget", 0.1f, 100, 50));
        }

        private static List<CookingRecipeSpec> rawPoorIron() {
            return List.of(spec("raw_poor_iron", "raw_poor_iron", "minecraft:iron_nugget", 0.1f, 100, 50));
        }

        private static List<CookingRecipeSpec> rawPoorGold() {
            return List.of(spec("raw_poor_gold", "raw_poor_gold", "minecraft:gold_nugget", 0.1f, 100, 50));
        }

        private static CookingRecipeSpec spec(String name, String input, String result,
                                              float exp, int smeltTime, int blastTime) {
            return new CookingRecipeSpec(name, input, result, exp, smeltTime, blastTime);
        }
    }
}
