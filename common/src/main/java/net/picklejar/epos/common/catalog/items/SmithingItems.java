package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.ItemEntry;

public final class SmithingItems {
    private SmithingItems() {
    }

    public enum Entry implements ItemDefinition {
        IRON_BLOOM("iron_bloom", "Iron Bloom", "Залізна криця"),
        COPPER_BLOOM("copper_bloom", "Copper Bloom", "Мідна криця"),
        GOLD_BLOOM("gold_bloom", "Gold Bloom", "Золота криця"),
        SILVER_BLOOM("silver_bloom", "Silver Bloom", "Срібна криця"),
        TIN_BLOOM("tin_bloom", "Tin Bloom", "Олов'яна криця"),
        STONY_IRON_ORE("stony_iron_ore", "Stony Iron Ore", "Кам'яниста залізна руда"),
        STONY_COPPER_ORE("stony_copper_ore", "Stony Copper Ore", "Кам'яниста мідна руда"),
        STONY_GOLD_ORE("stony_gold_ore", "Stony Gold Ore", "Кам'яниста золота руда"),
        STONY_SILVER_ORE("stony_silver_ore", "Stony Silver Ore", "Кам'яниста срібна руда"),
        STONY_TIN_ORE("stony_tin_ore", "Stony Tin Ore", "Кам'яниста олов'яна руда"),
        SMALL_STONY_IRON_ORE("small_stony_iron_ore", "Small Stony Iron Ore", "Дрібна кам'яниста залізна руда"),
        SMALL_STONY_COPPER_ORE("small_stony_copper_ore", "Small Stony Copper Ore", "Дрібна кам'яниста мідна руда"),
        SMALL_STONY_GOLD_ORE("small_stony_gold_ore", "Small Stony Gold Ore", "Дрібна кам'яниста золота руда"),
        SMALL_STONY_SILVER_ORE("small_stony_silver_ore", "Small Stony Silver Ore", "Дрібна кам'яниста срібна руда"),
        SMALL_STONY_TIN_ORE("small_stony_tin_ore", "Small Stony Tin Ore", "Дрібна кам'яниста олов'яна руда"),
        SLAG("slag", "Slag", "Шлак"),
        FORGED_BLANK("forged_blank", "Forged Blank", "Кована заготовка"),
        STEEL_BLOOM("steel_bloom", "Steel Bloom", "Сталева криця"),
        BLACK_STEEL_BLOOM("black_steel_bloom", "Vornshtar Bloom", "Криця ворнштару"),
        MORALITE_BLOOM("moralite_bloom", "Moralite Bloom", "Криця мораліту"),
        CURSED_MORALITE_BLOOM("cursed_moralite_bloom", "Cursed Moralite Bloom", "Криця проклятого мораліту"),
        STONY_MORALITE_ORE("stony_moralite_ore", "Stony Moralite Ore", "Кам'яниста руда мораліту"),
        SMALL_STONY_MORALITE_ORE("small_stony_moralite_ore", "Small Stony Moralite Ore", "Дрібна кам'яниста руда мораліту"),
        STONY_CURSED_MORALITE_ORE("stony_cursed_moralite_ore", "Stony Cursed Moralite Ore", "Кам'яниста руда проклятого мораліту"),
        CHARCOAL_DUST("charcoal_dust", "Charcoal Dust", "Деревно-вугільний пил"),
        PLANT_FIBER("plant_fiber", "Plant Fiber", "Рослинне волокно"),
        DRIED_FIBER("dried_fiber", "Dried Fiber", "Сухе волокно"),
        STONE_PICK_HEAD("stone_pick_head", "Stone Pick Head", "Кам'яна головка кайла"),
        STONE_AXE_HEAD("stone_axe_head", "Stone Axe Head", "Кам'яна головка сокири"),
        STONE_SHOVEL_HEAD("stone_shovel_head", "Stone Shovel Blade", "Кам'яне полотно лопати"),
        STONE_HOE_HEAD("stone_hoe_head", "Stone Hoe Head", "Кам'яна головка мотики"),
        STONE_HAMMER_HEAD("stone_hammer_head", "Stone Hammer Head", "Кам'яна головка молота"),
        FLINT_PICK_HEAD("flint_pick_head", "Flint Pick Head", "Кременева головка кайла"),
        FLINT_AXE_HEAD("flint_axe_head", "Flint Axe Head", "Кременева головка сокири"),
        FLINT_HOE_HEAD("flint_hoe_head", "Flint Hoe Head", "Кременева головка мотики"),
        FLINT_HAMMER_HEAD("flint_hammer_head", "Flint Hammer Head", "Кременева головка молота"),
        WOODEN_SHORT_SWORD_BLADE("wooden_short_sword_blade", "Wooden Sword Blade", "Дерев'яне лезо меча"),
        WOODEN_LONG_SWORD_BLADE("wooden_long_sword_blade", "Wooden Long Sword Blade", "Дерев'яне лезо довгого меча"),
        WOODEN_SPEAR_HEAD("wooden_spear_head", "Wooden Spear Tip", "Дерев'яне вістря списа"),
        WOODEN_GUARD("wooden_guard", "Wooden Guard", "Дерев'яна гарда"),
        JEWELLED_POMMEL("jewelled_pommel", "Jewelled Pommel", "Навершя з каменем"),
        ASH("ash", "Ash", "Попіл"),
        UNFIRED_CRUCIBLE("unfired_crucible", "Unfired Crucible", "Необпалений тигель"),
        CERAMIC_CRUCIBLE("ceramic_crucible", "Ceramic Crucible", "Керамічний тигель"),
        CAST_IRON_CRUCIBLE("cast_iron_crucible", "Cast Iron Crucible", "Чавунний тигель"),
        CEMENTATION_CRUCIBLE("cementation_crucible", "Cementation Crucible", "Цементаційний тигель"),
        SHORT_HANDLE("short_handle", "Short Grip", "Коротке руків'я"),
        WEDGE("wedge", "Wedge", "Клин"),
        HAFT("haft", "Haft", "Древко"),
        MODULAR_TOOL("modular_tool", "Tool", "Інструмент");

        private final String id;
        private final String english;
        private final String ukrainian;

        Entry(String id, String english, String ukrainian) {
            this.id = id;
            this.english = english;
            this.ukrainian = ukrainian;
        }

        public String id() {
            return id;
        }

        @Override
        public ItemEntry toItemEntry() {
            ItemEntry.Builder builder = ItemEntry.builder(id).name("en_us", english).name("uk_ua", ukrainian);
            if (id.equals("stone_shovel_head")) {
                builder = builder.hidden();
            }
            if (id.endsWith("_bloom") || id.equals("forged_blank")) {
                builder = builder.kind("bloom");
            }
            if (id.endsWith("_ore")) {
                builder = builder.tag("epos:raw_materials");
            }
            if (id.equals("modular_tool")) {
                builder = builder.factory("epos:modular_tool").hidden().stack(1).ownItemModel();
            }
            if (id.endsWith("_crucible")) {
                builder = builder.factory("epos:crucible").stack(1).ownModel(false).modelWhen("epos:crucible_filled", id + "_filled");
            }
            return builder.build();
        }
    }
}
