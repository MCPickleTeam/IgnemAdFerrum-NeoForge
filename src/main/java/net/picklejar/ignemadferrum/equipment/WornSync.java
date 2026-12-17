package net.picklejar.ignemadferrum.equipment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.combat.Wounds;
import net.picklejar.ignemadferrum.entity.Bandit;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.WornS2C;
import net.picklejar.ignemadferrum.smithing.Smithing;

/** Tells everyone around what each player wears (when it changes, and to whoever starts seeing them). */
public final class WornSync {
    private static final Map<UUID, List<String>> LAST_SENT = ServerState.perServer(new HashMap<>());

    private WornSync() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0) {
                List<String> worn = worn(player);
                if (!worn.equals(LAST_SENT.get(player.getUUID()))) {
                    LAST_SENT.put(player.getUUID(), worn);
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new WornS2C(player.getId(), worn));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getTarget() instanceof Player seen && event.getEntity() instanceof ServerPlayer watcher) {
                PacketDistributor.sendToPlayer(watcher, new WornS2C(seen.getId(), worn(seen)));
            } else if (event.getTarget() instanceof Bandit bandit
                    && event.getEntity() instanceof ServerPlayer watcher) {
                PacketDistributor.sendToPlayer(watcher, new WornS2C(bandit.getId(), entries(bandit.wornList())));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                LAST_SENT.remove(event.getEntity().getUUID()));
    }

    static List<String> worn(Player player) {
        List<ItemStack> stacks = new ArrayList<>();
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            stacks.add(Wounds.worn(player, kind));
        }
        return entries(stacks);
    }

    // what is worn, place by place (in the order of the slot kinds), as the entries sent to clients
    public static List<String> entries(List<ItemStack> worn) {
        List<String> ids = new ArrayList<>();
        for (ItemStack stack : worn) {
            if (stack.isEmpty()) {
                ids.add("");
                continue;
            }
            // the id, and after # how dirty, bloody and wet it is (a digit each, 0..9), so others see it on them
            // and after a second # its dye, if dyed
            var dyed = stack.get(DataComponents.DYED_COLOR);
            ids.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + variant(stack) + "#" + digit(stack, Soiling.DIRT)
                    + digit(stack, Soiling.BLOOD) + digit(stack, Soiling.WET)
                    + (dyed == null ? "" : String.format("#%06x", dyed.rgb() & 0xFFFFFF)));
        }
        return ids;
    }

    // how a piece was made and what was fitted to it, seen on it: "@" then its construction (riveted, moremian; none
    // for a shaped piece) and "c" for mail at its joints, "l" for a lining, by commas; nothing if none of it
    private static String variant(ItemStack stack) {
        List<String> parts = new ArrayList<>();
        String construction = stack.get(Smithing.CONSTRUCTION.get());
        parts.add(construction == null || construction.equals("shaped") ? "" : construction);
        if (Boolean.TRUE.equals(stack.get(Smithing.CHAINED.get()))) {
            parts.add("c");
        }
        if (stack.has(Smithing.LINING.get())) {
            parts.add("l");
        }
        return parts.size() == 1 && parts.get(0).isEmpty() ? "" : "@" + String.join(",", parts);
    }

    private static int digit(ItemStack stack, String key) {
        return (int) Math.min(9, Math.round(Soiling.get(stack, key) * 9));
    }
}
