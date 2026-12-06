package net.picklejar.ignemadferrum.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * What a player wears in the places vanilla has no slot for ({@link EquipmentSlotKind#KEPT}): kept with the player,
 * dropped on death unless the world keeps inventories. How it protects is worked out by the combat rule.
 */
public final class PlayerEquipment implements Container {

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    public static final Supplier<AttachmentType<PlayerEquipment>> EQUIPMENT = ATTACHMENT_TYPES.register("equipment",
            () -> AttachmentType.builder(PlayerEquipment::new).serialize(PlayerEquipment.CODEC).copyOnDeath()
                    // the wearer's client knows what is worn and how worn it is (the condition screen, the inventory)
                    .sync((holder, to) -> holder == to, PlayerEquipment.STREAM_CODEC).build());

    static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, PlayerEquipment>
            STREAM_CODEC = ItemStack.OPTIONAL_STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()).map(
                    list -> {
                        PlayerEquipment equipment = new PlayerEquipment();
                        for (int i = 0; i < Math.min(list.size(), equipment.items.size()); i++) {
                            equipment.items.set(i, list.get(i));
                        }
                        return equipment;
                    },
                    equipment -> List.copyOf(equipment.items));

    static final MapCodec<PlayerEquipment> CODEC = ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").xmap(
            list -> {
                PlayerEquipment equipment = new PlayerEquipment();
                for (int i = 0; i < Math.min(list.size(), equipment.items.size()); i++) {
                    equipment.items.set(i, list.get(i));
                }
                return equipment;
            },
            equipment -> List.copyOf(equipment.items));

    private final NonNullList<ItemStack> items = NonNullList.withSize(EquipmentSlotKind.KEPT.length, ItemStack.EMPTY);
    /** The player wearing it, once known (to update their armour when something changes). */
    private Player owner;

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(PlayerEquipment::onDeath);
    }

    public static PlayerEquipment of(Player player) {
        PlayerEquipment equipment = player.getData(EQUIPMENT.get());
        equipment.owner = player;
        return equipment;
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY)) {
            return;
        }
        PlayerEquipment equipment = of(player);
        equipment.bagLeaving(BAG);                              // the bag falls with what is in it
        for (int i = 0; i < equipment.items.size(); i++) {
            ItemStack stack = equipment.items.get(i);
            if (!stack.isEmpty()) {
                player.drop(stack, true, false);
                equipment.items.set(i, ItemStack.EMPTY);
            }
        }
    }

    /** The item worn in a place the mod keeps. */
    public ItemStack get(EquipmentSlotKind kind) {
        int index = kind.keptIndex();
        return index < 0 ? ItemStack.EMPTY : items.get(index);
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    private static final int BAG = EquipmentSlotKind.BAG.keptIndex();

    /** The bag leaves its place: what lies in its places goes into it first. */
    private void bagLeaving(int slot) {
        if (slot == BAG && owner instanceof ServerPlayer && !items.get(slot).isEmpty()) {
            Carrying.pack(owner, items.get(slot));
        }
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        bagLeaving(slot);
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        bagLeaving(slot);
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        // the server alone packs and unpacks bags (the client is told the result); the same bag set again (a sync)
        // changes nothing
        if (stack != items.get(slot) && !ItemStack.matches(stack, items.get(slot))) {
            bagLeaving(slot);
            items.set(slot, stack);
            if (slot == BAG && owner instanceof ServerPlayer) {
                Carrying.unpack(owner, stack);              // the bag put on lays out what it holds
            }
        }
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
        // saved with the player; the combat rule reads the layers directly; the wearer's client is told
        if (owner instanceof ServerPlayer player) {
            player.syncData(EQUIPMENT);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }
}
