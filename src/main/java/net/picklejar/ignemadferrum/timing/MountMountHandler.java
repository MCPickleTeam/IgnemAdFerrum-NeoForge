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

import net.picklejar.ignemadferrum.furniture.Seat;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.InteractionContextFactory;
import net.picklejar.ignemadferrum.timing.model.TimerClass;

public class MountMountHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(MountMountHandler.class);

    private static final Set<UUID> bypassPlayers = ServerState.perServer(ConcurrentHashMap.newKeySet());

    @SubscribeEvent
    public void onEntityMount(EntityMountEvent event) {
        if (!event.isMounting()) return;
        if (event.isCanceled()) return;

        Entity mounting = event.getEntityMounting();
        Entity beingMounted = event.getEntityBeingMounted();
        if (mounting == null || beingMounted == null) return;
        if (!(mounting instanceof ServerPlayer player) || beingMounted instanceof Seat) return;

        if (bypassPlayers.contains(player.getUUID())) {
            bypassPlayers.remove(player.getUUID());
            return;
        }

        InteractionContext context = InteractionContextFactory.forEntityClick(
                player,
                InteractionHand.MAIN_HAND,
                player.getMainHandItem(),
                beingMounted
        );

        int duration = TimerClass.MOUNT.getBaseTicks();

        event.setCanceled(true);
        LOGGER.debug("[{}] Mount cancelled: {} mounting on {} — timer {} ticks",
                player.getScoreboardName(),
                mounting.getType().getDescription().getString(),
                beingMounted.getType().getDescription().getString(),
                duration);

        InteractionTimer.handleStart(context, duration, TimerClass.MOUNT);
    }

    public static void completeMount(ServerPlayer player, int targetEntityId) {
        Entity target = player.level().getEntity(targetEntityId);
        if (target == null || target.isRemoved()) {
            LOGGER.debug("[{}] Mount completion failed: entity {} not found",
                    player.getScoreboardName(), targetEntityId);
            return;
        }

        bypassPlayers.add(player.getUUID());

        boolean success = player.startRiding(target, true, false);
        LOGGER.debug("[{}] Mount completed: {} -> {} (success={})",
                player.getScoreboardName(),
                player.getScoreboardName(),
                target.getType().getDescription().getString(),
                success);
    }
}
