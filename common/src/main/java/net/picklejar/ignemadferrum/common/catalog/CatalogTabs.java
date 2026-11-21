package net.picklejar.ignemadferrum.common.catalog;

import dev.theroer.datacraft.common.spec.CreativeTabEntry;

/**
 * Shared creative tab constants across block/item catalogs.
 * Tab IDs match those registered by ModCreativeModeTabs using DeferredRegister.
 */
public final class CatalogTabs {
    private CatalogTabs() {}

    public static final CreativeTabEntry BLOCKS_IAF =
            new CreativeTabEntry("iaf:iaf_blocks_tab");
    public static final CreativeTabEntry BLOCKS_BUILDING =
            new CreativeTabEntry("minecraft:building_blocks");

    public static final CreativeTabEntry ORES_IAF =
            new CreativeTabEntry("iaf:iaf_ores_tab");
    public static final CreativeTabEntry ORES_NATURAL =
            new CreativeTabEntry("minecraft:natural_blocks");

    public static final CreativeTabEntry INGREDIENTS_IAF =
            new CreativeTabEntry("iaf:iaf_ingredients_tab");
    public static final CreativeTabEntry INGREDIENTS_VANILLA =
            new CreativeTabEntry("minecraft:ingredients");

    public static final CreativeTabEntry COMBAT_IAF =
            new CreativeTabEntry("iaf:iaf_combat_tab");
    public static final CreativeTabEntry COMBAT_VANILLA =
            new CreativeTabEntry("minecraft:combat");

    public static final CreativeTabEntry FOOD_IAF =
            new CreativeTabEntry("iaf:iaf_food_tab");
    public static final CreativeTabEntry FOOD_VANILLA =
            new CreativeTabEntry("minecraft:food_and_drink");
}
