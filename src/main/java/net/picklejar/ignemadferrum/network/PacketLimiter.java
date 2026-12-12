package net.picklejar.ignemadferrum.network;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

/**
 * caps how often a client may send each of our packets: a spamming (or hacked) client can't flood the server with
 * hammer blows or station clicks. what's over the cap is dropped quietly
 */
public final class PacketLimiter {
    // per player, per packet kind, per tick. normal play sends 1-2 (a blow, a click, a swing), a held key a few
    private static final int PER_TICK = 8;
    // player -> packet kind -> {game tick, count in it}
    private static final Map<UUID, Map<CustomPacketPayload.Type<?>, long[]>> SEEN = new ConcurrentHashMap<>();

    static {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> SEEN.remove(event.getEntity().getUUID()));
    }

    private PacketLimiter() {
    }

    public static <T extends CustomPacketPayload> IPayloadHandler<T> limit(IPayloadHandler<T> handler) {
        return (payload, context) -> {
            Player player = context.player();
            if (player != null && !allowed(player, payload.type())) {
                return;
            }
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
                seen[1] = 0;
            }
            return ++seen[1] <= PER_TICK;
        }
    }
}
