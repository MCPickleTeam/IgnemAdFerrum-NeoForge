package net.picklejar.ignemadferrum.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import dev.theroer.datacraft.common.spec.WeaponForm;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class SpecialItems {
    private SpecialItems() {
    }

    public enum Entry implements ItemDefinition {
        FIREWOOD(ItemEntry.builder("firewood").ownModel(false).tab(CatalogTabs.MATERIALS_IAF)
                .name("en_us", "Split Log").name("uk_ua", "Черенок")),
        FIRE_DRILL(ItemEntry.builder("fire_drill").factory("iaf:fire_drill").durability(12).tab(CatalogTabs.EQUIPMENT_IAF)
                .recipe(RecipePresets.shapeless("fire_drill", 1, "minecraft:stick", "minecraft:stick", "fiber_twine", "fiber_twine"))
                .name("en_us", "Fire Drill").name("uk_ua", "Вогневе свердло")),
        STRAW_CLOTH(ItemEntry.builder("straw_cloth").tab(CatalogTabs.MATERIALS_IAF)
                .recipe(RecipePresets.shaped("straw_cloth", 1, java.util.List.of("TT", "TT"), 'T', "fiber_twine"))
                .name("en_us", "Woven Straw Cloth").name("uk_ua", "Плетена солом'яна тканина")),
        LINEN_BANDAGE(ItemEntry.builder("linen_bandage").factory("iaf:bandage").stack(16)
                .tab(CatalogTabs.EQUIPMENT_IAF)
                .recipe(RecipePresets.shapeless("linen_bandage", 2, "fiber_twine", "fiber_twine", "fiber_twine"))
                .name("en_us", "Linen Bandage").name("uk_ua", "Лляний бинт")),
        FENCING_MANUAL_COUNTER_CUT(manual("counter_cut", "Counter Cut", "зустрічний розтин")),
        FENCING_MANUAL_SMASH(manual("smash", "Smash", "розмашний удар")),
        FENCING_MANUAL_FALSE_EDGE(manual("false_edge", "False Edge", "фальшиве лезо")),
        FENCING_MANUAL_STRONG_EDGE(manual("strong_edge", "Strong Edge", "сильне лезо")),
        BANDIT_SPAWN_EGG(ItemEntry.builder("bandit_spawn_egg").factory("iaf:npc_egg", "iaf:bandit").tab(CatalogTabs.CREATURES_IAF)
                .name("en_us", "Bandit Spawn Egg").name("uk_ua", "Яйце виклику бандита")),
        CANCER_SPAWN_EGG(ItemEntry.builder("cancer_spawn_egg").factory("iaf:spawn_egg", "iaf:cancer").tab(CatalogTabs.CREATURES_IAF)
                .name("en_us", "Cancer Spawn Egg").name("uk_ua", "Яйце виклику жука-рака")),
        BOLOTNYK_SPAWN_EGG(ItemEntry.builder("bolotnyk_spawn_egg").factory("iaf:spawn_egg", "iaf:bolotnyk").tab(CatalogTabs.CREATURES_IAF)
                .name("en_us", "Bolotnyk Spawn Egg").name("uk_ua", "Яйце виклику болотника")),
        TONGS(ItemEntry.builder("tongs").factory("iaf:tongs").handheld().stack(1).durability(400)
                .modelWhen("iaf:tongs_holding", "tongs_holding")
                .tab(CatalogTabs.WEAPONS_IAF)
                .name("en_us", "Tongs").name("uk_ua", "Ковальські кліщі")),
        DRAWPLATE(ItemEntry.builder("drawplate").factory("iaf:drawplate").stack(1).durability(240)
                .tab(CatalogTabs.WEAPONS_IAF)
                .name("en_us", "Draw Plate").name("uk_ua", "Волочильна дошка")),
        WOODEN_TONGS(ItemEntry.builder("wooden_tongs").factory("iaf:tongs").handheld().stack(1).durability(24)
                .modelWhen("iaf:tongs_holding", "wooden_tongs_holding")
                .tab(CatalogTabs.WEAPONS_IAF)
                .name("en_us", "Wooden Tongs").name("uk_ua", "Дерев'яні кліщі")),
        STONE_HAMMER(ItemEntry.builder("stone_hammer").handheld()
                .weapon(new ItemEntry.WeaponSpec(ToolTier.STONE, 1.5F, -2.8F,
                        WeaponForm.HAMMER))
                .tab(CatalogTabs.WEAPONS_IAF)
                .name("en_us", "Stone Hammer").name("uk_ua", "Кам'яний молот")),
        WOODEN_ROUND_SHIELD(ItemEntry.builder("wooden_round_shield").factory("iaf:shield").stack(1).durability(180).ownModel(false)
                .tab(CatalogTabs.WEAPONS_IAF)
                .name("en_us", "Wooden Round Shield").name("uk_ua", "Дерев'яний круглий щит")),
        COMMONER_SURVIVAL(ItemEntry.builder("commoner_survival").factory("iaf:info_book").stack(1)
                .tab(CatalogTabs.TRAVEL_IAF)
                .name("en_us", "Commoner's Survival").name("uk_ua", "Виживання простолюдина")),
        FIRE_TO_METAL_1(ItemEntry.builder("fire_to_metal_1").factory("iaf:info_book").stack(1)
                .tab(CatalogTabs.TRAVEL_IAF)
                .name("en_us", "From Fire to Metal, Volume I").name("uk_ua", "З вогню й до металу. Том I")),
        LORE_BOOK(ItemEntry.builder("lore_book").factory("iaf:lore_book").stack(1)
                .tab(CatalogTabs.TRAVEL_IAF)
                .name("en_us", "Chronicle of Terrumbra").name("uk_ua", "Хроніки Терумбри")),
        MAP_SCROLL(ItemEntry.builder("map_scroll").factory("iaf:map_scroll").stack(16)
                .name("en_us", "Map Scroll").name("uk_ua", "Свиток-мапа")),
        BLUEPRINT(ItemEntry.builder("blueprint").texture("map_scroll").factory("iaf:blueprint").stack(1)
                .tab(CatalogTabs.TRAVEL_IAF)
                .name("en_us", "Blueprint").name("uk_ua", "Креслення"));

        private final ItemEntry.Builder builder;

        Entry(ItemEntry.Builder builder) {
            this.builder = builder;
        }

        @Override
        public ItemEntry toItemEntry() {
            return builder.build();
        }
    }

    private static ItemEntry.Builder manual(String combo, String english, String ukrainian) {
        return ItemEntry.builder("fencing_manual_" + combo).texture("fencing_manual").factory("iaf:fencing_manual", combo)
                .stack(1).tab(CatalogTabs.EQUIPMENT_IAF)
                .name("en_us", "Fencing Manual: " + english).name("uk_ua", "Фехтбух: " + ukrainian);
    }
}
