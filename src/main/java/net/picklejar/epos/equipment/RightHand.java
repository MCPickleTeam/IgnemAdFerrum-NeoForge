package net.picklejar.epos.equipment;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.epos.handler.ServerState;

public final class RightHand {
    public static final int PLACE = Inventory.SLOT_SADDLE;

    private static final Map<UUID, Integer> BEFORE = ServerState.perServer(new HashMap<>());
    private static final Map<UUID, ItemStack> SENT = ServerState.perServer(new HashMap<>());

    private RightHand() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                tick(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> SENT.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> SENT.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> SENT.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            SENT.remove(event.getEntity().getUUID());
            BEFORE.remove(event.getEntity().getUUID());
        });
    }

    private static void tick(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        ItemStack held = inventory.getItem(PLACE);
        if (inventory.getSelectedSlot() != PLACE) {
            BEFORE.put(player.getUUID(), inventory.getSelectedSlot());
        } else if (held.isEmpty() && !Sheathing.busy(player)) {
            select(player, Math.min(BEFORE.getOrDefault(player.getUUID(), 0), TooHeavyTho.hands() - 1));
        }
        if (!ItemStack.matches(held, SENT.getOrDefault(player.getUUID(), ItemStack.EMPTY))) {
            show(player);
        }
    }

    private static void show(ServerPlayer player) {
        SENT.put(player.getUUID(), player.getInventory().getItem(PLACE).copy());
        player.connection.send(player.getInventory().createInventoryUpdatePacket(PLACE));
    }

    public static boolean open(Player player) {
        return player.getInventory().getSelectedSlot() == PLACE || !player.getInventory().getItem(PLACE).isEmpty();
    }

    public static boolean free(Player player) {
        return player.getInventory().getItem(PLACE).isEmpty();
    }

    public static void take(ServerPlayer player, ItemStack stack) {
        player.getInventory().setItem(PLACE, stack);
        show(player);
        select(player, PLACE);
    }

    public static void select(ServerPlayer player, int place) {
        player.getInventory().setSelectedSlot(place);
        player.connection.send(new ClientboundSetHeldSlotPacket(place));
    }

    public static int next(int selected, int step, int hands, boolean holds) {
        int at = selected == PLACE ? hands : Math.min(selected, hands - 1);
        int next = Math.floorMod(at + step, holds ? hands + 1 : hands);
        return next == hands ? PLACE : next;
    }
}
