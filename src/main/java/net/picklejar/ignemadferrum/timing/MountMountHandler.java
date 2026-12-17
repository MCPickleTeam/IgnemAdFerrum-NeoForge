package net.picklejar.ignemadferrum.timing;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.picklejar.ignemadferrum.handler.ServerState;

import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.InteractionContextFactory;
import net.picklejar.ignemadferrum.timing.model.TimerClass;

/**
 * Listens for EntityMountEvent and intercepts mounting on mountable entities.
 *
 * When a player tries to mount an entity:
 * 1. Cancel the mount (event.setCanceled(true))
 * 2. Start a timer via InteractionTimer
 * 3. When the timer completes, call startRiding(true) to bypass the event again
 *
 * Uses a bypass set to prevent infinite loops: when we call startRiding(true)
 * after timer completion, the event fires again but we skip it because the
 * player is in the bypass set.
 */
public class MountMountHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(MountMountHandler.class);

    // players currently bypassing EntityMountEvent (after timer completion).
    // Cleared after the event fires once
    private static final Set<UUID> bypassPlayers = ServerState.perServer(ConcurrentHashMap.newKeySet());

    @SubscribeEvent
    public void onEntityMount(EntityMountEvent event) {
        if (!event.isMounting()) return;
        if (event.isCanceled()) return;

        Entity mounting = event.getEntityMounting();
        Entity beingMounted = event.getEntityBeingMounted();
        if (mounting == null || beingMounted == null) return;
        if (!(mounting instanceof ServerPlayer player)) return;

        // Bypass: we just called startRiding(true) after timer completion
        if (bypassPlayers.contains(player.getUUID())) {
            bypassPlayers.remove(player.getUUID());
            return;
        }

        // Any entity that accepts a passenger is a mount - universal, no instanceof list.
        // Build context and start timer with MOUNT class directly.
        InteractionContext context = InteractionContextFactory.forEntityClick(
                player,
                InteractionHand.MAIN_HAND,
                player.getMainHandItem(),
                beingMounted
        );

        int duration = TimerClass.MOUNT.getBaseTicks();

        // Cancel the mount and start a timer
        event.setCanceled(true);
        LOGGER.debug("[{}] Mount cancelled: {} mounting on {} — timer {} ticks",
                player.getScoreboardName(),
                mounting.getType().getDescription().getString(),
                beingMounted.getType().getDescription().getString(),
                duration);

        InteractionTimer.handleStart(context, duration, TimerClass.MOUNT);
    }

    // called when a mount timer completes. Performs the actual mount by calling
    // startRiding(true) to bypass the EntityMountEvent check
    public static void completeMount(ServerPlayer player, int targetEntityId) {
        Entity target = player.level().getEntity(targetEntityId);
        if (target == null || target.isRemoved()) {
            LOGGER.debug("[{}] Mount completion failed: entity {} not found",
                    player.getScoreboardName(), targetEntityId);
            return;
        }

        // Add to bypass set so EntityMountEvent skips this player
        bypassPlayers.add(player.getUUID());

        boolean success = player.startRiding(target, true, false);
        LOGGER.debug("[{}] Mount completed: {} -> {} (success={})",
                player.getScoreboardName(),
                player.getScoreboardName(),
                target.getType().getDescription().getString(),
                success);
    }
}
