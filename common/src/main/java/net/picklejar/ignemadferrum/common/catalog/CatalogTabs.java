package net.picklejar.ignemadferrum.common.catalog;

import dev.theroer.datacraft.common.spec.CreativeTabEntry;

/**
 * The mod's creative tabs, each for one kind of thing. Nothing of the mod goes into the vanilla tabs.
 * Tab IDs match those registered by ModCreativeModeTabs (in this order):
 * stone, wood, nature, ores and metals, materials, food, weapons, clothing and armour, travel, creatures.
 */
public final class CatalogTabs {
    private CatalogTabs() {}

    // stone: natural stones, their polished, brick and tile forms, columns, stairs and slabs
    public static final CreativeTabEntry STONE_IAF = new CreativeTabEntry("iaf:iaf_stone_tab");
    // wood: logs and planks with everything made of them (stairs, slabs, fences, doors, trapdoors)
    public static final CreativeTabEntry WOOD_IAF = new CreativeTabEntry("iaf:iaf_wood_tab");
    // nature: leaves, plants, reeds, quagmire, salt sand and crystals
    public static final CreativeTabEntry NATURE_IAF = new CreativeTabEntry("iaf:iaf_nature_tab");
    // ores and metals: ores, raw ores, ingots, nuggets, plates, chains, wire, storage blocks
    public static final CreativeTabEntry METALS_IAF = new CreativeTabEntry("iaf:iaf_ores_tab");
    // smithing: blooms, plates, rods, wire, chains, heads, handles, crucibles, the stations
    public static final CreativeTabEntry SMITHING_IAF = new CreativeTabEntry("iaf:iaf_smithing_tab");
    // materials: fibre, twine, cordage, bricks, shards and the like
    public static final CreativeTabEntry MATERIALS_IAF = new CreativeTabEntry("iaf:iaf_ingredients_tab");
    public static final CreativeTabEntry FOOD_IAF = new CreativeTabEntry("iaf:iaf_food_tab");
    public static final CreativeTabEntry WEAPONS_IAF = new CreativeTabEntry("iaf:iaf_weapons_tab");
    // worn things, layer by layer (registered in the mod: equipment)
    public static final CreativeTabEntry EQUIPMENT_IAF = new CreativeTabEntry("iaf:iaf_equipment_tab");
    // maps, map scrolls, the lore book (registered in the mod)
    public static final CreativeTabEntry TRAVEL_IAF = new CreativeTabEntry("iaf:iaf_travel_tab");
    // spawn eggs of the mod's creatures
    public static final CreativeTabEntry CREATURES_IAF = new CreativeTabEntry("iaf:iaf_creatures_tab");

    // the old names, kept for the catalogs that still use them
    public static final CreativeTabEntry BLOCKS_IAF = STONE_IAF;
    public static final CreativeTabEntry ORES_IAF = METALS_IAF;
    public static final CreativeTabEntry INGREDIENTS_IAF = MATERIALS_IAF;
    public static final CreativeTabEntry COMBAT_IAF = WEAPONS_IAF;
}
