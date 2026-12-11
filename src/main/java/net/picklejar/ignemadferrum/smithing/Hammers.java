package net.picklejar.ignemadferrum.smithing;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Hammers, for the smithing to come (the anvil, the smithing bench): any item in the common tag {@code c:tools/hammer}
 * is a hammer, whatever mod made it. DataCraft puts every weapon of the hammer form there by itself.
 */
public final class Hammers {
    public static final TagKey<Item> TAG = ItemTags.create(Identifier.fromNamespaceAndPath("c", "tools/hammer"));

    private Hammers() {
    }

    /** Whether this can strike at the anvil. */
    public static boolean is(ItemStack stack) {
        return stack.is(TAG) || ModularTools.isHammer(stack);   // a hammer head on a handle, put together at the bench
    }
}
