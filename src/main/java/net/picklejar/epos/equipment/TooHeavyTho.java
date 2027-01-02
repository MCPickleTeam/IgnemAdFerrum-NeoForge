package net.picklejar.epos.equipment;

import net.minecraft.core.registries.BuiltInRegistries;
import net.picklejar.epos.smithing.Smithing;
import org.jspecify.annotations.Nullable;
import net.picklejar.epos.smithing.HeadKinds;
import net.picklejar.epos.smithing.ModularTools;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.minecraft.world.item.Item;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;
import java.util.Optional;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import net.picklejar.epos.guide.Guide;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.bus.api.IEventBus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.settings.Features;

public final class TooHeavyTho {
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
            return STANDARD;
        }
    }

    public static volatile Preset preset = Preset.STANDARD;

    public static boolean limited() {
        return Features.on(Features.Feature.CARRYING);
    }

    public static int hands() {
        return limited() ? preset.hands : Inventory.SELECTION_SIZE;
    }

    public static int mainPlaces(Player player) {
        if (!limited()) {
            return BAG_END - BAG_START;
        }
        return Math.min(BAG_END - BAG_START, preset.base + bagPlaces(player));
    }
    public static final int BAG_START = Inventory.SELECTION_SIZE;
    private static final int BAG_END = Inventory.INVENTORY_SIZE;

    public static final net.neoforged.neoforge.registries.datamaps.DataMapType<net.minecraft.world.item.Item, Integer> BAG_PLACES =
            net.neoforged.neoforge.registries.datamaps.DataMapType.builder(net.minecraft.resources.Identifier.fromNamespaceAndPath("epos", "bag_places"),
                    net.minecraft.core.registries.Registries.ITEM, com.mojang.serialization.Codec.INT).synced(com.mojang.serialization.Codec.INT, true).build();

    public record Holds(Optional<TagKey<Item>> items, List<String> heads, int ticks) {
        static final Codec<Holds> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.codec(Registries.ITEM).optionalFieldOf("items").forGetter(Holds::items),
                Codec.STRING.listOf().optionalFieldOf("heads", List.of()).forGetter(Holds::heads),
                Codec.INT.optionalFieldOf("ticks", 10).forGetter(Holds::ticks)).apply(instance, Holds::new));

        public boolean takes(ItemStack stack) {
            return items.isPresent() && stack.is(items.get()) || !heads.isEmpty() && ModularTools.isTool(stack) && heads.contains(ModularTools.headKind(stack));
        }

        public boolean sheath() {
            return !heads.isEmpty();
        }
    }

    public static final DataMapType<Item, Holds> BAG_HOLDS = DataMapType.builder(Identifier.fromNamespaceAndPath("epos", "bag_holds"),
            Registries.ITEM, Holds.CODEC).synced(Holds.CODEC, true).build();
    public static final List<EquipmentSlotKind> BELT = List.of(EquipmentSlotKind.BAG, EquipmentSlotKind.BELT);

    private TooHeavyTho() {
    }

    private static final TagKey<Item> BULKY = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("epos", "bulky"));

    public static boolean bulky(ItemStack stack) {
        return stack.is(BULKY) || stack.getItem() instanceof EquipmentItem item && item.kind() == EquipmentSlotKind.CUIRASS
                || ModularTools.isTool(stack) && HeadKinds.of(ModularTools.headKind(stack)).bulky();
    }

    private static boolean lets(ItemStack bag, ItemStack stack) {
        Holds holds = holds(bag);
        return bag.isEmpty() || (holds != null ? holds.takes(stack) : !limited() || !bulky(stack));
    }

    public static @Nullable Holds holds(ItemStack bag) {
        return bag.isEmpty() ? null : bag.typeHolder().getData(BAG_HOLDS);
    }

    public static int start(Player player, EquipmentSlotKind kind) {
        return BAG_START + preset.base + (kind == EquipmentSlotKind.BELT ? places(Wounds.worn(player, EquipmentSlotKind.BAG)) : 0);
    }

    public static ItemStack holder(Player player, int index) {
        for (EquipmentSlotKind kind : BELT) {
            int from = index - start(player, kind);
            ItemStack bag = Wounds.worn(player, kind);
            if (from >= 0 && from < places(bag)) {
                return bag;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean takes(Player player, int index, ItemStack stack) {
        if (index < BAG_START || index >= BAG_END) {
            return true;
        }
        return lets(holder(player, index), stack);
    }

    public static int free(Player player, ItemStack stack) {
        int free = -1;
        for (int i = 0; i < BAG_END; i++) {
            if (!open(player, i) || !player.getInventory().getItem(i).isEmpty()) {
                continue;
            }
            ItemStack bag = i < BAG_START ? ItemStack.EMPTY : holder(player, i);
            if (!lets(bag, stack)) {
                continue;
            }
            if (holds(bag) != null) {
                return i;
            }
            if (free < 0) {
                free = i;
            }
        }
        return free;
    }

    private static final int LARGE = 9;

    public static boolean large(ItemStack bag) {
        Integer places = bag.typeHolder().getData(BAG_PLACES);
        return places != null && places >= LARGE;
    }

    public static float fill(ItemStack bag) {
        Float shown = bag.get(Smithing.BAG_FILL.get());
        if (shown != null) {
            return shown;
        }
        var contents = bag.get(DataComponents.CONTAINER);
        int places = places(bag);
        return contents == null || places == 0 ? 0 : Math.min(1, contents.nonEmptyItemCopyStream().count() / (float) places);
    }

    public static ItemStack sheathFor(ItemStack blade) {
        for (var entry : BuiltInRegistries.ITEM.getDataMap(BAG_HOLDS).entrySet()) {
            if (entry.getValue().sheath() && entry.getValue().takes(blade)) {
                return new ItemStack(BuiltInRegistries.ITEM.getValueOrThrow(entry.getKey()));
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean onlyFor(Player player, int index) {
        return index >= BAG_START && index < BAG_END && holds(holder(player, index)) != null;
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent event) -> {
            event.register(BAG_PLACES);
            event.register(BAG_HOLDS);
        });
        NeoForge.EVENT_BUS.addListener(TooHeavyTho::onTick);
        NeoForge.EVENT_BUS.addListener((ItemEntityPickupEvent.Pre event) -> {
            if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative() && !event.getItemEntity().hasPickUpDelay()
                    && player.getInventory().getFreeSlot() < 0 && player.getInventory().getSlotWithRemainingSpace(event.getItemEntity().getItem()) < 0) {
                Guide.did(player, "pockets_full");
            }
        });
    }

    public static int bagPlaces(Player player) {
        return places(Wounds.worn(player, EquipmentSlotKind.BAG)) + places(Wounds.worn(player, EquipmentSlotKind.BELT));
    }

    public static int places(ItemStack bag) {
        if (bag.isEmpty()) {
            return 0;
        }
        Integer places = bag.typeHolder().getData(BAG_PLACES);
        return places == null ? 0 : Math.min(BAG_END - BAG_START - preset.base, Math.min(places, preset.pouch));
    }

    static void pack(Player player, EquipmentSlotKind kind) {
        ItemStack bag = Wounds.worn(player, kind);
        int start = start(player, kind);
        int places = places(bag);
        if (places == 0) {
            return;
        }
        Inventory inventory = player.getInventory();
        List<ItemStack> contents = new ArrayList<>();
        for (int i = 0; i < places; i++) {
            contents.add(inventory.removeItemNoUpdate(start + i));
        }
        bag.set(DataComponents.CONTAINER,
                ItemContainerContents.fromItems(contents));
    }

    static void unpack(Player player, EquipmentSlotKind kind) {
        ItemStack bag = Wounds.worn(player, kind);
        int start = start(player, kind);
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
                inventory.setItem(start + i, items.get(i));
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
        if (player.tickCount % 20 == 0 && bagPlaces(player) > 0) {
            net.picklejar.epos.guide.Guide.did(player, "bag_worn");
        }
        for (EquipmentSlotKind kind : BELT) {
            if (!kind.accepts(Wounds.worn(player, kind))) {
                player.getInventory().placeItemBackInInventory(PlayerEquipment.of(player).removeItem(kind.keptIndex(), 1));
            }
        }
        Inventory inventory = player.getInventory();
        if (inventory.getSelectedSlot() >= hands() && inventory.getSelectedSlot() != RightHand.PLACE) {
            inventory.setSelectedSlot(hands() - 1);
        }
        for (int index = 0; index < BAG_END; index++) {
            if (inventory.getItem(index).isEmpty() || open(player, index) && takes(player, index, inventory.getItem(index))) {
                continue;
            }
            ItemStack stack = inventory.removeItemNoUpdate(index);
            if (!inventory.add(stack) || !stack.isEmpty()) {
                player.drop(stack, false);
            }
        }
    }
}
