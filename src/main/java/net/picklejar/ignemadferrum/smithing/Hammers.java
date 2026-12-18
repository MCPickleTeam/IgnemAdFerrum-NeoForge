package net.picklejar.ignemadferrum.smithing;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class Hammers {
    public static final TagKey<Item> TAG = ItemTags.create(Identifier.fromNamespaceAndPath("c", "tools/hammer"));

    private Hammers() {
    }

    public static boolean is(ItemStack stack) {
        return stack.is(TAG) || ModularTools.isHammer(stack);
    }
}
