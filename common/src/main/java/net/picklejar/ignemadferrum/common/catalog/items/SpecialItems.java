package net.picklejar.ignemadferrum.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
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

    /** A fencing manual: teaches one combo (its id is the payload), all share one look. */
    private static ItemEntry.Builder manual(String combo, String english, String ukrainian) {
        return ItemEntry.builder("fencing_manual_" + combo).texture("fencing_manual").factory("iaf:fencing_manual", combo)
                .stack(1).tab(CatalogTabs.EQUIPMENT_IAF).tab(CatalogTabs.COMBAT_VANILLA)
                .name("en_us", "Fencing Manual: " + english).name("uk_ua", "Фехтбух: " + ukrainian);
    }
}
