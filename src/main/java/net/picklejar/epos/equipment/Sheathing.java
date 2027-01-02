package net.picklejar.epos.equipment;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.network.SwingS2C;
import net.picklejar.epos.smithing.HeadKinds;
import net.picklejar.epos.smithing.ModularTools;

public final class Sheathing {
    public static final float DRAWN = 0.42F;
    public static final int HIP = 0;
    public static final int HEAD = 1;
    public static final int BACK = 2;
    private static final int BOW_TICKS = 12;

    private record Move(long at, Consumer<ServerPlayer> done) {
    }

    private static final Map<UUID, Move> MOVES = ServerState.perServer(new HashMap<>());
    private static final Map<UUID, Integer> BEFORE = ServerState.perServer(new HashMap<>());
    private static final Map<UUID, Integer> BOW = ServerState.perServer(new HashMap<>());

    private Sheathing() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Move move = MOVES.get(player.getUUID());
                if (move != null && player.level().getGameTime() >= move.at()) {
                    MOVES.remove(player.getUUID());
                    if (player.isAlive()) {
                        move.done().accept(player);
                    }
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            MOVES.remove(event.getEntity().getUUID());
            BEFORE.remove(event.getEntity().getUUID());
            BOW.remove(event.getEntity().getUUID());
        });
    }

    static boolean busy(ServerPlayer player) {
        return MOVES.containsKey(player.getUUID());
    }

    public static boolean move(ServerPlayer player, int where, boolean forward, int ticks, float middle, Consumer<ServerPlayer> done) {
        if (player.isSpectator() || !player.isAlive() || player.isUsingItem() || busy(player)) {
            return false;
        }
        MOVES.put(player.getUUID(), new Move(player.level().getGameTime() + Math.round(ticks * (forward ? middle : 1 - middle)), done));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SwingS2C(player.getId(), forward ? SwingS2C.DRAW : SwingS2C.SHEATHE, where, ticks, ticks));
        return true;
    }

    public static void toggle(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        ItemStack held = player.getMainHandItem();
        int selected = inventory.getSelectedSlot();
        for (EquipmentSlotKind kind : TooHeavyTho.BELT) {
            TooHeavyTho.Holds holds = TooHeavyTho.holds(Wounds.worn(player, kind));
            int place = TooHeavyTho.start(player, kind);
            if (holds != null && holds.sheath() && holds.takes(held) && inventory.getItem(place).isEmpty()) {
                move(player, HIP, false, holds.ticks(), DRAWN, done -> putAway(done, held, selected, place, holds.ticks()));
                return;
            }
        }
        Integer home = bow(held) ? BOW.get(player.getUUID()) : null;
        if (home != null) {
            move(player, BACK, false, BOW_TICKS, DRAWN, done -> {
                BOW.remove(done.getUUID());
                putAway(done, held, selected, home, BOW_TICKS);
            });
            return;
        }
        for (EquipmentSlotKind kind : TooHeavyTho.BELT) {
            TooHeavyTho.Holds holds = TooHeavyTho.holds(Wounds.worn(player, kind));
            int place = TooHeavyTho.start(player, kind);
            if (holds != null && holds.sheath() && !inventory.getItem(place).isEmpty()) {
                draw(player, HIP, place, hand(player), holds.ticks());
                return;
            }
        }
        int place = bowPlace(player);
        if (place < 0) {
            player.sendSystemMessage(Component.translatable("equipment.epos.sheathe_none"), true);
        } else if (draw(player, BACK, place, place < TooHeavyTho.hands() || place == RightHand.PLACE ? place : hand(player), BOW_TICKS)) {
            BOW.put(player.getUUID(), place);
        }
    }

    private static boolean bow(ItemStack stack) {
        return ModularTools.isTool(stack) && HeadKinds.of(ModularTools.headKind(stack)).shoots();
    }

    private static int bowPlace(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (i != inventory.getSelectedSlot() && TooHeavyTho.open(player, i) && bow(inventory.getItem(i))) {
                return i;
            }
        }
        return inventory.getSelectedSlot() != RightHand.PLACE && bow(inventory.getItem(RightHand.PLACE)) ? RightHand.PLACE : -1;
    }

    private static int hand(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        if (inventory.getSelectedItem().isEmpty()) {
            return inventory.getSelectedSlot();
        }
        for (int i = 0; i < TooHeavyTho.hands(); i++) {
            if (inventory.getItem(i).isEmpty()) {
                return i;
            }
        }
        return RightHand.free(player) ? RightHand.PLACE : -1;
    }

    private static boolean draw(ServerPlayer player, int where, int from, int to, int ticks) {
        if (to < 0) {
            player.sendSystemMessage(Component.translatable("equipment.epos.sheathe_full"), true);
            return false;
        }
        ItemStack weapon = player.getInventory().getItem(from);
        int before = player.getInventory().getSelectedSlot();
        boolean begun = move(player, where, true, ticks, DRAWN, done -> {
            if (carry(done, weapon, from, to)) {
                RightHand.select(done, to);
                sound(done, true, where, ticks);
            }
        });
        if (begun) {
            BEFORE.put(player.getUUID(), before);
            if (from != to) {
                RightHand.select(player, to);
            }
        }
        return begun;
    }

    private static void putAway(ServerPlayer player, ItemStack weapon, int from, int to, int ticks) {
        Inventory inventory = player.getInventory();
        if (from != to && !TooHeavyTho.takes(player, to, weapon) || !carry(player, weapon, from, to)) {
            return;
        }
        Integer before = BEFORE.remove(player.getUUID());
        if (before != null && (before < TooHeavyTho.hands() || before == RightHand.PLACE && !inventory.getItem(before).isEmpty())) {
            RightHand.select(player, before);
        }
        sound(player, false, HIP, ticks);
    }

    private static boolean carry(ServerPlayer player, ItemStack weapon, int from, int to) {
        Inventory inventory = player.getInventory();
        if (inventory.getItem(from) != weapon || from != to && (!TooHeavyTho.open(player, to) || !inventory.getItem(to).isEmpty())) {
            return false;
        }
        if (from != to) {
            inventory.setItem(from, ItemStack.EMPTY);
            inventory.setItem(to, weapon);
        }
        return true;
    }

    private static void sound(ServerPlayer player, boolean draw, int where, int ticks) {
        float low = 1.4F - ticks * 0.03F;
        player.level().playSound(null, player.blockPosition(), draw && where == HIP ? SoundEvents.TRIDENT_RETURN : SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                SoundSource.PLAYERS, 0.6F, draw ? low + 0.5F : low);
    }
}
