package net.picklejar.ignemadferrum.timing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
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
                    LOGGER.info("[{}] Cancelled: {} logged out during interaction",
                            uuid, state.getType() == InteractionState.Type.BLOCK ? state.getTargetPos() : state.getTargetEntityId());
                }
                continue;
            }

            InteractionState state = activeInteractions.get(uuid);
            if (state == null) continue;

            // Validate: player alive, no open container
            if (!player.isAlive() || player.containerMenu != player.inventoryMenu) {
                LOGGER.info("[{}] Cancelled: {} not alive or has open menu",
                        player.getScoreboardName(), state.getType() == InteractionState.Type.BLOCK ? state.getTargetPos() : state.getTargetEntityId());
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
                continue;
            }

            // Type-specific validation
            if (state.getType() == InteractionState.Type.BLOCK) {
                if (!validateBlockInteraction(player, state)) continue;
            } else {
                if (!validateEntityInteraction(player, state)) continue;
            }

            // Check completion
            long currentTick = player.level().getGameTime();
            if (state.isComplete(currentTick)) {
                LOGGER.info("[{}] Completed: {} interaction — replaying vanilla interaction",
                        player.getScoreboardName(), state.getType() == InteractionState.Type.BLOCK ? state.getTargetPos() : state.getTargetEntityId());
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCompleteS2C());
                // Send arm swing to nearby players
                net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer()
                        .getPlayerList().getPlayers().forEach(p -> {
                            if (p != player) {
                                PacketDistributor.sendToPlayer(p, new SwingArmS2C(player.getId()));
                            }
                        });

                if (state.getType() == InteractionState.Type.BLOCK) {
                    completeBlockInteraction(player, state);
                } else {
                    completeEntityInteraction(player, state);
                }
                continue;
            }
        }
    }

    private boolean validateBlockInteraction(ServerPlayer player, InteractionState state) {
        // Validate: raytrace from eyes still hits the same block
        HitResult result = player.pick(player.blockInteractionRange(), 0.0f, false);
        if (!(result instanceof BlockHitResult blockHit) || !blockHit.getBlockPos().equals(state.getTargetPos())) {
            LOGGER.info("[{}] Cancelled: {} raytrace no longer hits target block",
                    player.getScoreboardName(), state.getTargetPos());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }

        // Validate: block still exists and is the same type
        BlockState currentState = player.level().getBlockState(state.getTargetPos());
        if (currentState.isAir()) {
            LOGGER.info("[{}] Cancelled: block at {} disappeared",
                    player.getScoreboardName(), state.getTargetPos());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }
        return true;
    }

    private boolean validateEntityInteraction(ServerPlayer player, InteractionState state) {
        long currentTick = player.level().getGameTime();
        long elapsed = currentTick - state.getStartTick();

        // Grace period: skip strict validation for first 20 ticks (~1s)
        // This allows the player to move closer to the entity without canceling
        if (elapsed < 20) {
            return true;
        }

        // Validate: entity still exists
        Entity target = player.level().getEntity(state.getTargetEntityIdNum());
        if (target == null || target.isRemoved()) {
            LOGGER.info("[{}] Cancelled: entity {} disappeared",
                    player.getScoreboardName(), state.getTargetEntityId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }

        // Validate: entity is still the same type
        Identifier currentType = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        if (!currentType.equals(state.getTargetEntityId())) {
            LOGGER.info("[{}] Cancelled: entity type changed from {} to {}",
                    player.getScoreboardName(), state.getTargetEntityId(), currentType);
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }

        // Validate: within interaction range (no raytrace — player may be inside entity when mounting)
        if (player.distanceTo(target) > player.entityInteractionRange()) {
            LOGGER.info("[{}] Cancelled: {} too far from entity {}",
                    player.getScoreboardName(), player.getScoreboardName(), state.getTargetEntityId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }
        return true;
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        InteractionState state = activeInteractions.remove(player.getUUID());
        if (state != null) {
            LOGGER.info("[{}] Cancelled: {} logged out during interaction at {}",
                    player.getScoreboardName(), player.getUUID(),
                    state.getType() == InteractionState.Type.BLOCK ? state.getTargetPos() : state.getTargetEntityId());
        }
    }

    /**
     * Start a new timed block interaction. Called from BlockInteractionHandler (server-side RightClickBlock).
     */
    public static void handleStart(ServerPlayer player, BlockPos targetPos, BlockHitResult hitVec,
                                   InteractionHand hand, ItemStack itemInHand, int duration) {
        // Check if player already has an active interaction
        InteractionState existing = activeInteractions.get(player.getUUID());
        if (existing != null) {
            if (existing.getType() == InteractionState.Type.BLOCK && existing.getTargetPos().equals(targetPos)) {
                LOGGER.info("[{}] Ignored: duplicate start for {} (already active)",
                        player.getScoreboardName(), targetPos);
                return;
            }
            // Different target — cancel old one
            LOGGER.info("[{}] Cancelled: {} replaced by new target {}",
                    player.getScoreboardName(), existing.getTargetPos(), targetPos);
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
     * Start a new timed entity interaction. Called from EntityInteractionHandler (server-side EntityInteractSpecific).
     */
    public static void handleEntityStart(ServerPlayer player, Entity target,
                                         InteractionHand hand, ItemStack itemInHand, int duration) {
        // Check if player already has an active interaction
        InteractionState existing = activeInteractions.get(player.getUUID());
        if (existing != null) {
            if (existing.getType() == InteractionState.Type.ENTITY && existing.getTargetEntityIdNum() == target.getId()) {
                LOGGER.info("[{}] Ignored: duplicate start for entity {} (already active)",
                        player.getScoreboardName(), target.getId());
                return;
            }
            // Different target — cancel old one
            LOGGER.info("[{}] Cancelled: {} replaced by new entity target {}",
                    player.getScoreboardName(),
                    existing.getType() == InteractionState.Type.BLOCK ? existing.getTargetPos() : existing.getTargetEntityId(),
                    target.getId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }

        // Validate: player alive, no open menu
        if (!player.isAlive() || player.containerMenu != player.inventoryMenu) {
            LOGGER.info("[{}] Ignored: {} not alive or has open menu",
                    player.getScoreboardName(), target.getId());
            return;
        }

        // Start the interaction
        long startTick = player.level().getGameTime();
        InteractionState newState = new InteractionState(startTick, duration, target, hand, itemInHand);
        activeInteractions.put(player.getUUID(), newState);

        Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        LOGGER.info("[{}] Started: {} interaction with entity {} for {} ticks",
                player.getScoreboardName(), entityId, target.getId(), duration);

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
                    player.getScoreboardName(),
                    state.getType() == InteractionState.Type.BLOCK ? state.getTargetPos() : state.getTargetEntityId(),
                    reason);
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }
    }

    /**
     * Complete the interaction by replaying the vanilla block interaction
     * with the saved BlockHitResult, hand, and item.
     */
    private static void completeBlockInteraction(ServerPlayer player, InteractionState state) {
        Level level = player.level();
        BlockPos pos = state.getTargetPos();
        BlockState blockState = level.getBlockState(pos);

        // Replay the original interaction with saved context
        BlockHitResult hitVec = state.getHitVec();
        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // Replay the interaction — useWithoutItem handles chests, barrels, shulkers, ender chests
        blockState.useWithoutItem(level, player, hitVec);
        LOGGER.info("[{}] Replayed vanilla block interaction at {} (hand={}, item={})",
                player.getScoreboardName(), pos, hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }

    /**
     * Complete the interaction by replaying the vanilla entity interaction.
     */
    private static void completeEntityInteraction(ServerPlayer player, InteractionState state) {
        Entity target = player.level().getEntity(state.getTargetEntityIdNum());
        if (target == null) {
            LOGGER.info("[{}] Cannot complete entity interaction: entity {} not found",
                    player.getScoreboardName(), state.getTargetEntityIdNum());
            return;
        }

        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // Replay the original entity interaction
        // Entity.interact(Player, InteractionHand, Vec3) in NeoForge 26.1
        target.interact(player, hand, net.minecraft.world.phys.Vec3.ZERO);
        LOGGER.info("[{}] Replayed vanilla entity interaction with {} (hand={}, item={})",
                player.getScoreboardName(), state.getTargetEntityId(), hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }
}
