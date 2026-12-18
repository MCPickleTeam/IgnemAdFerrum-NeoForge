package net.picklejar.ignemadferrum.equipment;

import net.neoforged.bus.api.IEventBus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.ignemadferrum.combat.Wounds;
import net.picklejar.ignemadferrum.settings.Features;

public final class Carrying {
    public enum Preset {
        HARD(5, 0, 7), STANDARD(9, 0, 9), CASUAL(9, 9, 9);

        public final int hands;
        public final int base;
        public final int pouch;

        Preset(int hands, int base, int pouch) {
            this.hands = hands;
            this.base = base;
            this.pouch = pouch;
        }

        public static Preset of(String name) {
            for (Preset preset : values()) {
                if (preset.name().equalsIgnoreCase(name)) {
                    return preset;
                }
            }
            return HARD;
        }
    }

    public static volatile Preset preset = Preset.HARD;

    public static int hands() {
        return Features.on(Features.Feature.CARRYING) ? preset.hands : Inventory.SELECTION_SIZE;
    }

    public static int mainPlaces(Player player) {
        if (!Features.on(Features.Feature.CARRYING)) {
            return BAG_END - BAG_START;
        }
        return Math.min(BAG_END - BAG_START, preset.base + bagPlaces(player));
    }
    public static final int BAG_START = Inventory.SELECTION_SIZE;
    private static final int BAG_END = Inventory.INVENTORY_SIZE;

    public static final net.neoforged.neoforge.registries.datamaps.DataMapType<net.minecraft.world.item.Item, Integer> BAG_PLACES =
            net.neoforged.neoforge.registries.datamaps.DataMapType.builder(net.minecraft.resources.Identifier.fromNamespaceAndPath("iaf", "bag_places"),
                    net.minecraft.core.registries.Registries.ITEM, com.mojang.serialization.Codec.INT).synced(com.mojang.serialization.Codec.INT, true).build();

    private Carrying() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent event) -> event.register(BAG_PLACES));
        NeoForge.EVENT_BUS.addListener(Carrying::onTick);
    }

    public static int bagPlaces(Player player) {
        return places(Wounds.worn(player, EquipmentSlotKind.BAG));
    }

    public static int places(ItemStack bag) {
        if (bag.isEmpty()) {
            return 0;
        }
        Integer places = bag.typeHolder().getData(BAG_PLACES);
        return places == null ? 0 : Math.min(BAG_END - BAG_START - preset.base, Math.min(places, preset.pouch));
    }

    public static void pack(Player player, ItemStack bag) {
        int places = places(bag);
        if (places == 0) {
            return;
        }
        Inventory inventory = player.getInventory();
        List<ItemStack> contents = new ArrayList<>();
        for (int i = 0; i < places; i++) {
            contents.add(inventory.removeItemNoUpdate(BAG_START + preset.base + i));
        }
        bag.set(DataComponents.CONTAINER,
                ItemContainerContents.fromItems(contents));
    }

    public static void unpack(Player player, ItemStack bag) {
        int places = places(bag);
        var contents = bag.get(DataComponents.CONTAINER);
        if (places == 0 || contents == null) {
            return;
        }
        Inventory inventory = player.getInventory();
        NonNullList<ItemStack> items = NonNullList.withSize(places, ItemStack.EMPTY);
        contents.copyInto(items);
        for (int i = 0; i < places; i++) {
            if (!items.get(i).isEmpty()) {
                inventory.setItem(BAG_START + preset.base + i, items.get(i));
            }
        }
        bag.remove(DataComponents.CONTAINER);
    }

    public static boolean open(Player player, int index) {
        if (index < hands()) {
            return true;
        }
        if (index < BAG_START) {
            return false;
        }
        if (index < BAG_END) {
            return index - BAG_START < mainPlaces(player);
        }
        return true;
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0 || player.isSpectator()) {
            return;
        }
        Inventory inventory0 = player.getInventory();
        for (int index = 0; index < inventory0.getContainerSize(); index++) {
            if (Boolean.TRUE.equals(inventory0.getItem(index).get(net.picklejar.ignemadferrum.smithing.Smithing.RUSTED.get()))) {
                inventory0.setItem(index, net.picklejar.ignemadferrum.smithing.Rust.migrate(inventory0.getItem(index)));
            }
        }
        if (player.tickCount % 20 == 0 && bagPlaces(player) > 0) {
            net.picklejar.ignemadferrum.guide.Guide.did(player, "bag_worn");
        }
        Inventory inventory = player.getInventory();
        if (inventory.getSelectedSlot() >= hands()) {
            inventory.setSelectedSlot(hands() - 1);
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
