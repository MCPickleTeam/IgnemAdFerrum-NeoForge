package net.picklejar.ignemadferrum.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import dev.theroer.datacraft.common.spec.WeaponForm;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * The mod's items with a behaviour of their own (each made by a factory the mod registers): the linen bandage, the
 * fencing manuals (one per combo they teach), the bandit's spawn egg, the chronicle and the map scroll.
 */
public final class SpecialItems {
    private SpecialItems() {
    }

    private static final CreativeTabEntry SPAWN_EGGS = new CreativeTabEntry("minecraft:spawn_eggs");
    private static final CreativeTabEntry TOOLS = new CreativeTabEntry("minecraft:tools_and_utilities");

    public enum Entry implements ItemDefinition {
        LINEN_BANDAGE(ItemEntry.builder("linen_bandage").factory("iaf:bandage").stack(16)
                .tab(CatalogTabs.EQUIPMENT_IAF).tab(CatalogTabs.COMBAT_VANILLA)
                .recipe(RecipePresets.shapeless("linen_bandage", 2, "fiber_twine", "fiber_twine", "fiber_twine"))
                .name("en_us", "Linen Bandage").name("uk_ua", "Лляний бинт")),
        FENCING_MANUAL_COUNTER_CUT(manual("counter_cut", "Counter Cut", "зустрічний розтин")),
        FENCING_MANUAL_SMASH(manual("smash", "Smash", "розмашний удар")),
        FENCING_MANUAL_FALSE_EDGE(manual("false_edge", "False Edge", "фальшиве лезо")),
        FENCING_MANUAL_STRONG_EDGE(manual("strong_edge", "Strong Edge", "сильне лезо")),
        BANDIT_SPAWN_EGG(ItemEntry.builder("bandit_spawn_egg").factory("iaf:spawn_egg", "iaf:bandit").tab(SPAWN_EGGS)
                .name("en_us", "Bandit Spawn Egg").name("uk_ua", "Яйце виклику бандита")),
        CANCER_SPAWN_EGG(ItemEntry.builder("cancer_spawn_egg").factory("iaf:spawn_egg", "iaf:cancer").tab(SPAWN_EGGS)
                .name("en_us", "Cancer Spawn Egg").name("uk_ua", "Яйце виклику жука-рака")),
        BOLOTNYK_SPAWN_EGG(ItemEntry.builder("bolotnyk_spawn_egg").factory("iaf:spawn_egg", "iaf:bolotnyk").tab(SPAWN_EGGS)
                .name("en_us", "Bolotnyk Spawn Egg").name("uk_ua", "Яйце виклику болотника")),
        // the rusty axe: a woodsman's axe turned to war, the peasant's weapon, and an axe still (it fells and strips
        // wood); it takes the place of the vanilla axes
        RUSTY_AXE(ItemEntry.builder("rusty_axe").factory("iaf:axe").handheld()
                .weapon(new ItemEntry.WeaponSpec(ToolTier.STONE, 3.5F, -2.6F,
                        WeaponForm.SHORT))
                .tab(CatalogTabs.WEAPONS_IAF).tab(CatalogTabs.COMBAT_VANILLA).tab(TOOLS)
                .name("en_us", "Rusty Axe").name("uk_ua", "Іржава сокира")),
        // the rusty spear: a polearm, and thrown out of a fight (combat/SpearItem); it takes the place of the vanilla spears
        RUSTY_SPEAR(ItemEntry.builder("rusty_spear").factory("iaf:spear").handheld().modelWhen("iaf:drawing_throw", "rusty_spear_drawn")
                .weapon(new ItemEntry.WeaponSpec(ToolTier.STONE, 4.0F, -2.8F,
                        WeaponForm.POLEARM))
                .tab(CatalogTabs.WEAPONS_IAF).tab(CatalogTabs.COMBAT_VANILLA)
                .name("en_us", "Rusty Spear").name("uk_ua", "Іржавий спис")),
        // smith's tongs: hold a piece of hot metal (smithing/TongsItem); another model while they hold one
        TONGS(ItemEntry.builder("tongs").factory("iaf:tongs").handheld().stack(1).durability(400)
                .modelWhen("iaf:tongs_holding", "tongs_holding")
                .tab(CatalogTabs.WEAPONS_IAF).tab(TOOLS)
                .name("en_us", "Tongs").name("uk_ua", "Ковальські кліщі")),
        // green-wood tongs: the first ones, before there's iron. hot metal chars them, they don't last
        WOODEN_TONGS(ItemEntry.builder("wooden_tongs").factory("iaf:tongs").handheld().stack(1).durability(24)
                .modelWhen("iaf:tongs_holding", "wooden_tongs_holding")
                .tab(CatalogTabs.WEAPONS_IAF).tab(TOOLS)
                .name("en_us", "Wooden Tongs").name("uk_ua", "Дерев'яні кліщі")),
        // hammers: 3D models of their own (tools/texgen/hammers.ps1), in the common hammer tag the smithing to come knows
        SMITH_HAMMER(ItemEntry.builder("smith_hammer").handheld().ownModel(false)
                .weapon(new ItemEntry.WeaponSpec(ToolTier.IRON, 2.5F, -2.6F,
                        WeaponForm.HAMMER))
                .tab(CatalogTabs.WEAPONS_IAF).tab(TOOLS)
                .name("en_us", "Smith's Hammer").name("uk_ua", "Ковальський молот")),
        WAR_HAMMER(ItemEntry.builder("war_hammer").handheld().ownModel(false)
                .weapon(new ItemEntry.WeaponSpec(ToolTier.IRON, 5.0F, -2.9F,
                        WeaponForm.HAMMER))
                .tab(CatalogTabs.WEAPONS_IAF).tab(CatalogTabs.COMBAT_VANILLA)
                .name("en_us", "War Hammer").name("uk_ua", "Бойовий молот")),
        // shields: their own models (a disc, a five-sided heater) laid as the guard animations expect; what they do is in combat/shields
        WOODEN_ROUND_SHIELD(ItemEntry.builder("wooden_round_shield").factory("iaf:shield").stack(1).durability(180).ownModel(false)
                .tab(CatalogTabs.WEAPONS_IAF).tab(CatalogTabs.COMBAT_VANILLA)
                .name("en_us", "Wooden Round Shield").name("uk_ua", "Дерев'яний круглий щит")),
        // rusty, as all rusty things: only from bandits, never made
        RUSTY_PENTAGONAL_SHIELD(ItemEntry.builder("rusty_pentagonal_shield").factory("iaf:shield").stack(1).durability(300).ownModel(false)
                .tab(CatalogTabs.WEAPONS_IAF).tab(CatalogTabs.COMBAT_VANILLA)
                .name("en_us", "Rusty Pentagonal Shield").name("uk_ua", "Іржавий п'ятикутний щит")),
        LORE_BOOK(ItemEntry.builder("lore_book").factory("iaf:lore_book").stack(1)
                .tab(CatalogTabs.TRAVEL_IAF).tab(TOOLS)
                .name("en_us", "Chronicle of Terrumbra").name("uk_ua", "Хроніки Терумбри")),
        // no tab here: the mod lists one scroll for every territory itself
        MAP_SCROLL(ItemEntry.builder("map_scroll").factory("iaf:map_scroll").stack(16)
                .name("en_us", "Map Scroll").name("uk_ua", "Свиток-мапа"));

        private final ItemEntry.Builder builder;

        Entry(ItemEntry.Builder builder) {
            this.builder = builder;
        }

        @Override
        public ItemEntry toItemEntry() {
            return builder.build();
        }
    }

    // a fencing manual: teaches one combo (its id is the payload), all share one look
    private static ItemEntry.Builder manual(String combo, String english, String ukrainian) {
        return ItemEntry.builder("fencing_manual_" + combo).texture("fencing_manual").factory("iaf:fencing_manual", combo)
                .stack(1).tab(CatalogTabs.EQUIPMENT_IAF).tab(CatalogTabs.COMBAT_VANILLA)
                .name("en_us", "Fencing Manual: " + english).name("uk_ua", "Фехтбух: " + ukrainian);
    }
}
