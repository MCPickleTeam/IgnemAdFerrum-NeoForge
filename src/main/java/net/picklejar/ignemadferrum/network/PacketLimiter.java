package net.picklejar.ignemadferrum.network;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.picklejar.ignemadferrum.handler.ServerState;

/**
 * light vers of anticheat och antispam. I tried to do bigger one from forums. but that shi refuse to work
 */
public final class PacketLimiter {
    private static final int PER_TICK = 8;
    // there is tick-limit and counter in one. complicated thi
    private static final Map<UUID, Map<CustomPacketPayload.Type<?>, long[]>> SEEN = ServerState.perServer(new ConcurrentHashMap<>());
    static {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> SEEN.remove(event.getEntity().getUUID()));
    }

    private PacketLimiter() {
    }

    public static <T extends CustomPacketPayload> IPayloadHandler<T> limit(IPayloadHandler<T> handler) {
        return (payload, context) -> {
            Player player = context.player();
            if (player != null && !allowed(player, payload.type())) {
                return;}
            handler.handle(payload, context);
        };
    }

    private static boolean allowed(Player player, CustomPacketPayload.Type<?> type) {
        long now = player.level().getGameTime();
        long[] seen = SEEN.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>())
                .computeIfAbsent(type, k -> new long[2]);
        synchronized (seen) {
            if (seen[0] != now) {
                seen[0] = now;
                seen[1] = 0;}
            return ++seen[1] <= PER_TICK;
        }
    }
}
