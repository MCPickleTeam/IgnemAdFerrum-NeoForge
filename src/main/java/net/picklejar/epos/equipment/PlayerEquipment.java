package net.picklejar.epos.equipment;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.epos.Epos;

public final class PlayerEquipment implements Container {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Epos.MODID);
    public static final Supplier<AttachmentType<PlayerEquipment>> EQUIPMENT = ATTACHMENT_TYPES.register("equipment",
            () -> AttachmentType.builder(PlayerEquipment::new).serialize(PlayerEquipment.CODEC).copyOnDeath()
                    .sync((holder, to) -> holder == to, PlayerEquipment.STREAM_CODEC).build());

    static final StreamCodec<RegistryFriendlyByteBuf, PlayerEquipment>
            STREAM_CODEC = ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()).map(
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
                || player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        PlayerEquipment equipment = of(player);
        equipment.pack();
        for (int i = 0; i < equipment.items.size(); i++) {
            ItemStack stack = equipment.items.get(i);
            if (!stack.isEmpty()) {
                player.drop(stack, true, false);
                equipment.items.set(i, ItemStack.EMPTY);
            }
        }
    }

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

    private void pack() {
        if (owner instanceof ServerPlayer) {
            TooHeavyTho.BELT.forEach(kind -> TooHeavyTho.pack(owner, kind));
        }
    }

    private ItemStack changing(int slot, Supplier<ItemStack> change) {
        boolean belt = TooHeavyTho.BELT.contains(EquipmentSlotKind.KEPT[slot]) && owner instanceof ServerPlayer;
        if (belt) {
            pack();
        }
        ItemStack result = change.get();
        if (belt) {
            TooHeavyTho.BELT.forEach(kind -> TooHeavyTho.unpack(owner, kind));
        }
        return result;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = changing(slot, () -> ContainerHelper.removeItem(items, slot, amount));
        setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return changing(slot, () -> ContainerHelper.takeItem(items, slot));
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (stack != items.get(slot) && !ItemStack.matches(stack, items.get(slot))) {
            changing(slot, () -> items.set(slot, stack));
        }
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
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
