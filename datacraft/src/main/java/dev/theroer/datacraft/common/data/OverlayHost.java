package dev.theroer.datacraft.common.data;

/**
 * Describes the base block an ore overlay can mimic.
 */
public enum OverlayHost implements OverlayHostSpec {
    STONE("", "minecraft:stone", "minecraft:block/stone", "minecraft:stone_ore_replaceables"),
    DIORITE("diorite_", "minecraft:diorite", "minecraft:block/diorite", "minecraft:stone_ore_replaceables"),
    GRANITE("granite_", "minecraft:granite", "minecraft:block/granite", "minecraft:stone_ore_replaceables"),
    ANDESITE("andesite_", "minecraft:andesite", "minecraft:block/andesite", "minecraft:stone_ore_replaceables"),
    TUFF("tuff_", "minecraft:tuff", "minecraft:block/tuff", "minecraft:stone_ore_replaceables"),
    DEEPSLATE("deepslate_", "minecraft:deepslate", "minecraft:block/deepslate", "minecraft:deepslate_ore_replaceables"),
    BASALT("basalt_", "minecraft:basalt", "minecraft:block/basalt_side", "minecraft:base_stone_nether"),
    BLACKSTONE("blackstone_", "minecraft:blackstone", "minecraft:block/blackstone", "minecraft:base_stone_nether"),
    NETHERRACK("nether_", "minecraft:netherrack", "minecraft:block/netherrack", "minecraft:base_stone_nether"),
    END_STONE("end_", "minecraft:end_stone", "minecraft:block/end_stone", "minecraft:end_stones");

    private final String prefix;
    private final String baseBlockId;
    private final String baseTexture;
    private final String targetTag;

    OverlayHost(String prefix, String baseBlockId, String baseTexture, String targetTag) {
        this.prefix = prefix;
        this.baseBlockId = baseBlockId;
        this.baseTexture = baseTexture;
        this.targetTag = targetTag;
    }

    public String prefix() {
        return prefix;
    }

    public String applyToName(String baseName) {
        return prefix.isEmpty() ? baseName : prefix + baseName;
    }

    public String baseBlockId() {
        return baseBlockId;
    }

    public String baseTexture() {
        return baseTexture;
    }

    public String targetTag() {
        return targetTag;
    }
}
