package net.picklejar.ignemadferrum.common.catalog;

import dev.theroer.datacraft.common.spec.CreativeTabEntry;

public final class CatalogTabs {
    private CatalogTabs() {}

    public static final CreativeTabEntry STONE_IAF = new CreativeTabEntry("iaf:iaf_stone_tab");
    public static final CreativeTabEntry WOOD_IAF = new CreativeTabEntry("iaf:iaf_wood_tab");
    public static final CreativeTabEntry NATURE_IAF = new CreativeTabEntry("iaf:iaf_nature_tab");
    public static final CreativeTabEntry METALS_IAF = new CreativeTabEntry("iaf:iaf_ores_tab");
    public static final CreativeTabEntry SMITHING_IAF = new CreativeTabEntry("iaf:iaf_smithing_tab");
    public static final CreativeTabEntry MATERIALS_IAF = new CreativeTabEntry("iaf:iaf_ingredients_tab");
    public static final CreativeTabEntry FOOD_IAF = new CreativeTabEntry("iaf:iaf_food_tab");
    public static final CreativeTabEntry WEAPONS_IAF = new CreativeTabEntry("iaf:iaf_weapons_tab");
    public static final CreativeTabEntry EQUIPMENT_IAF = new CreativeTabEntry("iaf:iaf_equipment_tab");
    public static final CreativeTabEntry TRAVEL_IAF = new CreativeTabEntry("iaf:iaf_travel_tab");
    public static final CreativeTabEntry CREATURES_IAF = new CreativeTabEntry("iaf:iaf_creatures_tab");

    public static final CreativeTabEntry BLOCKS_IAF = STONE_IAF;
    public static final CreativeTabEntry ORES_IAF = METALS_IAF;
    public static final CreativeTabEntry INGREDIENTS_IAF = MATERIALS_IAF;
    public static final CreativeTabEntry COMBAT_IAF = WEAPONS_IAF;
}
