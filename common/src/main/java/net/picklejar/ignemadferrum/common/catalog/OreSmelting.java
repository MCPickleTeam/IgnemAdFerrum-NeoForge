package net.picklejar.ignemadferrum.common.catalog;

import java.util.List;

/**
 * No ore is smelted in a furnace or a blast furnace: metal comes out of ore only through the bloomery and the anvil
 * (smithing, docs/SMITHING.md). The vanilla recipes that smelt ore (raw ore and ore blocks, every kind) are disabled.
 */
public final class OreSmelting {
    private static final List<String> RECIPES = List.of(
            "minecraft:coal_from_blasting_coal_ore",
            "minecraft:coal_from_blasting_deepslate_coal_ore",
            "minecraft:coal_from_smelting_coal_ore",
            "minecraft:coal_from_smelting_deepslate_coal_ore",
            "minecraft:copper_ingot_from_blasting_copper_ore",
            "minecraft:copper_ingot_from_blasting_deepslate_copper_ore",
            "minecraft:copper_ingot_from_blasting_raw_copper",
            "minecraft:copper_ingot_from_smelting_copper_ore",
            "minecraft:copper_ingot_from_smelting_deepslate_copper_ore",
            "minecraft:copper_ingot_from_smelting_raw_copper",
            "minecraft:diamond_from_blasting_deepslate_diamond_ore",
            "minecraft:diamond_from_blasting_diamond_ore",
            "minecraft:diamond_from_smelting_deepslate_diamond_ore",
            "minecraft:diamond_from_smelting_diamond_ore",
            "minecraft:emerald_from_blasting_deepslate_emerald_ore",
            "minecraft:emerald_from_blasting_emerald_ore",
            "minecraft:emerald_from_smelting_deepslate_emerald_ore",
            "minecraft:emerald_from_smelting_emerald_ore",
            "minecraft:gold_ingot_from_blasting_deepslate_gold_ore",
            "minecraft:gold_ingot_from_blasting_gold_ore",
            "minecraft:gold_ingot_from_blasting_nether_gold_ore",
            "minecraft:gold_ingot_from_blasting_raw_gold",
            "minecraft:gold_ingot_from_smelting_deepslate_gold_ore",
            "minecraft:gold_ingot_from_smelting_gold_ore",
            "minecraft:gold_ingot_from_smelting_nether_gold_ore",
            "minecraft:gold_ingot_from_smelting_raw_gold",
            "minecraft:iron_ingot_from_blasting_deepslate_iron_ore",
            "minecraft:iron_ingot_from_blasting_iron_ore",
            "minecraft:iron_ingot_from_blasting_raw_iron",
            "minecraft:iron_ingot_from_smelting_deepslate_iron_ore",
            "minecraft:iron_ingot_from_smelting_iron_ore",
            "minecraft:iron_ingot_from_smelting_raw_iron",
            "minecraft:lapis_lazuli_from_blasting_deepslate_lapis_ore",
            "minecraft:lapis_lazuli_from_blasting_lapis_ore",
            "minecraft:lapis_lazuli_from_smelting_deepslate_lapis_ore",
            "minecraft:lapis_lazuli_from_smelting_lapis_ore",
            "minecraft:netherite_scrap",
            "minecraft:netherite_scrap_from_blasting",
            "minecraft:redstone_from_blasting_deepslate_redstone_ore",
            "minecraft:redstone_from_blasting_redstone_ore",
            "minecraft:redstone_from_smelting_deepslate_redstone_ore",
            "minecraft:redstone_from_smelting_redstone_ore");

    private OreSmelting() {
    }

    // the recipes switched off: they go into the optional iaf_vanilla_changes datapack (RunPackGenerator), not the mod's own data
    public static List<String> recipes() {
        return RECIPES;
    }

    public static void contribute() {
        // nothing in the mod's own data: the switched-off smelting lives in the iaf_vanilla_changes pack
    }
}
