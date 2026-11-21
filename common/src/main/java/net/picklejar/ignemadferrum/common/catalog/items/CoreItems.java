package net.picklejar.ignemadferrum.common.catalog.items;

import java.util.List;

import dev.theroer.datacraft.common.catalog.items.ItemCatalogEntry;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ItemType;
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
    private static final CreativeTabEntry TAB_FOOD_IAF = new CreativeTabEntry("iaf:iaf_food_tab", true);
    private static final CreativeTabEntry TAB_FOOD_VANILLA = CatalogTabs.FOOD_VANILLA;

    private static final List<CreativeTabEntry> MATERIAL_TABS = List.of(TAB_INGREDIENTS, TAB_INGREDIENTS_VANILLA);
    private static final List<CreativeTabEntry> COMBAT_TABS = List.of(TAB_COMBAT, TAB_COMBAT_VANILLA);
    private static final List<CreativeTabEntry> FOOD_TABS = List.of(TAB_FOOD_IAF, TAB_FOOD_VANILLA);

    private CoreItems() {
    }

    public enum Entry implements ItemCatalogEntry.Data {
        // Steel
        STEEL_INGOT("steel_ingot", ItemType.MATERIAL),
        STEEL_PLATE("steel_plate", ItemType.MATERIAL),
        STEEL_CHAINS("steel_chains", ItemType.MATERIAL),
        STEEL_WIRE("steel_wire", ItemType.MATERIAL),
        STEEL_SPRING("steel_spring", ItemType.MATERIAL),
        // Iron
        IRON_CHAINS("iron_chains", ItemType.MATERIAL),
        IRON_SPRING("iron_spring", ItemType.MATERIAL),
        IRON_PLATE("iron_plate", ItemType.MATERIAL),
        // Weapons
        IRON_MESSER("iron_messer", ItemType.WEAPON, ToolTier.IRON, 3.0f, -2.4f),
        STEEL_ZWIEHANDER("steel_zwiehander", ItemType.WEAPON, ToolTier.IRON, 3.0f, -2.4f),
        // Copper
        COPPER_PLATE("copper_plate", ItemType.MATERIAL),
        // Tin
        TIN_INGOT("tin_ingot", ItemType.MATERIAL),
        TIN_NUGGET("tin_nugget", ItemType.MATERIAL),
        TIN_PLATE("tin_plate", ItemType.MATERIAL),
        // Silver
        SILVER_PLATE("silver_plate", ItemType.MATERIAL),
        SILVER_INGOT("silver_ingot", ItemType.MATERIAL),
        SILVER_NUGGET("silver_nugget", ItemType.MATERIAL),
        // Armor plates
        STEEL_ARMOR_PLATE("steel_armor_plate", ItemType.MATERIAL),
        IRON_ARMOR_PLATE("iron_armor_plate", ItemType.MATERIAL),
        DEFAULT_KEY("default_key", ItemType.MATERIAL),
        GOLD_PLATE("gold_plate", ItemType.MATERIAL),
        RIVETS("rivets", ItemType.MATERIAL),
        // Black steel
        BLACK_STEEL_INGOT("black_steel_ingot", ItemType.MATERIAL),
        BLACK_STEEL_PLATE("black_steel_plate", ItemType.MATERIAL),
        BLACK_STEEL_ARMOR_PLATE("black_steel_armor_plate", ItemType.MATERIAL),
        // Fiber
        FIBER_GREEN("fiber_green", ItemType.MATERIAL),
        FIBER_DRIED("fiber_dried", ItemType.MATERIAL),
        FIBER_TWINE("fiber_twine", ItemType.MATERIAL),
        CORDAGE("cordage", ItemType.MATERIAL),
        // Food
        CATTAIL_ROOT("cattail_root", ItemType.FOOD, 2.0f, 0.2f, false),
        CATTAIL_ROOT_COOKED("cattail_root_cooked", ItemType.FOOD, 5.0f, 0.6f, false),
        // Bricks
        ALABASTER_BRICK("alabaster_brick", ItemType.MATERIAL),
        ALABASTER_ROCK("alabaster_rock", ItemType.MATERIAL),
        RED_SLATE_BRICK("red_slate_brick", ItemType.MATERIAL),
        AUTUMN_SLATE_BRICK("autumn_slate_brick", ItemType.MATERIAL),
        GREY_GRANITE_BRICK("grey_granite_brick", ItemType.MATERIAL);

        private final String id;
        private final ItemType type;
        private final String texture;
        private final ToolTier tier;
        private final float attackDamage;
        private final float attackSpeed;
        private final float nutrition;
        private final float saturation;
        private final boolean isMeat;

        Entry(String id, ItemType type) {
            this(id, type, id, ToolTier.NONE, 0.0f, 0.0f, 0.0f, 0.0f, false);
        }

        Entry(String id, ItemType type, ToolTier tier, float attackDamage, float attackSpeed) {
            this(id, type, id, tier, attackDamage, attackSpeed, 0.0f, 0.0f, false);
        }

        Entry(String id, ItemType type, float nutrition, float saturation, boolean isMeat) {
            this(id, type, id, ToolTier.NONE, 0.0f, 0.0f,
                    nutrition, saturation, isMeat);
        }

        Entry(String id, ItemType type, String texture, ToolTier tier, float attackDamage, float attackSpeed,
              float nutrition, float saturation, boolean isMeat) {
            this.id = id;
            this.type = type;
            this.texture = texture;
            this.tier = tier;
            this.attackDamage = attackDamage;
            this.attackSpeed = attackSpeed;
            this.nutrition = nutrition;
            this.saturation = saturation;
            this.isMeat = isMeat;
        }

        @Override public String id() { return id; }
        @Override public ItemType type() { return type; }
        @Override public String texture() { return texture; }
        @Override public ToolTier tier() { return tier; }
        @Override public float attackDamage() { return attackDamage; }
        @Override public float attackSpeed() { return attackSpeed; }
        @Override public ItemEntry.FoodSpec food() {
            return nutrition > 0 ? new ItemEntry.FoodSpec((int) nutrition, saturation, isMeat) : null;
        }

        public ItemEntry toItemEntry() {
            switch (type) {
                case WEAPON: return ItemCatalogEntry.build(this, COMBAT_TABS);
                case FOOD: return ItemCatalogEntry.build(this, FOOD_TABS);
                default: return ItemCatalogEntry.build(this, MATERIAL_TABS);
            }
        }
    }
}
