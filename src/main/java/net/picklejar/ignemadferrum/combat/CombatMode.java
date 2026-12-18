package net.picklejar.ignemadferrum.combat;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.picklejar.ignemadferrum.handler.ServerState;

public final class CombatMode {
    private static final Set<UUID> IN_FIGHT = ServerState.perServer(ConcurrentHashMap.newKeySet());
    public static volatile boolean local;

    private CombatMode() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> IN_FIGHT.remove(event.getEntity().getUUID()));
    }

    public static boolean in(Player player) {
        if (player.level().isClientSide()) {
            return !player.isLocalPlayer() || local;
        }
        return IN_FIGHT.contains(player.getUUID());
    }

    public static void set(ServerPlayer player, boolean inFight) {
        if (inFight) {
            IN_FIGHT.add(player.getUUID());
        } else {
            IN_FIGHT.remove(player.getUUID());
        }
    }
}
