package net.picklejar.ignemadferrum.combat;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.picklejar.ignemadferrum.handler.ServerState;

/**
 * Whether a player is in combat mode: locked on a foe or standing ready (R). The client knows it and tells the
 * server whenever it changes. Some things work otherwise out of a fight: a spear is thrown instead of held on guard.
 */
public final class CombatMode {
    private static final Set<UUID> IN_FIGHT = ServerState.perServer(ConcurrentHashMap.newKeySet());
    // the player of this client, as the client sees it
    public static volatile boolean local;

    private CombatMode() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> IN_FIGHT.remove(event.getEntity().getUUID()));
    }

    // whether the player is in a fight (on a client, others are taken to be: their mode is not told to it)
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
