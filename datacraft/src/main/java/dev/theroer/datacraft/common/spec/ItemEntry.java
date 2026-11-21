package dev.theroer.datacraft.common.spec;

import java.util.List;

/**
 * Simple representation of an item used by datagen.
 */
public record ItemEntry(
        String id,
        String texture,
        boolean handheld,
        List<CreativeTabEntry> tabs,
        List<String> tags,
        float modelScale,
        WeaponSpec weaponSpec,
        FoodSpec food) {

    public ItemEntry(String id, String texture, boolean handheld) {
        this(id, texture, handheld, List.of(), List.of(), 1.0f, null, null);
    }

    public ItemEntry(String id, String texture, boolean handheld, List<CreativeTabEntry> tabs, List<String> tags) {
        this(id, texture, handheld, tabs, tags, 1.0f, null, null);
    }

    public String modelParent() {
        return handheld ? "minecraft:item/handheld" : "minecraft:item/generated";
    }

    public record WeaponSpec(ToolTier tier, float attackDamage, float attackSpeed) {}

    public record FoodSpec(int nutrition, float saturation, boolean alwaysEdible) {}
}
