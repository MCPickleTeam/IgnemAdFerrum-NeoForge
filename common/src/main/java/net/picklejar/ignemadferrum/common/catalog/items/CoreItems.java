package net.picklejar.ignemadferrum.common.catalog.items;

import java.util.List;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.ItemPresets;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * Catalog of non-raw items (ingots, tools, etc.).
 */
public final class CoreItems {
    private static final CreativeTabEntry TAB_INGREDIENTS = CatalogTabs.INGREDIENTS_IAF;
    private static final CreativeTabEntry TAB_INGREDIENTS_VANILLA = CatalogTabs.INGREDIENTS_VANILLA;
    private static final CreativeTabEntry TAB_COMBAT = CatalogTabs.COMBAT_IAF;
    private static final CreativeTabEntry TAB_COMBAT_VANILLA = CatalogTabs.COMBAT_VANILLA;
    private static final CreativeTabEntry TAB_FOOD_VANILLA = CatalogTabs.FOOD_VANILLA;

    private CoreItems() {
    }

    public enum Entry implements ItemDefinition {
        STEEL_INGOT("steel_ingot"),
        STEEL_PLATE("steel_plate"),
        STEEL_CHAINS("steel_chains"),
        STEEL_WIRE("steel_wire"),
        STEEL_SPRING("steel_spring"),
        //
        IRON_CHAINS("iron_chains"),
        IRON_SPRING("iron_spring"),
        IRON_PLATE("iron_plate"),
        //
        IRON_MESSER("iron_messer", true, combatTabs()),
        STEEL_ZWIEHANDER("steel_zwiehander", true, combatTabs()),
        //
        COPPER_PLATE("copper_plate"),
        //
        TIN_INGOT("tin_ingot"),
        TIN_NUGGET("tin_nugget"),
        TIN_PLATE("tin_plate"),
        //
        SILVER_PLATE("silver_plate"),
        SILVER_INGOT("silver_ingot"),
        SILVER_NUGGET("silver_nugget"),
        //
        STEEL_ARMOR_PLATE("steel_armor_plate"),
        IRON_ARMOR_PLATE("iron_armor_plate"),
        DEFAULT_KEY("default_key"),
        //
        GOLD_PLATE("gold_plate"),
        //
        RIVETS("rivets"),
        //
        BLACK_STEEL_INGOT("black_steel_ingot"),
        BLACK_STEEL_PLATE("black_steel_plate"),
        BLACK_STEEL_ARMOR_PLATE("black_steel_armor_plate"),
        //
        FIBER_GREEN("fiber_green"),
        FIBER_DRIED("fiber_dried"),
        FIBER_TWINE("fiber_twine"),
        CORDAGE("cordage"),
        //FOOD
        CATTAIL_ROOT("cattail_root", false, List.of(
                new CreativeTabEntry("iaf:iaf_food_tab", true),
                new CreativeTabEntry("minecraft:food_and_drink")), new ItemEntry.FoodSpec(2, 0.2f, false)),
        CATTAIL_ROOT_COOKED("cattail_root_cooked", false, List.of(
                new CreativeTabEntry("iaf:iaf_food_tab", true),
                new CreativeTabEntry("minecraft:food_and_drink")), new ItemEntry.FoodSpec(5, 0.6f, false)),
        //BRICKS
        ALABASTER_BRICK("alabaster_brick"),
        ALABASTER_ROCK("alabaster_rock"),
        RED_SLATE_BRICK("red_slate_brick"),
        AUTUMN_SLATE_BRICK("autumn_slate_brick"),
        GREY_GRANITE_BRICK("grey_granite_brick");


        private final String id;
        private final String texture;
        private final boolean handheld;
        private final List<CreativeTabEntry> tabs;
        private final ItemEntry.FoodSpec food;

        Entry(String id) {
            this(id, false);
        }

        Entry(String id, boolean handheld) {
            this(id, id, handheld, materialTabs(), null);
        }

        Entry(String id, boolean handheld, List<CreativeTabEntry> tabs) {
            this(id, id, handheld, tabs, null);
        }

        Entry(String id, boolean handheld, List<CreativeTabEntry> tabs, ItemEntry.FoodSpec food) {
            this(id, id, handheld, tabs, food);
        }

        Entry(String id, String texture, boolean handheld) {
            this(id, texture, handheld, materialTabs(), null);
        }

        Entry(String id, String texture, boolean handheld, List<CreativeTabEntry> tabs, ItemEntry.FoodSpec food) {
            this.id = id;
            this.texture = texture;
            this.handheld = handheld;
            this.tabs = tabs;
            this.food = food;
        }

        @Override
        public ItemEntry toItemEntry() {
            if (handheld) {
                // Use default sword-like stats: +3 damage, -2.4 speed with IRON tier unless overridden later.
                return ItemPresets.weapon(id, texture, ToolTier.IRON, 3.0f, -2.4f, tabs);
            }
            // Food items should stay on food tabs, others go to ingredients.
            boolean isFood = tabs.stream().anyMatch(tab -> TAB_FOOD_VANILLA.tabId().equals(tab.tabId()));
            if (isFood) {
                return ItemPresets.food(id, texture, food, tabs);
            }
            return ItemPresets.material(id, texture, tabs);
        }

        private static List<CreativeTabEntry> materialTabs() {
            return List.of(
                    TAB_INGREDIENTS,
                    TAB_INGREDIENTS_VANILLA);
        }

        private static List<CreativeTabEntry> combatTabs() {
            return List.of(
                    TAB_COMBAT,
                    TAB_COMBAT_VANILLA);
        }
    }
}
