package net.picklejar.ignemadferrum.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;
import dev.theroer.datacraft.common.spec.ItemEntry;
import java.util.List;
import java.util.Locale;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * Everything worn, layer by layer: one line each. From a line DataCraft registers the item (of the mod's equipment
 * class, through the {@code iaf:equipment} factory), and generates its model, its recipe, its dye recipe and tint if it
 * is cloth or leather, and its names. An addon adds clothing or armour the same way: a line like these, a texture for
 * the icon ({@code textures/item/<id>.png}) and one for the body ({@code textures/entity/worn/<id>.png}), and its
 * protection in the combat data.
 */
public final class GearItems {
    private GearItems() {
    }

    // the factory the mod registers for worn things
    public static final String FACTORY = "iaf:equipment";

    // wear: cloth and leather soon, mail slower, plate slowest; small things do not wear
    private static final int CLOTH = 90;
    private static final int MAIL = 260;
    private static final int PLATE = 420;

    private static final String TWINE = "fiber_twine";
    private static final String WOOL = "#minecraft:wool";
    private static final String LEATHER = "minecraft:leather";

    public enum Entry implements ItemDefinition {
        PADDED_COIF("padded_coif", "hat", 1, 0.5, CLOTH, true, "Padded Coif", "Стьобаний підшоломник",
                RecipePresets.shaped("padded_coif", 1, List.of("TWT", "W W"), 'T', TWINE, 'W', WOOL)),
        FELT_HAT("felt_hat", "helmet", 1, 0.3, CLOTH, true, "Felt Hat", "Повстяний капелюх",
                RecipePresets.shaped("felt_hat", 1, List.of("WWW", "W W"), 'W', WOOL)),
        RUSTY_MAIL_COIF("rusty_mail_coif", "coif", 1, 2.5, MAIL, false, "Rusty Mail Coif", "Іржавий кольчужний каптур", null),
        RUSTY_HELMET("rusty_helmet", "helmet", 0, 2.2, PLATE, false, "Rusty Helmet", "Іржавий шолом", null),
        LINEN_SHIRT("linen_shirt", "shirt", 1, 0.4, CLOTH, true, "Linen Shirt", "Лляна сорочка",
                RecipePresets.shaped("linen_shirt", 1, List.of("T T", "TTT", "TTT"), 'T', TWINE)),
        GAMBESON("gambeson", "shirt", 2, 3.0, CLOTH, true, "Gambeson", "Стьобанка",
                RecipePresets.shaped("gambeson", 1, List.of("T T", "WTW", "WWW"), 'T', TWINE, 'W', WOOL)),
        WOOL_COTTE("wool_cotte", "shirt", 2, 0.9, CLOTH, true, "Wool Cotte", "Вовняна котта",
                RecipePresets.shaped("wool_cotte", 1, List.of("W W", "WWW", "WWW"), 'W', WOOL)),
        AKETON("aketon", "shirt", 2, 2.0, CLOTH, true, "Aketon", "Акетон",
                RecipePresets.shaped("aketon", 1, List.of("T T", "TWT", "TWT"), 'T', TWINE, 'W', WOOL)),
        RUSTY_MAIL_HAUBERK("rusty_mail_hauberk", "chainmail", 1, 9.0, MAIL, false, "Rusty Mail Hauberk", "Іржава кольчуга", null),
        RUSTY_CUIRASS("rusty_cuirass", "cuirass", 0, 8.0, PLATE, false, "Rusty Cuirass", "Іржава кіраса", null),
        WAFFENROCK("waffenrock", "tabard", 1, 1.2, CLOTH, true, "Waffenrock", "Вафенрок",
                RecipePresets.shaped("waffenrock", 1, List.of("W W", "WRW", "WWW"), 'W', WOOL, 'R', "minecraft:red_dye")),
        SHOULDER_MANTLE("shoulder_mantle", "tabard", 2, 0.7, CLOTH, true, "Shoulder Mantle", "Пелерина",
                RecipePresets.shaped("shoulder_mantle", 1, List.of("W W", "WTW"), 'W', WOOL, 'T', TWINE)),
        TABARD("tabard", "tabard", 1, 0.9, CLOTH, true, "Tabard", "Табард",
                RecipePresets.shaped("tabard", 1, List.of("WTW", "WWW", "W W"), 'W', WOOL, 'T', TWINE)),
        LEATHER_GLOVES("leather_gloves", "gloves", 1, 0.3, CLOTH, true, "Leather Gloves", "Шкіряні рукавиці",
                RecipePresets.shaped("leather_gloves", 1, List.of("L L"), 'L', LEATHER)),
        PADDED_SLEEVES("padded_sleeves", "sleeve", 1, 1.0, CLOTH, true, "Padded Sleeves", "Стьобані рукави",
                RecipePresets.shaped("padded_sleeves", 1, List.of("W W", "T T"), 'W', WOOL, 'T', TWINE)),
        RUSTY_VAMBRACES("rusty_vambraces", "vambrace", 0, 1.6, PLATE, false, "Rusty Vambraces", "Іржаві наручі", null),
        LINEN_TROUSERS("linen_trousers", "trousers", 1, 0.6, CLOTH, true, "Linen Trousers", "Лляні штани",
                RecipePresets.shaped("linen_trousers", 1, List.of("TTT", "T T", "T T"), 'T', TWINE)),
        WOOL_HOSE("wool_hose", "trousers", 1, 0.5, CLOTH, true, "Wool Hose", "Вовняні шоси",
                RecipePresets.shaped("wool_hose", 1, List.of("WWW", "W W", "W W"), 'W', WOOL)),
        RUSTY_MAIL_CHAUSSES("rusty_mail_chausses", "chausses", 1, 4.5, MAIL, false, "Rusty Mail Chausses", "Іржаві кольчужні шосси", null),
        RUSTY_GREAVES("rusty_greaves", "greaves", 0, 2.5, PLATE, false, "Rusty Greaves", "Іржаві наголінники", null),
        LEATHER_SHOES("leather_shoes", "shoes", 1, 0.8, CLOTH, true, "Leather Shoes", "Шкіряні черевики",
                RecipePresets.shaped("leather_shoes", 1, List.of("L L", "T T"), 'L', LEATHER, 'T', TWINE)),
        STRAW_SANDALS("straw_sandals", "shoes", 0, 0.2, 40, false, "Straw Sandals", "Солом'яні сандалі", null),
        FOOT_WRAPS("foot_wraps", "socks", 1, 0.1, CLOTH, true, "Foot Wraps", "Онучі",
                RecipePresets.shaped("foot_wraps", 1, List.of("T T"), 'T', TWINE)),
        RIDING_BOOTS("riding_boots", "shoes", 1, 1.2, CLOTH, true, "Riding Boots", "Чоботи",
                RecipePresets.shaped("riding_boots", 1, List.of("L L", "L L", "T T"), 'L', LEATHER, 'T', TWINE)),
        AMULET("amulet", "charm", 0, 0.05, 0, false, "Amulet", "Амулет",
                RecipePresets.shaped("amulet", 1, List.of("T T", " N "), 'T', TWINE, 'N', "silver_nugget")),
        BELT_POUCH("belt_pouch", "bag", 0, 0.3, 0, false, "Belt Pouch", "Поясна калита",
                RecipePresets.shaped("belt_pouch", 1, List.of("TLT", "L L", "LLL"), 'T', TWINE, 'L', LEATHER));

        private final String id;
        private final GearSpec gear;
        private final int durability;
        private final boolean dyeable;
        private final String english;
        private final String ukrainian;
        private final CraftingRecipeSpec recipe;

        Entry(String id, String slot, double warmth, double weight, int durability, boolean dyeable, String english,
                String ukrainian, CraftingRecipeSpec recipe) {
            this.id = id;
            this.gear = new GearSpec(slot, warmth, weight);
            this.durability = durability;
            this.dyeable = dyeable;
            this.english = english;
            this.ukrainian = ukrainian;
            this.recipe = recipe;
        }

        public String id() {
            return id;
        }

        public GearSpec gear() {
            return gear;
        }

        @Override
        public ItemEntry toItemEntry() {
            return GearItems.entry(id, gear, durability, dyeable, recipe, english, ukrainian);
        }
    }

    // the entry of a worn thing (for addons too): stacks to one, wears, can be dyed if cloth or leather, sits in the
    // clothing and armour tab, and is equippable in the vanilla armour slot its place stands for (helmet, cuirass,
    // greaves, boots), drawn by the worn layer rather than by vanilla
    public static ItemEntry entry(String id, GearSpec gear, int durability, boolean dyeable, CraftingRecipeSpec recipe,
            String english, String ukrainian) {
        ItemEntry.Builder builder = ItemEntry.builder(id)
                .factory(FACTORY, gear)
                .stack(1)
                .durability(durability)
                .dyeable(dyeable)
                .tab(CatalogTabs.EQUIPMENT_IAF)
                
                .name("en_us", english)
                .name("uk_ua", ukrainian);
        String vanilla = switch (gear.slot().toLowerCase(Locale.ROOT)) {
            case "helmet" -> "head";
            case "cuirass" -> "chest";
            case "greaves" -> "legs";
            case "boots" -> "feet";
            default -> null;
        };
        if (vanilla != null) {
            boolean metal = !dyeable;  // metal pieces clank on, cloth and leather rustle
            builder.equip(vanilla, "iaf:worn", metal ? "minecraft:item.armor.equip_iron" : "minecraft:item.armor.equip_leather");
        }
        if (recipe != null) {
            builder.recipe(recipe);
        }
        return builder.build();
    }
}
