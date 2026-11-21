package dev.theroer.datacraft.common.catalog.items;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;

/**
 * Opinionated presets for common item shapes (materials, handhelds, food, etc.).
 */
public final class ItemPresets {
    public static final List<CreativeTabEntry> INGREDIENT_TABS = List.of(new CreativeTabEntry("minecraft:ingredients"));
    public static final List<CreativeTabEntry> COMBAT_TABS = List.of(new CreativeTabEntry("minecraft:combat"));
    public static final List<CreativeTabEntry> FOOD_TABS = List.of(new CreativeTabEntry("minecraft:food_and_drink"));

    private ItemPresets() {
    }

    /**
     * Simple material/ingredient item (generated model) with optional extra tabs/tags.
     */
    public static ItemEntry material(String id, CreativeTabEntry... extraTabs) {
        return material(id, id, List.of(), List.of(extraTabs));
    }

    public static ItemEntry material(String id, List<String> tags, CreativeTabEntry... extraTabs) {
        return material(id, id, tags, List.of(extraTabs));
    }

    public static ItemEntry material(String id, String texture, List<CreativeTabEntry> extraTabs) {
        return material(id, texture, List.of(), extraTabs);
    }

    public static ItemEntry material(String id, String texture, List<String> tags, List<CreativeTabEntry> extraTabs) {
        return new ItemEntry(id, texture, false, mergeTabs(INGREDIENT_TABS, extraTabs), mergeTags(tags), 1.0f, null, null);
    }

    /**
     * Handheld/weapon-style item (handheld model) with combat tabs by default.
     */
    public static ItemEntry handheld(String id, CreativeTabEntry... extraTabs) {
        return handheld(id, id, List.of(extraTabs));
    }

    public static ItemEntry handheld(String id, String texture, List<CreativeTabEntry> extraTabs) {
        return handheld(id, texture, List.of(), extraTabs);
    }

    public static ItemEntry handheld(String id, String texture, List<String> tags, List<CreativeTabEntry> extraTabs) {
        return new ItemEntry(id, texture, true, mergeTabs(COMBAT_TABS, extraTabs), mergeTags(tags), 2.0f, null, null);
    }

    /**
     * Food-style item (generated model) with food tab by default.
     */
    public static ItemEntry food(String id, CreativeTabEntry... extraTabs) {
        return food(id, id, List.of(extraTabs));
    }

    public static ItemEntry food(String id, String texture, List<CreativeTabEntry> extraTabs) {
        return food(id, texture, new ItemEntry.FoodSpec(2, 0.1f, false), extraTabs);
    }

    public static ItemEntry food(String id, String texture, ItemEntry.FoodSpec foodSpec,
            List<CreativeTabEntry> extraTabs) {
        return new ItemEntry(id, texture, false, mergeTabs(FOOD_TABS, extraTabs), List.of(), 1.0f, null, foodSpec);
    }

    /**
     * Weapon-style item with combat tabs, handheld model and attack stats.
     */
    public static ItemEntry weapon(String id, ToolTier tier, float attackDamage, float attackSpeed,
            CreativeTabEntry... extraTabs) {
        return weapon(id, id, tier, attackDamage, attackSpeed, List.of(extraTabs));
    }

    public static ItemEntry weapon(String id, String texture, ToolTier tier, float attackDamage, float attackSpeed,
            List<CreativeTabEntry> extraTabs) {
        return new ItemEntry(id, texture, true, mergeTabs(COMBAT_TABS, extraTabs), List.of(), 2.0f,
                new ItemEntry.WeaponSpec(tier, attackDamage, attackSpeed), null);
    }

    private static List<CreativeTabEntry> mergeTabs(List<CreativeTabEntry> base, List<CreativeTabEntry> extra) {
        Set<CreativeTabEntry> merged = new LinkedHashSet<>(base);
        merged.addAll(extra);
        return List.copyOf(merged);
    }

    private static List<String> mergeTags(List<String> tags) {
        return tags == null ? List.of() : List.copyOf(new ArrayList<>(new LinkedHashSet<>(tags)));
    }
}
