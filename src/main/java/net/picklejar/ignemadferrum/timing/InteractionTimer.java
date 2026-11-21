package net.picklejar.ignemadferrum.timing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.picklejar.ignemadferrum.network.ConfirmCancelS2C;
import net.picklejar.ignemadferrum.network.ConfirmCompleteS2C;
import net.picklejar.ignemadferrum.network.ConfirmStartS2C;
import net.picklejar.ignemadferrum.network.SwingArmS2C;

/**
 * Server-side interaction timer.
 * Manages active interactions: validates each tick, completes via vanilla interaction.
 */
public class InteractionTimer {

    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionTimer.class);
    private static final Map<UUID, InteractionState> activeInteractions = new ConcurrentHashMap<>();

    /**
     * Check if a player has an active interaction (for diagnostic logging).
     */
    public static boolean hasActiveInteraction(UUID playerUuid) {
        return activeInteractions.containsKey(playerUuid);
    }

    private static int tickCounter = 0;

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        // Check every 2 ticks
        if (tickCounter % 2 != 0) return;

        for (UUID uuid : activeInteractions.keySet()) {
            ServerPlayer player = (ServerPlayer) event.getServer().getPlayerList().getPlayer(uuid);
            if (player == null || player.isRemoved()) {
                InteractionState state = activeInteractions.remove(uuid);
                if (state != null) {
                    LOGGER.info("[{}] Cancelled: {} logged out during interaction at {}",
                            uuid, state.targetPos());
                }
                continue;
            }

            InteractionState state = activeInteractions.get(uuid);
            if (state == null) continue;

            // Validate: player alive, no open container
            if (!player.isAlive() || player.containerMenu != player.inventoryMenu) {
                LOGGER.info("[{}] Cancelled: {} not alive or has open menu",
                        player.getScoreboardName(), state.targetPos());
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
                continue;
            }

            // Validate: raytrace from eyes still hits the same block
            HitResult result = player.pick(player.blockInteractionRange(), 0.0f, false);
            if (!(result instanceof BlockHitResult blockHit) || !blockHit.getBlockPos().equals(state.targetPos())) {
                LOGGER.info("[{}] Cancelled: {} raytrace no longer hits target block",
                        player.getScoreboardName(), state.targetPos());
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
                continue;
            }

            // Validate: block still exists and is the same type
            BlockState currentState = player.level().getBlockState(state.targetPos());
            if (currentState.isAir()) {
                LOGGER.info("[{}] Cancelled: block at {} disappeared",
                        player.getScoreboardName(), state.targetPos());
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
                continue;
            }

            // Check completion
            long currentTick = player.level().getGameTime();
            if (state.isComplete(currentTick)) {
                LOGGER.info("[{}] Completed: interaction at {} — replaying vanilla interaction",
                        player.getScoreboardName(), state.targetPos());
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCompleteS2C());
                // Send arm swing to nearby players (all players on server for simplicity)
                net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer()
                        .getPlayerList().getPlayers().forEach(p -> {
                            if (p != player) {
                                PacketDistributor.sendToPlayer(p, new SwingArmS2C(player.getId()));
                            }
                        });
                completeInteraction(player, state);
                continue;
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        InteractionState state = activeInteractions.remove(player.getUUID());
        if (state != null) {
            LOGGER.info("[{}] Cancelled: {} logged out during interaction at {}",
                    player.getScoreboardName(), player.getUUID(), state.targetPos());
        }
    }

    /**
     * Start a new timed interaction. Called from BlockInteractionHandler (server-side RightClickBlock).
     */
    public static void handleStart(ServerPlayer player, BlockPos targetPos, BlockHitResult hitVec,
                                   InteractionHand hand, ItemStack itemInHand, int duration) {
        // Check if player already has an active interaction
        InteractionState existing = activeInteractions.get(player.getUUID());
        if (existing != null) {
            if (existing.targetPos().equals(targetPos)) {
                LOGGER.info("[{}] Ignored: duplicate start for {} (already active)",
                        player.getScoreboardName(), targetPos);
                return;
            }
            // Different target — cancel old one
            LOGGER.info("[{}] Cancelled: {} replaced by new target {}",
                    player.getScoreboardName(), existing.targetPos(), targetPos);
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }

        // Validate: player alive, no open menu
        if (!player.isAlive() || player.containerMenu != player.inventoryMenu) {
            LOGGER.info("[{}] Ignored: {} not alive or has open menu",
                    player.getScoreboardName(), targetPos);
            return;
        }

        // Start the interaction
        long startTick = player.level().getGameTime();
        InteractionState newState = new InteractionState(startTick, duration, targetPos, hitVec, hand, itemInHand);
        activeInteractions.put(player.getUUID(), newState);

        Identifier blockId = BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(targetPos).getBlock());
        LOGGER.info("[{}] Started: {} interaction at {} for {} ticks",
                player.getScoreboardName(), blockId, targetPos, duration);

        // Confirm to client
        PacketDistributor.sendToPlayer(player, new ConfirmStartS2C(duration));
    }

    /**
     * Handle CancelInteractionC2S from client.
     */
    public static void handleCancel(ServerPlayer player, String reason) {
        InteractionState state = activeInteractions.remove(player.getUUID());
        if (state != null) {
            LOGGER.info("[{}] Cancelled: {} (reason: {})",
                    player.getScoreboardName(), state.targetPos(), reason);
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }
    }

    /**
     * Complete the interaction by replaying the vanilla block interaction
     * with the saved BlockHitResult, hand, and item.
     */
    private static void completeInteraction(ServerPlayer player, InteractionState state) {
        Level level = player.level();
        BlockPos pos = state.targetPos();
        BlockState blockState = level.getBlockState(pos);

        // Replay the original interaction with saved context
        BlockHitResult hitVec = state.hitVec();
        InteractionHand hand = state.hand();
        ItemStack item = state.itemInHand();

        // Replay the interaction — useWithoutItem handles chests, barrels, shulkers, ender chests
        blockState.useWithoutItem(level, player, hitVec);
        LOGGER.info("[{}] Replayed vanilla interaction at {} (hand={}, item={})",
                player.getScoreboardName(), pos, hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }
}
