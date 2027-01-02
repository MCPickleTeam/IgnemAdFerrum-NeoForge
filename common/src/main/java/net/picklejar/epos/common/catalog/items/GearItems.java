package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;
import dev.theroer.datacraft.common.spec.ItemEntry;
import java.util.List;
import java.util.Locale;

public final class GearItems {
    private GearItems() {
    }

    public static final String FACTORY = "epos:equipment";

    private static final int CLOTH = 90;
    private static final int LEATHER_WEAR = 180;
    private static final int MAIL = 260;
    private static final int PLATE = 420;

    private static final String TWINE = "fiber_twine";
    private static final String WOOL = "wool_cloth";
    private static final String LINEN = "linen_cloth";
    private static final String LEATHER = "minecraft:leather";

    public enum Entry implements ItemDefinition {
        PADDED_COIF("padded_coif", "hat", 1, 0.5, CLOTH, true, "Padded Coif", "Стьобаний підшоломник",
                RecipePresets.shaped("padded_coif", 1, List.of("TWT", "W W"), 'T', TWINE, 'W', WOOL)),
        FELT_HAT("felt_hat", "helmet", 1, 0.3, CLOTH, true, "Felt Hat", "Повстяний капелюх",
                RecipePresets.shaped("felt_hat", 1, List.of("WWW", "W W"), 'W', WOOL)),
        LINEN_SHIRT("linen_shirt", "shirt", 1, 0.4, CLOTH, true, "Linen Shirt", "Лляна сорочка",
                RecipePresets.shaped("linen_shirt", 1, List.of("C C", "CCC"), 'C', LINEN)),
        GAMBESON("gambeson", "shirt", 2, 3.0, CLOTH, true, "Gambeson", "Стьобанка",
                RecipePresets.shaped("gambeson", 1, List.of("T T", "WTW", "WWW"), 'T', TWINE, 'W', WOOL)),
        WOOL_COTTE("wool_cotte", "shirt", 2, 0.9, CLOTH, true, "Wool Cotte", "Вовняна котта",
                RecipePresets.shaped("wool_cotte", 1, List.of("W W", "WWW"), 'W', WOOL)),
        AKETON("aketon", "shirt", 2, 2.0, CLOTH, true, "Aketon", "Акетон",
                RecipePresets.shaped("aketon", 1, List.of("T T", "TWT", "TWT"), 'T', TWINE, 'W', WOOL)),
        WAFFENROCK("waffenrock", "tabard", 1, 1.2, CLOTH, true, "Waffenrock", "Вафенрок",
                RecipePresets.shaped("waffenrock", 1, List.of("W W", "WRW", "WWW"), 'W', WOOL, 'R', "minecraft:red_dye")),
        SHOULDER_MANTLE("shoulder_mantle", "tabard", 2, 0.7, CLOTH, true, "Shoulder Mantle", "Пелерина",
                RecipePresets.shaped("shoulder_mantle", 1, List.of("W W", "WTW"), 'W', WOOL, 'T', TWINE)),
        TABARD("tabard", "tabard", 1, 0.9, CLOTH, true, "Tabard", "Табард",
                RecipePresets.shaped("tabard", 1, List.of("WTW", "WWW", "W W"), 'W', WOOL, 'T', TWINE)),
        LEATHER_JERKIN("leather_jerkin", "chainmail", 1, 1.6, LEATHER_WEAR, true, "Leather Jerkin", "Шкіряний колет", null),
        BUFF_COAT("buff_coat", "chainmail", 2, 4.0, LEATHER_WEAR, true, "Buff Coat", "Баф-кот", null),
        CUIR_BOUILLI_VAMBRACES("cuir_bouilli_vambraces", "vambrace", 0, 0.8, LEATHER_WEAR, true, "Cuir Bouilli Vambraces", "Наручі з вареної шкіри", null),
        CUIR_BOUILLI_GREAVES("cuir_bouilli_greaves", "greaves", 0, 1.0, LEATHER_WEAR, true, "Cuir Bouilli Greaves", "Наголінники з вареної шкіри", null),
        CUIR_BOUILLI_CUIRASS("cuir_bouilli_cuirass", "cuirass", 0, 3.0, LEATHER_WEAR, true, "Cuir Bouilli Cuirass", "Кіраса з вареної шкіри",
                RecipePresets.shaped("cuir_bouilli_cuirass", 1, List.of("T T", "LLL", "LLL"), 'T', TWINE, 'L', "stiff_leather")),
        LEATHER_GLOVES("leather_gloves", "gloves", 1, 0.3, CLOTH, true, "Leather Gloves", "Шкіряні рукавиці",
                RecipePresets.shaped("leather_gloves", 1, List.of("L L"), 'L', LEATHER)),
        PADDED_SLEEVES("padded_sleeves", "sleeve", 1, 1.0, CLOTH, true, "Padded Sleeves", "Стьобані рукави",
                RecipePresets.shaped("padded_sleeves", 1, List.of("W W", "T T"), 'W', WOOL, 'T', TWINE)),
        LINEN_TROUSERS("linen_trousers", "trousers", 1, 0.6, CLOTH, true, "Linen Trousers", "Лляні штани",
                RecipePresets.shaped("linen_trousers", 1, List.of("CCC", "C C"), 'C', LINEN)),
        WOOL_HOSE("wool_hose", "trousers", 1, 0.5, CLOTH, true, "Wool Hose", "Вовняні шоси",
                RecipePresets.shaped("wool_hose", 1, List.of("WWW", "W W"), 'W', WOOL)),
        LEATHER_SHOES("leather_shoes", "shoes", 1, 0.8, CLOTH, true, "Leather Shoes", "Шкіряні черевики",
                RecipePresets.shaped("leather_shoes", 1, List.of("L L", "T T"), 'L', LEATHER, 'T', TWINE)),
        STRAW_SANDALS("straw_sandals", "shoes", 0, 0.2, 40, false, "Straw Sandals", "Солом'яні сандалі", null),
        FOOT_WRAPS("foot_wraps", "socks", 1, 0.1, CLOTH, true, "Foot Wraps", "Онучі",
                RecipePresets.shaped("foot_wraps", 1, List.of("C C"), 'C', LINEN)),
        RIDING_BOOTS("riding_boots", "shoes", 1, 1.2, CLOTH, true, "Riding Boots", "Чоботи",
                RecipePresets.shaped("riding_boots", 1, List.of("L L", "L L", "T T"), 'L', LEATHER, 'T', TWINE)),
        STRAW_POUCH("straw_pouch", "bag", 0, 0.1, 0, false, "Straw Pouch", "Солом'яний мішечок",
                RecipePresets.shapeless("straw_pouch", 1, TWINE, "straw_cloth", "straw_cloth", "straw_cloth")),
        BELT_POUCH("belt_pouch", "bag", 0, 0.3, 0, false, "Belt Pouch", "Поясна калита",
                RecipePresets.shaped("belt_pouch", 1, List.of("TLT", "L L", "LLL"), 'T', TWINE, 'L', LEATHER)),
        SATCHEL("satchel", "bag", 0, 0.9, 0, false, "Satchel", "Заплічна торба",
                RecipePresets.shaped("satchel", 1, List.of("TLT", "CPC", "LLL"), 'T', TWINE, 'L', LEATHER, 'C', LINEN, 'P', "belt_pouch")),
        QUIVER("quiver", "bag", 0, 0.5, 0, false, "Quiver", "Колчан",
                RecipePresets.shaped("quiver", 1, List.of("LTL", "L L", "LLL"), 'T', TWINE, 'L', LEATHER)),
        DAGGER_SHEATH("dagger_sheath", "bag", 0, 0.15, 0, false, "Dagger Sheath", "Піхви для кинджала",
                RecipePresets.shaped("dagger_sheath", 1, List.of("TL"), 'T', TWINE, 'L', LEATHER)),
        SWORD_SHEATH("sword_sheath", "bag", 0, 0.4, 0, false, "Sword Sheath", "Піхви для меча",
                RecipePresets.shaped("sword_sheath", 1, List.of("TL", " L"), 'T', TWINE, 'L', LEATHER)),
        LONG_SWORD_SHEATH("long_sword_sheath", "bag", 0, 0.6, 0, false, "Long Sword Sheath", "Піхви для довгого меча",
                RecipePresets.shaped("long_sword_sheath", 1, List.of("TL", " L", " L"), 'T', TWINE, 'L', LEATHER));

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

    public static ItemEntry entry(String id, GearSpec gear, int durability, boolean dyeable, CraftingRecipeSpec recipe,
            String english, String ukrainian) {
        ItemEntry.Builder builder = ItemEntry.builder(id)
                .stack(1)
                .durability(durability)
                .dyeable(dyeable)
                
                .name("en_us", english)
                .name("uk_ua", ukrainian);
        if (!gear.slot().isEmpty()) {
            builder.factory(FACTORY, gear);
        }
        if (gear.slot().equals("bag")) {
            builder.ownItemModel();
        }
        String vanilla = switch (gear.slot().toLowerCase(Locale.ROOT)) {
            case "helmet" -> "head";
            case "cuirass" -> "chest";
            case "greaves" -> "legs";
            case "boots" -> "feet";
            default -> null;
        };
        if (vanilla != null) {
            boolean metal = !dyeable;
            builder.equip(vanilla, "epos:worn", metal ? "minecraft:item.armor.equip_iron" : "minecraft:item.armor.equip_leather");
        }
        if (id.equals("cuir_bouilli_cuirass") || MetalCatalog.ofItem("epos:" + id) != null && !id.endsWith("_helmet") && (vanilla != null || gear.slot().equalsIgnoreCase("vambrace"))) {
            builder.tag("minecraft:trimmable_armor");
        }
        if (recipe != null) {
            builder.recipe(recipe);
        }
        return builder.build();
    }
}
