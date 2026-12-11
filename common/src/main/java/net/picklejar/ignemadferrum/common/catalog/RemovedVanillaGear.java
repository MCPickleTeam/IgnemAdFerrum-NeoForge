package net.picklejar.ignemadferrum.common.catalog;

import dev.theroer.datacraft.common.data.PackContributions;
import java.util.ArrayList;
import java.util.List;

/**
 * The vanilla weapons and armour the mod replaces: listed once here, they make the item tag
 * {@code iaf:removed_vanilla_gear} (kept out of creative tabs, loot, trades and mobs' hands by the mod) and switch
 * their recipes off (their dyeing and smithing too).
 */
public final class RemovedVanillaGear {
    public static final String TAG = "iaf:removed_vanilla_gear";
    private static final String[] ARMOUR_MATERIALS = {"leather", "chainmail", "copper", "iron", "golden", "diamond", "netherite"};
    private static final String[] ARMOUR_PIECES = {"helmet", "chestplate", "leggings", "boots"};
    private static final String[] WEAPON_MATERIALS = {"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"};
    private static final String[] WEAPONS = {"sword", "spear", "axe"};   // the axes give way to the rusty axe

    private RemovedVanillaGear() {
    }

    public static List<String> items() {
        List<String> items = new ArrayList<>();
        for (String material : ARMOUR_MATERIALS) {
            for (String piece : ARMOUR_PIECES) {
                items.add(material + "_" + piece);
            }
        }
        for (String material : WEAPON_MATERIALS) {
            for (String weapon : WEAPONS) {
                items.add(material + "_" + weapon);
            }
        }
        items.add("mace");
        items.add("trident");
        return items;
    }

    /** The recipes that make them: chainmail and the trident have none, netherite is smithed, leather is dyed too. */
    public static List<String> recipes() {
        List<String> recipes = new ArrayList<>();
        for (String item : items()) {
            if (item.startsWith("chainmail_") || item.equals("trident")) {
                continue;
            }
            recipes.add("minecraft:" + item + (item.startsWith("netherite_") ? "_smithing" : ""));
            if (item.startsWith("leather_")) {
                recipes.add("minecraft:" + item + "_dyed");
            }
        }
        return recipes;
    }

    public static void contribute() {
        PackContributions.itemTag(TAG, items().stream().map(item -> "minecraft:" + item).toList());
        PackContributions.disableRecipes(recipes());
    }
}
