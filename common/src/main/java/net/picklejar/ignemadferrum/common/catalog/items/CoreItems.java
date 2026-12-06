package net.picklejar.ignemadferrum.common.catalog.items;

import java.util.List;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import dev.theroer.datacraft.common.spec.WeaponForm;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * Catalog of non-raw items (ingots, tools, etc.).
 */
public final class CoreItems {
    private static final CreativeTabEntry TAB_INGREDIENTS = CatalogTabs.INGREDIENTS_IAF;
    private static final CreativeTabEntry TAB_INGREDIENTS_VANILLA = CatalogTabs.INGREDIENTS_VANILLA;
    private static final CreativeTabEntry TAB_COMBAT = CatalogTabs.COMBAT_IAF;
    private static final CreativeTabEntry TAB_COMBAT_VANILLA = CatalogTabs.COMBAT_VANILLA;
    private static final CreativeTabEntry TAB_FOOD_IAF = CatalogTabs.FOOD_IAF;
    private static final CreativeTabEntry TAB_FOOD_VANILLA = CatalogTabs.FOOD_VANILLA;

    private static final List<CreativeTabEntry> MATERIAL_TABS = List.of(TAB_INGREDIENTS, TAB_INGREDIENTS_VANILLA);
    private static final List<CreativeTabEntry> COMBAT_TABS = List.of(TAB_COMBAT, TAB_COMBAT_VANILLA);
    /** Metals (ingots, nuggets, plates, chains, wire, springs, rivets) go with the ores. */
    private static final List<CreativeTabEntry> METAL_TABS = List.of(CatalogTabs.METALS_IAF, TAB_INGREDIENTS_VANILLA);

    private static boolean isMetal(String id) {
        return id.matches(".*_(ingot|nugget|plate|chains|wire|spring)") || id.equals("rivets");
    }
    private static final List<CreativeTabEntry> FOOD_TABS = List.of(TAB_FOOD_IAF, TAB_FOOD_VANILLA);

    private CoreItems() {
    }

    public enum Entry implements ItemDefinition {
        // Steel
        STEEL_INGOT("steel_ingot", Category.MATERIAL),
        STEEL_PLATE("steel_plate", Category.MATERIAL),
        STEEL_CHAINS("steel_chains", Category.MATERIAL),
        STEEL_WIRE("steel_wire", Category.MATERIAL),
        STEEL_SPRING("steel_spring", Category.MATERIAL),
        // Iron
        IRON_CHAINS("iron_chains", Category.MATERIAL),
        IRON_SPRING("iron_spring", Category.MATERIAL),
        IRON_PLATE("iron_plate", Category.MATERIAL),
        // Weapons
        IRON_MESSER("iron_messer", Category.WEAPON, ToolTier.IRON, 3.0f, -2.4f),
        STEEL_ZWIEHANDER("steel_zwiehander", Category.WEAPON, ToolTier.IRON, 3.0f, -2.4f),
        // Rusty: the first, worn-out weapons (stone durability). Long forms also have an <id>_large texture
        RUSTY_HUNTING_SWORD("rusty_hunting_sword", WeaponForm.SHORT, ToolTier.STONE, 3.5f, -2.1f),
        RUSTY_SHORT_SWORD("rusty_short_sword", WeaponForm.SHORT, ToolTier.STONE, 4.0f, -2.3f),
        RUSTY_MACE("rusty_mace", WeaponForm.SHORT, ToolTier.STONE, 5.0f, -2.7f),
        RUSTY_LONGSWORD("rusty_longsword", WeaponForm.LONGSWORD, ToolTier.STONE, 5.5f, -2.8f),
        RUSTY_HALBERD("rusty_halberd", WeaponForm.POLEARM, ToolTier.STONE, 6.0f, -3.1f),
        // Copper
        COPPER_PLATE("copper_plate", Category.MATERIAL),
        // Tin
        TIN_INGOT("tin_ingot", Category.MATERIAL),
        TIN_NUGGET("tin_nugget", Category.MATERIAL),
        TIN_PLATE("tin_plate", Category.MATERIAL),
        // Silver
        SILVER_PLATE("silver_plate", Category.MATERIAL),
        SILVER_INGOT("silver_ingot", Category.MATERIAL),
        SILVER_NUGGET("silver_nugget", Category.MATERIAL),
        // Armor plates
        STEEL_ARMOR_PLATE("steel_armor_plate", Category.MATERIAL),
        IRON_ARMOR_PLATE("iron_armor_plate", Category.MATERIAL),
        DEFAULT_KEY("default_key", Category.MATERIAL),
        SALT_SHARD("salt_shard", Category.MATERIAL),
        GOLD_PLATE("gold_plate", Category.MATERIAL),
        RIVETS("rivets", Category.MATERIAL),
        // Black steel
        BLACK_STEEL_INGOT("black_steel_ingot", Category.MATERIAL),
        BLACK_STEEL_PLATE("black_steel_plate", Category.MATERIAL),
        BLACK_STEEL_ARMOR_PLATE("black_steel_armor_plate", Category.MATERIAL),
        // Fiber
        FIBER_GREEN("fiber_green", Category.MATERIAL),
        FIBER_DRIED("fiber_dried", Category.MATERIAL),
        FIBER_TWINE("fiber_twine", Category.MATERIAL),
        CORDAGE("cordage", Category.MATERIAL),
        // Food
        CATTAIL_ROOT("cattail_root", Category.FOOD, 2.0f, 0.2f, false),
        CATTAIL_ROOT_COOKED("cattail_root_cooked", Category.FOOD, 5.0f, 0.6f, false),
        // Bricks
        ALABASTER_BRICK("alabaster_brick", Category.MATERIAL),
        ALABASTER_ROCK("alabaster_rock", Category.MATERIAL),
        RED_SLATE_BRICK("red_slate_brick", Category.MATERIAL),
        AUTUMN_SLATE_BRICK("autumn_slate_brick", Category.MATERIAL),
        GREY_GRANITE_BRICK("grey_granite_brick", Category.MATERIAL);

        private enum Category {
            MATERIAL,
            WEAPON,
            FOOD
        }

        private final String id;
        private final Category category;
        private final String texture;
        private final ToolTier tier;
        private final float attackDamage;
        private final float attackSpeed;
        private final float nutrition;
        private final float saturation;
        private final boolean isMeat;
        private final WeaponForm form;

        Entry(String id, Category category) {
            this(id, category, id, ToolTier.NONE, 0.0f, 0.0f, 0.0f, 0.0f, false);
        }

        Entry(String id, Category category, ToolTier tier, float attackDamage, float attackSpeed) {
            this(id, category, id, tier, attackDamage, attackSpeed, 0.0f, 0.0f, false);
        }

        /** A weapon of a form (short, longsword, polearm): DataCraft generates its models from it. */
        Entry(String id, WeaponForm form, ToolTier tier, float attackDamage, float attackSpeed) {
            this(id, Category.WEAPON, id, tier, attackDamage, attackSpeed, 0.0f, 0.0f, false, form);
        }

        Entry(String id, Category category, float nutrition, float saturation, boolean isMeat) {
            this(id, category, id, ToolTier.NONE, 0.0f, 0.0f,
                    nutrition, saturation, isMeat);
        }

        Entry(String id, Category category, String texture, ToolTier tier, float attackDamage, float attackSpeed,
              float nutrition, float saturation, boolean isMeat) {
            this(id, category, texture, tier, attackDamage, attackSpeed, nutrition, saturation, isMeat, WeaponForm.STANDARD);
        }

        Entry(String id, Category category, String texture, ToolTier tier, float attackDamage, float attackSpeed,
              float nutrition, float saturation, boolean isMeat, WeaponForm form) {
            this.form = form;
            this.id = id;
            this.category = category;
            this.texture = texture;
            this.tier = tier;
            this.attackDamage = attackDamage;
            this.attackSpeed = attackSpeed;
            this.nutrition = nutrition;
            this.saturation = saturation;
            this.isMeat = isMeat;
        }

        public String id() { return id; }
        @Override public ItemEntry toItemEntry() {
            List<CreativeTabEntry> tabs = switch (category) {
                case WEAPON -> COMBAT_TABS;
                case FOOD -> FOOD_TABS;
                case MATERIAL -> isMetal(id) ? METAL_TABS : MATERIAL_TABS;
            };
            ItemEntry.WeaponSpec weapon = category == Category.WEAPON
                    ? new ItemEntry.WeaponSpec(tier, attackDamage, attackSpeed, form)
                    : null;
            ItemEntry.FoodSpec food = category == Category.FOOD
                    ? new ItemEntry.FoodSpec((int) nutrition, saturation, false)
                    : null;
            return new ItemEntry(id, texture, category == Category.WEAPON, tabs, List.of(), 1.0f, weapon, food)
                    .withRecipes(recipes(id));
        }

        /** What a weapon is made of: iron plate and a stick (the mace an iron ingot for its head). */
        private static List<dev.theroer.datacraft.common.spec.CraftingRecipeSpec> recipes(String id) {
            String plate = "iron_plate";
            String stick = "minecraft:stick";
            return switch (id) {
                case "rusty_hunting_sword" -> List.of(RecipePresets.shaped(id, 1, List.of("P", "S"), 'P', plate, 'S', stick));
                case "rusty_short_sword" -> List.of(RecipePresets.shaped(id, 1, List.of("P", "P", "S"), 'P', plate, 'S', stick));
                case "rusty_longsword" -> List.of(RecipePresets.shaped(id, 1, List.of("  P", " P ", "S  "), 'P', plate, 'S', stick));
                case "rusty_mace" -> List.of(RecipePresets.shaped(id, 1, List.of("PIP", " S ", " S "), 'P', plate,
                        'I', "minecraft:iron_ingot", 'S', stick));
                case "rusty_halberd" -> List.of(RecipePresets.shaped(id, 1, List.of(" PP", " SP", "S  "), 'P', plate, 'S', stick));
                default -> List.of();
            };
        }
    }
}
