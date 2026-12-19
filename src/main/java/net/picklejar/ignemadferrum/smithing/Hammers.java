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

    public static void take(net.minecraft.server.level.ServerPlayer player) {
        var inventory = player.getInventory();
        if (is(player.getMainHandItem())) {
            return;
        }
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (!is(inventory.getItem(slot))) {
                continue;
            }
            if (net.minecraft.world.entity.player.Inventory.isHotbarSlot(slot)) {
                inventory.setSelectedSlot(slot);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(slot));
            } else {
                int held = inventory.getSelectedSlot();
                ItemStack hammer = inventory.getItem(slot);
                inventory.setItem(slot, inventory.getItem(held));
                inventory.setItem(held, hammer);
            }
            return;
        }
    }
}
