package net.picklejar.ignemadferrum.equipment;

import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.ignemadferrum.combat.Wounds;

/**
 * What a body can carry, as in Kingdom Come: the hands and belt hold five things (the five places of the hotbar), and
 * everything else goes in bags. A bag worn in its place (a pouch on the belt) opens places of its own in the
 * inventory, as many as it holds; with no bag there are none. The other places of the inventory are shut: nothing
 * is picked up into them or put in them, they are not shown, and whatever is left in them (a bag taken off) falls
 * into a free open place or, failing that, to the ground.
 */
public final class Carrying {
    /** The hotbar places one carries without a bag. */
    public static final int HANDS = 5;
    /** The first inventory place a bag opens (the vanilla main inventory). */
    public static final int BAG_START = Inventory.SELECTION_SIZE;
    private static final int BAG_END = Inventory.INVENTORY_SIZE;

    /** How many places each bag opens. */
    private static final Map<String, Integer> BAGS = Map.of("iaf:belt_pouch", 7);

    private Carrying() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Carrying::onTick);
    }

    /** How many places the worn bag opens (0 with none). */
    public static int bagPlaces(Player player) {
        return places(Wounds.worn(player, EquipmentSlotKind.BAG));
    }

    /** How many places a bag holds (0 for anything else). */
    public static int places(ItemStack bag) {
        if (bag.isEmpty()) {
            return 0;
        }
        return Math.min(BAG_END - BAG_START, BAGS.getOrDefault(BuiltInRegistries.ITEM.getKey(bag.getItem()).toString(), 0));
    }

    /**
     * A bag taken off: what lies in its places goes into it (kept on the bag itself, so it can be carried, stored or
     * handed over full), and the places close.
     */
    public static void pack(Player player, ItemStack bag) {
        int places = places(bag);
        if (places == 0) {
            return;
        }
        Inventory inventory = player.getInventory();
        java.util.List<ItemStack> contents = new java.util.ArrayList<>();
        for (int i = 0; i < places; i++) {
            contents.add(inventory.removeItemNoUpdate(BAG_START + i));
        }
        bag.set(net.minecraft.core.component.DataComponents.CONTAINER,
                net.minecraft.world.item.component.ItemContainerContents.fromItems(contents));
    }

    /** A bag put on: what it holds is laid out in the places it opens. */
    public static void unpack(Player player, ItemStack bag) {
        int places = places(bag);
        var contents = bag.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (places == 0 || contents == null) {
            return;
        }
        Inventory inventory = player.getInventory();
        net.minecraft.core.NonNullList<ItemStack> items = net.minecraft.core.NonNullList.withSize(places, ItemStack.EMPTY);
        contents.copyInto(items);
        for (int i = 0; i < places; i++) {
            if (!items.get(i).isEmpty()) {
                inventory.setItem(BAG_START + i, items.get(i));
            }
        }
        bag.remove(net.minecraft.core.component.DataComponents.CONTAINER);
    }

    /** Whether an inventory place (vanilla index) can be used now; armour and the off hand always can. */
    public static boolean open(Player player, int index) {
        if (index < HANDS) {
            return true;
        }
        if (index < BAG_START) {
            return false;
        }
        if (index < BAG_END) {
            return index - BAG_START < bagPlaces(player);
        }
        return true;
    }

    /** Whatever lies in a shut place moves to an open one, or falls; the hand never rests on a shut place. */
    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0 || player.isSpectator()) {
            return;
        }
        Inventory inventory = player.getInventory();
        if (inventory.getSelectedSlot() >= HANDS) {
            inventory.setSelectedSlot(HANDS - 1);
        }
        for (int index = 0; index < BAG_END; index++) {
            if (open(player, index) || inventory.getItem(index).isEmpty()) {
                continue;
            }
            ItemStack stack = inventory.removeItemNoUpdate(index);
            if (!inventory.add(stack) || !stack.isEmpty()) {
                player.drop(stack, false);
            }
        }
    }
}
