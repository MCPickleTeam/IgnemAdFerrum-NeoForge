package net.picklejar.epos.common.catalog;

import dev.theroer.datacraft.common.data.TabRules;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;

/** The tabs of the game, with the things of Epos: one line is one group, and the groups stand in this order. */
public final class CatalogTabs {
    private CatalogTabs() {
    }

    private static void group(String tab, String... kinds) {
        TabRules.put(new CreativeTabEntry("epos:" + tab), kinds);
    }

    public static void byKind() {
        group("building_blocks", "type:log", "type:planks", "minecraft:oak_planks");
        group("building_blocks", "minecraft:oak_log", "minecraft:spruce_log", "#epos:log_walls");
        group("building_blocks", "block");
        group("building_blocks", "epos:column");
        group("building_blocks", "epos:masonry");
        group("building_blocks", "epos:daub", "minecraft:packed_mud", "minecraft:hay_block");

        group("colored_blocks", "#minecraft:wool");
        group("colored_blocks", "epos:leaded_glass_pane");
        group("colored_blocks", "epos:casement");
        group("colored_blocks", "mosaic");

        group("natural_blocks", "epos:scorched_grass", "epos:dirt_slab", "epos:dirt_path_slab", "minecraft:gravel", "type:falling",
                "type:quicksand");
        group("natural_blocks", "type:budding", "type:crystal");
        group("natural_blocks", "type:sapling");
        group("natural_blocks", "type:leaves");
        group("natural_blocks", "#minecraft:leaves", "epos:creeping_berries");
        group("natural_blocks", "type:plant", "epos:dead_grass", "epos:creeper", "epos:hanging_strands");
        group("natural_blocks", "type:water_based_plant", "type:submerged_plant");
        group("natural_blocks", "epos:ground_litter");
        group("natural_blocks", "minecraft:raw_iron_block");
        group("natural_blocks", "type:ore");

        group("functional_blocks", "epos:assembly_bench", "epos:work_frame", "epos:fiber_rack", "epos:millstone", "epos:grindstone", "epos:vat", "epos:kettle");
        group("functional_blocks", "epos:forge", "epos:bellows", "epos:smithing_anvil", "epos:bloomery", "epos:ingot_mould");
        group("functional_blocks", "epos:hearth", "epos:ember", "epos:charcoal_pile", "epos:ash_layer", "epos:chimney", "epos:brick_chimney");
        group("functional_blocks", "epos:armour_stand", "epos:weapon_rack", "epos:weapon_stand");
        group("functional_blocks", "epos:bench_crate");
        group("functional_blocks", "epos:chopping_block");
        group("functional_blocks", "epos:table");
        group("functional_blocks", "epos:chair");
        group("functional_blocks", "epos:stool");
        group("functional_blocks", "epos:bench");
        group("functional_blocks", "epos:shelf");
        group("functional_blocks", "epos:pillory", "epos:shackles", "epos:headsman_block");
        group("functional_blocks", "epos:straw_bed", "epos:straw_litter");

        group("tools_and_utilities", "#c:tools/hammer", "epos:tongs", "epos:drawplate");
        group("tools_and_utilities", "part:tool");
        group("tools_and_utilities", "part:handle");
        group("tools_and_utilities", "epos:crucible");
        group("tools_and_utilities", "epos:liquid_bucket");
        group("tools_and_utilities", "epos:fire_drill", "epos:bandage");
        group("tools_and_utilities", "epos:info_book", "epos:lore_book", "epos:fencing_manual", "epos:blueprint");

        for (String weapon : new String[] {"dagger", "hunting_sword", "short_sword", "long_sword", "great_sword", "spear", "halberd", "cudgel", "mace", "war_hammer"}) {
            group("combat", "part:" + weapon);
        }
        group("combat", "epos:bow", "epos:crossbow", "minecraft:arrow", "minecraft:spectral_arrow");
        group("combat", "part:bow", "part:string", "part:tips", "part:backing");
        group("combat", "part:crossbow", "part:stock", "part:trigger", "part:stirrup");
        group("combat", "part:weapon", "weapon");
        group("combat", "part:guard");
        group("combat", "epos:shield");
        group("combat", "epos:equipment", "equip");

        group("food_and_drinks", "food", "epos:food", "epos:grain");

        group("ingredients", "#epos:raw_materials");
        group("ingredients", "bloom");
        group("ingredients", "#c:ingots");
        group("ingredients", "#c:nuggets");
        group("ingredients", "coin");
        group("ingredients", "plate");
        group("ingredients", "rod");
        group("ingredients", "wire");
        group("ingredients", "nails");
        group("ingredients", "chains", "forged");
        group("ingredients", "armor_plate", "helmet_bowl", "sallet_bowl", "kettle_hat_bowl", "shishak_bowl", "barbute_bowl", "great_helm_bowl", "bascinet_bowl",
                "breastplate", "peascod_plate", "mirror_plate", "lames", "backplate", "vambrace_tube", "greave_shell", "sabaton_shell",
                "gauntlet_plates", "mail_sheet");
        group("ingredients", "item");
        group("ingredients", "rock");
        group("ingredients", "#epos:planks");
        group("ingredients", "epos:firewood");
        group("ingredients", "#epos:leaves_ash");

        group("spawn_eggs", "epos:spawn_egg", "epos:npc_egg");
    }
}
