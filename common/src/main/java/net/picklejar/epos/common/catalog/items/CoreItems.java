package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import dev.theroer.datacraft.common.spec.WeaponForm;
import java.util.List;

public final class CoreItems {
    private CoreItems() {
    }

    public enum Entry implements ItemDefinition {
        STEEL_INGOT("steel_ingot", Category.INGOT),
        STEEL_SPRING("steel_spring", Category.FORGED),
        IRON_SPRING("iron_spring", Category.FORGED),
        TIN_INGOT("tin_ingot", Category.INGOT),
        TIN_NUGGET("tin_nugget", Category.NUGGET),
        SILVER_INGOT("silver_ingot", Category.INGOT),
        SILVER_NUGGET("silver_nugget", Category.NUGGET),
        DEFAULT_KEY("default_key", Category.MATERIAL),
        SALT_SHARD("salt_shard", Category.MATERIAL),
        RIVETS("rivets", Category.FORGED),
        FIBER_TWINE("fiber_twine", Category.MATERIAL),
        CORDAGE("cordage", Category.MATERIAL),
        CATTAIL_ROOT("cattail_root", Category.FOOD, 2.0f, 0.2f, false),
        CATTAIL_ROOT_COOKED("cattail_root_cooked", Category.FOOD, 5.0f, 0.6f, false),
        RASPBERRIES("raspberries", Category.FOOD, 2.0f, 0.1f, false),
        CURRANTS("currants", Category.FOOD, 2.0f, 0.1f, false),
        WILD_STRAWBERRIES("wild_strawberries", Category.FOOD, 2.0f, 0.1f, false),
        ALABASTER_BRICK("alabaster_brick", Category.MATERIAL),
        ALABASTER_ROCK("alabaster_rock", Category.ROCK),
        RED_SLATE_BRICK("red_slate_brick", Category.MATERIAL),
        AUTUMN_SLATE_BRICK("autumn_slate_brick", Category.MATERIAL),
        GREY_GRANITE_BRICK("grey_granite_brick", Category.MATERIAL);

        private enum Category {
            MATERIAL,
            INGOT("c:ingots"),
            NUGGET("c:nuggets"),
            FORGED,
            ROCK,
            WEAPON,
            FOOD;

            private final List<String> tags;

            Category(String... tags) {
                this.tags = List.of(tags);
            }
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
            ItemEntry.WeaponSpec weapon = category == Category.WEAPON
                    ? new ItemEntry.WeaponSpec(tier, attackDamage, attackSpeed, form)
                    : null;
            ItemEntry.FoodSpec food = category == Category.FOOD
                    ? new ItemEntry.FoodSpec((int) nutrition, saturation, false)
                    : null;
            return new ItemEntry(id, texture, category == Category.WEAPON, List.of(), category.tags, 1.0f, weapon, food)
                    .withKind(category == Category.FORGED ? "forged" : category == Category.ROCK ? "rock" : null).withRecipes(recipes(id));
        }

        private static List<CraftingRecipeSpec> recipes(String id) {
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
