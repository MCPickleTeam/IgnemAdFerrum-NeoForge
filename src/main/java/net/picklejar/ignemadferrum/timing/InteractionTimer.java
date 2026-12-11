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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.network.ConfirmCancelS2C;
import net.picklejar.ignemadferrum.network.ConfirmCompleteS2C;
import net.picklejar.ignemadferrum.network.ConfirmStartS2C;
import net.picklejar.ignemadferrum.network.SwingArmS2C;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.InteractionPredicates;
import net.picklejar.ignemadferrum.timing.model.TimerClass;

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
                            uuid, describeTarget(state));
                }
                continue;
            }

            InteractionState state = activeInteractions.get(uuid);
            if (state == null) continue;

            // Validate: player alive, no open container
            if (!player.isAlive() || player.containerMenu != player.inventoryMenu) {
                LOGGER.info("[{}] Cancelled: {} not alive or has open menu",
                        player.getScoreboardName(), describeTarget(state));
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
                continue;
            }

            // Type-specific validation
            InteractionContext.Kind kind = state.getKind();
            if (kind == InteractionContext.Kind.BLOCK_USE || kind == InteractionContext.Kind.ITEM_ON_BLOCK) {
                if (!validateBlockInteraction(player, state)) continue;
            } else {
                if (!validateEntityInteraction(player, state)) continue;
            }

            // Check completion
            long currentTick = player.level().getGameTime();
            if (state.isComplete(currentTick)) {
                LOGGER.info("[{}] Completed: {} interaction — replaying vanilla interaction",
                        player.getScoreboardName(), describeTarget(state));
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCompleteS2C());
                // Send arm swing to nearby players
                net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer()
                        .getPlayerList().getPlayers().forEach(p -> {
                            if (p != player) {
                                PacketDistributor.sendToPlayer(p, new SwingArmS2C(player.getId()));
                            }
                        });

                InteractionContext.Kind stateKind = state.getKind();
                TimerClass stateTimerClass = state.getTimerClass();
                if (stateTimerClass.getExecutorType() == TimerClass.ExecutorType.CUSTOM && state.getTargetPos() != null) {
                    completeCustomBlockInteraction(player, state);
                } else if (stateTimerClass == TimerClass.MOUNT) {
                    // Mount: use startRiding(true) to bypass EntityMountEvent
                    // Must check BEFORE ENTITY_ITEM, because mount context kind is ENTITY_ITEM
                    MountMountHandler.completeMount(player, state.getTargetEntityIdNum());
                } else if (stateKind == InteractionContext.Kind.BLOCK_USE) {
                    completeBlockInteraction(player, state);
                } else if (stateKind == InteractionContext.Kind.ITEM_ON_BLOCK) {
                    completeItemOnBlockInteraction(player, state);
                } else if (stateKind == InteractionContext.Kind.ENTITY_ITEM) {
                    completeEntityItemInteraction(player, state);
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
                    player.getScoreboardName(), player.getUUID(), describeTarget(state));
        }
    }

    /**
     * Single entry point for starting a timed interaction.
     * Called from InteractionPipeline after TimerResolver resolves the binding.
     */
    public static void handleStart(InteractionContext context, int duration, TimerClass timerClass) {
        ServerPlayer player = (ServerPlayer) context.player();

        // Check if player already has an active interaction
        InteractionState existing = activeInteractions.get(player.getUUID());
        if (existing != null) {
            // Check if same target
            boolean sameTarget = false;
            if (context.kind() == InteractionContext.Kind.BLOCK_USE || context.kind() == InteractionContext.Kind.ITEM_ON_BLOCK) {
                sameTarget = existing.getTargetPos() != null && existing.getTargetPos().equals(context.targetPos());
            } else if (context.kind() == InteractionContext.Kind.ENTITY_USE || context.kind() == InteractionContext.Kind.ENTITY_ITEM) {
                sameTarget = existing.getTargetEntityIdNum() == context.targetEntity().getId();
            }

            if (sameTarget) {
                LOGGER.info("[{}] Ignored: duplicate start for {} (already active)",
                        player.getScoreboardName(), describeTarget(context));
                return;
            }
            // Different target — cancel old one
            LOGGER.info("[{}] Cancelled: {} replaced by new target {}",
                    player.getScoreboardName(),
                    describeTarget(existing), describeTarget(context));
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }

        // Validate: player alive, no open menu
        if (!player.isAlive() || player.containerMenu != player.inventoryMenu) {
            LOGGER.info("[{}] Ignored: {} not alive or has open menu",
                    player.getScoreboardName(), describeTarget(context));
            return;
        }

        // Start the interaction
        long startTick = player.level().getGameTime();
        InteractionState newState = new InteractionState(startTick, duration, context, timerClass);
        activeInteractions.put(player.getUUID(), newState);

        LOGGER.info("[{}] Started: {} interaction for {} ticks",
                player.getScoreboardName(), describeTarget(context), duration);

        // Confirm to client with server start tick for accurate client-side progress
        PacketDistributor.sendToPlayer(player, new ConfirmStartS2C(duration, startTick));
    }

    private static String describeTarget(InteractionContext ctx) {
        return ctx.kind() +
                (ctx.hasBlockTarget() ? " @ " + ctx.targetPos() : "") +
                (ctx.hasEntityTarget() ? " entity=" + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(ctx.targetEntity().getType()) : "");
    }

    private static String describeTarget(InteractionState state) {
        return state.getKind() +
                (state.getTargetPos() != null ? " @ " + state.getTargetPos() : "") +
                (state.getTargetEntityId() != null ? " entity=" + state.getTargetEntityId() : "");
    }

    /**
     * Handle CancelInteractionC2S from client.
     */
    public static void handleCancel(ServerPlayer player, String reason) {
        InteractionState state = activeInteractions.remove(player.getUUID());
        if (state != null) {
            LOGGER.info("[{}] Cancelled: {} (reason: {})",
                    player.getScoreboardName(), describeTarget(state), reason);
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }
    }

    /** Timed works on blocks that are not the block's own use (a bench carved from two logs): the first that takes it does it. */
    public static final java.util.List<java.util.function.BiPredicate<ServerPlayer, net.minecraft.world.phys.BlockHitResult>> CUSTOM_COMPLETIONS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * A CUSTOM block interaction (the smith's stations): the block's own use is replayed whole, with what is in hand
     * now, as vanilla does it (useItemOn, then useWithoutItem if it asks for an empty hand). The block plays its sounds.
     */
    private static void completeCustomBlockInteraction(ServerPlayer player, InteractionState state) {
        if (!validateItemInHand(player, state, "custom")) return;
        for (var completion : CUSTOM_COMPLETIONS) {
            if (completion.test(player, state.getHitVec())) {
                player.swing(state.getHand(), true);
                return;                                        // done by its own hand (a bench carved from logs)
            }
        }
        Level level = player.level();
        BlockState blockState = level.getBlockState(state.getTargetPos());
        InteractionHand hand = state.getHand();
        net.minecraft.world.InteractionResult result = blockState.useItemOn(player.getItemInHand(hand), level, player, hand, state.getHitVec());
        if (result instanceof net.minecraft.world.InteractionResult.TryEmptyHandInteraction && hand == InteractionHand.MAIN_HAND) {
            blockState.useWithoutItem(level, player, state.getHitVec());
        }
        player.swing(hand, true);
    }

    /**
     * Complete the interaction by replaying the vanilla block interaction
     * with the saved BlockHitResult, hand, and item.
     */
    private static void completeBlockInteraction(ServerPlayer player, InteractionState state) {
        // Validate: player still holds the same item in the same hand
        if (!validateItemInHand(player, state, "block")) return;

        Level level = player.level();
        BlockPos pos = state.getTargetPos();

        // Replay the original interaction with saved context
        BlockHitResult hitVec = state.getHitVec();
        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // Distinguish between block placement (place_block) and block use (container open, etc.)
        boolean isPlaceBlock = state.getTimerClass() == TimerClass.PLACE_BLOCK;

        if (isPlaceBlock) {
            // Block placement: use item.useOn to place the block (BlockItem logic)
            // This is what vanilla does when right-clicking with a BlockItem on a block face.
            net.minecraft.world.InteractionResult result = item.useOn(
                    new net.minecraft.world.item.context.UseOnContext(
                            player, hand, hitVec));

            // Play the placed block's sound for all players including the actor.
            // item.useOn internally plays sound via level.playSound(player, ...) which excludes the actor.
            // The placed block is at pos.offset(direction), not at pos (which is the target block we clicked on).
            net.minecraft.core.Direction direction = hitVec.getDirection();
            BlockPos placedPos = pos.relative(direction);
            BlockState placedState = level.getBlockState(placedPos);
            net.minecraft.sounds.SoundEvent placeSound = placedState.getBlock().getSoundType(placedState, level, placedPos, player).getPlaceSound();
            if (placeSound != null) {
                level.playSound(null, placedPos, placeSound, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
            }

            LOGGER.info("[{}] Placed block at {} (hand={}, item={}, result={})",
                    player.getScoreboardName(), placedPos, hand,
                    item.isEmpty() ? "empty" : item.getItem().getDescriptionId(), result);
        } else {
            // Block use: useWithoutItem handles chests, barrels, shulkers, ender chests, crafting tables, etc.
            // Note: useWithoutItem internally calls level.playSound(player, ...), which sends sound to all
            // players EXCEPT the acting player. To ensure the acting player also hears the sound,
            // we play it again with null (send to all) after the vanilla interaction.
            // However, if the player holds a BlockItem (e.g., right-clicking a chest with a block in hand),
            // the item doesn't participate in the interaction — no sound should be played for the item.
            // The sound should only play if the interaction actually produces a sound (like opening a chest).
            BlockState blockState = level.getBlockState(pos);
            blockState.useWithoutItem(level, player, hitVec);

            // Only play sound if the hand is empty or the item is not a BlockItem.
            // When holding a BlockItem and opening a chest, the block item doesn't produce a sound.
            // useWithoutItem already plays sound for other players, we just need to play for the actor.
            if (item.isEmpty() || !(item.getItem() instanceof net.minecraft.world.item.BlockItem)) {
                net.minecraft.sounds.SoundEvent useSound = blockState.getBlock().getSoundType(blockState, level, pos, player).getPlaceSound();
                if (useSound != null) {
                    level.playSound(null, pos, useSound, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
                }
            }

            LOGGER.info("[{}] Replayed vanilla block interaction at {} (hand={}, item={})",
                    player.getScoreboardName(), pos, hand,
                    item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
        }
    }

    /**
     * Complete the entity-item interaction (shears on sheep, bucket on cow/goat).
     * Replays the vanilla item interaction with the entity using itemStack.interactLivingEntity().
     */
    private static void completeEntityItemInteraction(ServerPlayer player, InteractionState state) {
        // Validate: player still holds the same item in the same hand
        if (!validateItemInHand(player, state, "entity_item")) return;

        Entity target = player.level().getEntity(state.getTargetEntityIdNum());
        if (target == null) {
            LOGGER.info("[{}] Cannot complete entity-item interaction: entity {} not found",
                    player.getScoreboardName(), state.getTargetEntityIdNum());
            return;
        }

        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // Different items use different replay mechanisms:
        // - Shears (canPerformAction SHEARS_DIG): Sheep.interact() does NOT call item.interactLivingEntity().
        //   We must call item.interactLivingEntity() directly to perform the shearing.
        // - Bucket (DispensibleContainerItem): Cow.interact() DOES handle buckets internally. target.interact() works.
        if (!item.isEmpty() && target instanceof net.minecraft.world.entity.LivingEntity livingTarget) {
            if (InteractionPredicates.isShearsItem(item)) {
                // Shears: vanilla entity.interact() does NOT trigger shearing, must use item method
                item.interactLivingEntity(player, livingTarget, hand);
            } else {
                // Bucket (milking) and other items: entity.interact() handles them correctly
                target.interact(player, hand, net.minecraft.world.phys.Vec3.ZERO);
            }
        }
        player.swing(hand, true);
        LOGGER.info("[{}] Replayed vanilla entity-item interaction with {} (hand={}, item={})",
                player.getScoreboardName(), state.getTargetEntityId(), hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }

    /**
     * Complete the interaction by replaying the vanilla entity interaction.
     * For mount/boat actions, uses entity.interact().
     */
    private static void completeEntityInteraction(ServerPlayer player, InteractionState state) {
        // Validate: player still holds the same item in the same hand
        if (!validateItemInHand(player, state, "entity")) return;

        Entity target = player.level().getEntity(state.getTargetEntityIdNum());
        if (target == null) {
            LOGGER.info("[{}] Cannot complete entity interaction: entity {} not found",
                    player.getScoreboardName(), state.getTargetEntityIdNum());
            return;
        }

        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // For mount/boat actions (no item), use entity.interact(Player, InteractionHand, Vec3)
        target.interact(player, hand, net.minecraft.world.phys.Vec3.ZERO);
        LOGGER.info("[{}] Replayed vanilla entity interaction with {} (hand={}, item={})",
                player.getScoreboardName(), state.getTargetEntityId(), hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }


    /**
     * Complete the item-on-block interaction by replaying the vanilla item use on block.
     * For hoe tilling, shovel pathing, item frames, paintings, wall decorators, seeds, saplings, bone meal.
     */
    private static void completeItemOnBlockInteraction(ServerPlayer player, InteractionState state) {
        // Validate: player still holds the same item in the same hand
        if (!validateItemInHand(player, state, "item_on_block")) return;

        Level level = player.level();
        BlockPos pos = state.getTargetPos();

        // Replay the original interaction with saved context
        BlockHitResult hitVec = state.getHitVec();
        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // The vanilla pipeline: ItemStack.useOn(UseOnContext) is where hoe tilling, shovel pathing,
        // bone meal, etc. actually happen. It handles durability, item consumption, and block updates.
        // Using item.getItem().useOn() would skip durability and consumption logic.
        // Note: vanilla block sounds are sent to all players EXCEPT the acting player.
        BlockState stateBefore = level.getBlockState(pos);
        if (!item.isEmpty()) {
            net.minecraft.world.item.context.UseOnContext context =
                    new net.minecraft.world.item.context.UseOnContext(player, hand, hitVec);
            item.useOn(context);
        }

        // Play swing animation for item-on-block actions
        player.swing(hand, true);
        // Note: HoeItem.useOn and ShovelItem.useOn already play their sound via level.playSound(player, ...),
        // which sends to all players EXCEPT the acting player. We do NOT duplicate the sound here.
        // For other item-on-block actions (frame, painting, seeds, etc.), the sound is played below.
        String actionKey = state.getKind().name();
        if ("harvest_crop".equals(actionKey)) {
            // Harvest crop: use vanilla Block.popResource for drops, then replant
            BlockState blockState = level.getBlockState(pos);
            if (blockState.getBlock() instanceof net.minecraft.world.level.block.CropBlock cropBlock) {
                // Drop items using vanilla getDrops (same as right-click harvest)
                blockState.getBlock().getDrops(blockState, (net.minecraft.server.level.ServerLevel)level, pos, null).forEach(drop -> {
                    net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(drop.getItem());
                    net.minecraft.world.level.block.Block.popResource(level, pos, stack);
                });
                // Replant at first growth stage
                net.minecraft.world.level.block.state.BlockState newState = cropBlock.defaultBlockState();
                level.setBlock(pos, newState, net.minecraft.world.level.block.Block.UPDATE_ALL);
            }
        } else {
            // For other item-on-block actions (frame, painting, pot, seeds, saplings, bone meal),
            // play the block's sound for all players including the actor
            BlockState blockState = level.getBlockState(pos);
            net.minecraft.sounds.SoundEvent useSound = blockState.getBlock().getSoundType(blockState, level, pos, player).getPlaceSound();
            if (useSound != null) {
                player.level().playSound(null, pos, useSound, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
            }
        }

        LOGGER.info("[{}] Replayed vanilla item-on-block interaction: {} at {} (hand={}, item={})",
                player.getScoreboardName(), state.getKind().name(), pos, hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }

    /**
     * Validates that the player still holds the same item in the same hand.
     * If the item changed (different type, different slot, etc.), cancels the interaction.
     * Returns true if validation passes, false if cancelled.
     */
    private static boolean validateItemInHand(ServerPlayer player, InteractionState state, String interactionType) {
        InteractionHand hand = state.getHand();
        ItemStack savedItem = state.getItemInHand();
        ItemStack currentItem = player.getItemInHand(hand);

        // Check if the item in hand is the same type
        if (savedItem.isEmpty() && currentItem.isEmpty()) {
            return true; // both empty — OK
        }
        if (savedItem.isEmpty() != currentItem.isEmpty()) {
            LOGGER.info("[{}] Cancelled: {} — item in hand changed ({} → {})",
                    player.getScoreboardName(), interactionType,
                    savedItem.isEmpty() ? "empty" : savedItem.getItem().getDescriptionId(),
                    currentItem.isEmpty() ? "empty" : currentItem.getItem().getDescriptionId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }
        if (!ItemStack.isSameItem(savedItem, currentItem)) {
            LOGGER.info("[{}] Cancelled: {} — item in hand changed ({} → {})",
                    player.getScoreboardName(), interactionType,
                    savedItem.getItem().getDescriptionId(), currentItem.getItem().getDescriptionId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }
        return true;
    }

    /**
     * Cancels active interaction when player changes inventory slot or hand.
     */
    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Pre event) {
        net.minecraft.world.entity.player.Player playerEntity = event.getEntity();
        if (playerEntity.level().isClientSide()) return;
        
        ServerPlayer player = (ServerPlayer) playerEntity;
        InteractionState state = activeInteractions.get(player.getUUID());
        if (state == null) return;

        // Check if player switched hands (offhand vs mainhand)
        InteractionHand currentHand = player.getUsedItemHand();
        if (currentHand != InteractionHand.MAIN_HAND && currentHand != InteractionHand.OFF_HAND) {
            // Player is using an item (eating, drinking, etc.) — cancel interaction
            LOGGER.info("[{}] Cancelled: {} — player started using item",
                    player.getScoreboardName(), describeTarget(state));
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return;
        }

        // Check if the item in the interaction hand changed slots
        // (player swapped items between mainhand and offhand, or changed hotbar slot)
        InteractionHand hand = state.getHand();
        ItemStack savedItem = state.getItemInHand();
        ItemStack currentItem = player.getItemInHand(hand);

        if (!savedItem.isEmpty() && !ItemStack.isSameItem(savedItem, currentItem)) {
            LOGGER.info("[{}] Cancelled: {} — inventory slot changed ({} → {})",
                    player.getScoreboardName(), describeTarget(state),
                    savedItem.getItem().getDescriptionId(),
                    currentItem.isEmpty() ? "empty" : currentItem.getItem().getDescriptionId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }
    }
}
