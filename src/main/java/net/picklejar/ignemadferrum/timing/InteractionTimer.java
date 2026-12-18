package net.picklejar.ignemadferrum.timing;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.ConfirmCancelS2C;
import net.picklejar.ignemadferrum.network.ConfirmCompleteS2C;
import net.picklejar.ignemadferrum.network.ConfirmStartS2C;
import net.picklejar.ignemadferrum.network.SwingArmS2C;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.InteractionPredicates;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Server-side interaction timer.
 * Manages active interactions: validates each tick, completes via vanilla interaction.
 */
public class InteractionTimer {

    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionTimer.class);
    private static final Map<UUID, InteractionState> activeInteractions = ServerState.perServer(new ConcurrentHashMap<>());

    // for the debug log
    public static boolean hasActiveInteraction(UUID playerUuid) {
        return activeInteractions.containsKey(playerUuid);
    }

    private static int tickCounter = 0;

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        // every 2 ticks is enough
        if (tickCounter % 2 != 0) return;

        for (UUID uuid : activeInteractions.keySet()) {
            ServerPlayer player = (ServerPlayer) event.getServer().getPlayerList().getPlayer(uuid);
            if (player == null || player.isRemoved()) {
                InteractionState state = activeInteractions.remove(uuid);
                if (state != null) {
                    LOGGER.debug("[{}] Cancelled: {} logged out during interaction",
                            uuid, describeTarget(state));
                }
                continue;
            }

            InteractionState state = activeInteractions.get(uuid);
            if (state == null) continue;

            // dead or opened something = off
            if (!player.isAlive() || player.containerMenu != player.inventoryMenu) {
                LOGGER.debug("[{}] Cancelled: {} not alive or has open menu",
                        player.getScoreboardName(), describeTarget(state));
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
                continue;
            }

            InteractionContext.Kind kind = state.getKind();
            if (kind == InteractionContext.Kind.BLOCK_USE || kind == InteractionContext.Kind.ITEM_ON_BLOCK) {
                if (!validateBlockInteraction(player, state)) continue;
            } else {
                if (!validateEntityInteraction(player, state)) continue;
            }

            long currentTick = player.level().getGameTime();
            if (state.isComplete(currentTick)) {
                LOGGER.debug("[{}] Completed: {} interaction — replaying vanilla interaction",
                        player.getScoreboardName(), describeTarget(state));
                activeInteractions.remove(uuid);
                PacketDistributor.sendToPlayer(player, new ConfirmCompleteS2C());
                // swing for the people around
                ServerLifecycleHooks.getCurrentServer()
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
                    // mount: startRiding(true) skips EntityMountEvent. has to go before ENTITY_ITEM because mounts use that kind too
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
        // still looking at the same block?
        HitResult result = player.pick(player.blockInteractionRange(), 0.0f, false);
        if (!(result instanceof BlockHitResult blockHit) || !blockHit.getBlockPos().equals(state.getTargetPos())) {
            LOGGER.debug("[{}] Cancelled: {} raytrace no longer hits target block",
                    player.getScoreboardName(), state.getTargetPos());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }

        // and its still there
        BlockState currentState = player.level().getBlockState(state.getTargetPos());
        if (currentState.isAir()) {
            LOGGER.debug("[{}] Cancelled: block at {} disappeared",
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

        // first 20 ticks no strict checks, lets you walk up to the animal
        if (elapsed < 20) {
            return true;
        }

        Entity target = player.level().getEntity(state.getTargetEntityIdNum());
        if (target == null || target.isRemoved()) {
            LOGGER.debug("[{}] Cancelled: entity {} disappeared",
                    player.getScoreboardName(), state.getTargetEntityId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }

        Identifier currentType = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        if (!currentType.equals(state.getTargetEntityId())) {
            LOGGER.debug("[{}] Cancelled: entity type changed from {} to {}",
                    player.getScoreboardName(), state.getTargetEntityId(), currentType);
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }

        // range only, no raytrace (your inside the horse when mounting )
        if (player.distanceTo(target) > player.entityInteractionRange()) {
            LOGGER.debug("[{}] Cancelled: {} too far from entity {}",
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
            LOGGER.debug("[{}] Cancelled: {} logged out during interaction at {}",
                    player.getScoreboardName(), player.getUUID(), describeTarget(state));
        }
    }

    // the one place a timed thing starts. InteractionPipeline calls it after the resolver
    public static void handleStart(InteractionContext context, int duration, TimerClass timerClass) {
        ServerPlayer player = (ServerPlayer) context.player();

        InteractionState existing = activeInteractions.get(player.getUUID());
        if (existing != null) {
            // same target = keep going
            boolean sameTarget = false;
            if (context.kind() == InteractionContext.Kind.BLOCK_USE || context.kind() == InteractionContext.Kind.ITEM_ON_BLOCK) {
                sameTarget = existing.getTargetPos() != null && existing.getTargetPos().equals(context.targetPos());
            } else if (context.kind() == InteractionContext.Kind.ENTITY_USE || context.kind() == InteractionContext.Kind.ENTITY_ITEM) {
                sameTarget = existing.getTargetEntityIdNum() == context.targetEntity().getId();
            }

            if (sameTarget) {
                LOGGER.debug("[{}] Ignored: duplicate start for {} (already active)",
                        player.getScoreboardName(), describeTarget(context));
                return;
            }
            // other target, drop the old one
            LOGGER.debug("[{}] Cancelled: {} replaced by new target {}",
                    player.getScoreboardName(),
                    describeTarget(existing), describeTarget(context));
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }

        if (!player.isAlive() || player.containerMenu != player.inventoryMenu) {
            LOGGER.debug("[{}] Ignored: {} not alive or has open menu",
                    player.getScoreboardName(), describeTarget(context));
            return;
        }

        long startTick = player.level().getGameTime();
        InteractionState newState = new InteractionState(startTick, duration, context, timerClass);
        activeInteractions.put(player.getUUID(), newState);

        LOGGER.debug("[{}] Started: {} interaction for {} ticks",
                player.getScoreboardName(), describeTarget(context), duration);

        // tell client the server start tick so the ring matches
        PacketDistributor.sendToPlayer(player, new ConfirmStartS2C(duration, startTick));
        Guide.did(player, "timed");
    }

    private static String describeTarget(InteractionContext ctx) {
        return ctx.kind() +
                (ctx.hasBlockTarget() ? " @ " + ctx.targetPos() : "") +
                (ctx.hasEntityTarget() ? " entity=" + BuiltInRegistries.ENTITY_TYPE.getKey(ctx.targetEntity().getType()) : "");
    }

    private static String describeTarget(InteractionState state) {
        return state.getKind() +
                (state.getTargetPos() != null ? " @ " + state.getTargetPos() : "") +
                (state.getTargetEntityId() != null ? " entity=" + state.getTargetEntityId() : "");
    }

    public static void handleCancel(ServerPlayer player, String reason) {
        InteractionState state = activeInteractions.remove(player.getUUID());
        if (state != null) {
            LOGGER.debug("[{}] Cancelled: {} (reason: {})",
                    player.getScoreboardName(), describeTarget(state), reason);
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }
    }

    public static final List<BiPredicate<ServerPlayer, BlockHitResult>> CUSTOM_COMPLETIONS =
            new CopyOnWriteArrayList<>();

    // smithy stations: replay the blocks own use whole with what's in hand now, like vanilla (useItemOn, then useWithoutItem if it wants empty hand)
    private static void completeCustomBlockInteraction(ServerPlayer player, InteractionState state) {
        if (!validateItemInHand(player, state, "custom")) return;
        for (var completion : CUSTOM_COMPLETIONS) {
            if (completion.test(player, state.getHitVec())) {
                player.swing(state.getHand(), true);
                return;
            }
        }
        Level level = player.level();
        BlockState blockState = level.getBlockState(state.getTargetPos());
        InteractionHand hand = state.getHand();
        InteractionResult result = blockState.useItemOn(player.getItemInHand(hand), level, player, hand, state.getHitVec());
        if (result instanceof InteractionResult.TryEmptyHandInteraction && hand == InteractionHand.MAIN_HAND) {
            blockState.useWithoutItem(level, player, state.getHitVec());
        }
        player.swing(hand, true);
    }

    // replay the vanilla block click with the saved hit, hand and item
    private static void completeBlockInteraction(ServerPlayer player, InteractionState state) {
        if (!validateItemInHand(player, state, "block")) return;

        Level level = player.level();
        BlockPos pos = state.getTargetPos();

        BlockHitResult hitVec = state.getHitVec();
        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // placing a block vs using one (chest etc)
        boolean isPlaceBlock = state.getTimerClass() == TimerClass.PLACE_BLOCK;

        if (isPlaceBlock) {
            BlockState target = level.getBlockState(pos);
            if (!player.isSecondaryUseActive() || item.doesSneakBypassUse(level, pos, player)) {
                InteractionResult own = target.useItemOn(item, level, player, hand, hitVec);
                if (own instanceof InteractionResult.TryEmptyHandInteraction && hand == InteractionHand.MAIN_HAND) {
                    own = target.useWithoutItem(level, player, hitVec);
                }
                if (own.consumesAction()) {
                    player.swing(hand, true);
                    return;
                }
            }
            // placing: item.useOn like vanilla does with a BlockItem
            InteractionResult result = item.useOn(
                    new UseOnContext(
                            player, hand, hitVec));

            // useOn plays the sound for everyone but the player, so play it again for them. placed block is at pos+face not pos
            Direction direction = hitVec.getDirection();
            BlockPos placedPos = pos.relative(direction);
            BlockState placedState = level.getBlockState(placedPos);
            SoundEvent placeSound = placedState.getBlock().getSoundType(placedState, level, placedPos, player).getPlaceSound();
            if (placeSound != null) {
                level.playSound(null, placedPos, placeSound, SoundSource.BLOCKS, 1.0f, 1.0f);
            }

            LOGGER.debug("[{}] Placed block at {} (hand={}, item={}, result={})",
                    player.getScoreboardName(), placedPos, hand,
                    item.isEmpty() ? "empty" : item.getItem().getDescriptionId(), result);
        } else {
            // use: useWithoutItem does chests, barrels, shulkers etc. it skips the actor for sound so we replay it,
            // but not if your holding a block (that block isn't part of it, no sound for it)
            BlockState blockState = level.getBlockState(pos);
            blockState.useWithoutItem(level, player, hitVec);

            if (item.isEmpty() || !(item.getItem() instanceof BlockItem)) {
                SoundEvent useSound = blockState.getBlock().getSoundType(blockState, level, pos, player).getPlaceSound();
                if (useSound != null) {
                    level.playSound(null, pos, useSound, SoundSource.BLOCKS, 1.0f, 1.0f);
                }
            }

            LOGGER.debug("[{}] Replayed vanilla block interaction at {} (hand={}, item={})",
                    player.getScoreboardName(), pos, hand,
                    item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
        }
    }

    // shears on sheep, bucket on cow. replay via interactLivingEntity
    private static void completeEntityItemInteraction(ServerPlayer player, InteractionState state) {
        if (!validateItemInHand(player, state, "entity_item")) return;

        Entity target = player.level().getEntity(state.getTargetEntityIdNum());
        if (target == null) {
            LOGGER.debug("[{}] Cannot complete entity-item interaction: entity {} not found",
                    player.getScoreboardName(), state.getTargetEntityIdNum());
            return;
        }

        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // shears: Sheep.interact() doesn't call the item, so call interactLivingEntity ourselves.
        // buckets: Cow.interact() handles them, target.interact() is fine
        if (!item.isEmpty() && target instanceof LivingEntity livingTarget) {
            if (InteractionPredicates.isShearsItem(item)) {
                item.interactLivingEntity(player, livingTarget, hand);
            } else {
                target.interact(player, hand, Vec3.ZERO);
            }
        }
        player.swing(hand, true);
        LOGGER.debug("[{}] Replayed vanilla entity-item interaction with {} (hand={}, item={})",
                player.getScoreboardName(), state.getTargetEntityId(), hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }

    // mounts and boats: entity.interact()
    private static void completeEntityInteraction(ServerPlayer player, InteractionState state) {
        if (!validateItemInHand(player, state, "entity")) return;

        Entity target = player.level().getEntity(state.getTargetEntityIdNum());
        if (target == null) {
            LOGGER.debug("[{}] Cannot complete entity interaction: entity {} not found",
                    player.getScoreboardName(), state.getTargetEntityIdNum());
            return;
        }

        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        target.interact(player, hand, Vec3.ZERO);
        LOGGER.debug("[{}] Replayed vanilla entity interaction with {} (hand={}, item={})",
                player.getScoreboardName(), state.getTargetEntityId(), hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }


    // item on block: hoe, shovel, frames, paintings, seeds, saplings, bone meal
    private static void completeItemOnBlockInteraction(ServerPlayer player, InteractionState state) {
        if (!validateItemInHand(player, state, "item_on_block")) return;

        Level level = player.level();
        BlockPos pos = state.getTargetPos();

        BlockHitResult hitVec = state.getHitVec();
        InteractionHand hand = state.getHand();
        ItemStack item = state.getItemInHand();

        // ItemStack.useOn not item.useOn, or durability and consumption get skipped
        BlockState stateBefore = level.getBlockState(pos);
        if (!item.isEmpty()) {
            UseOnContext context =
                    new UseOnContext(player, hand, hitVec);
            item.useOn(context);
        }

        player.swing(hand, true);
        // hoe/shovel already play their sound (to others). don't double it, others get it below
        String actionKey = state.getKind().name();
        if ("harvest_crop".equals(actionKey)) {
            // crop: drop via getDrops then replant
            BlockState blockState = level.getBlockState(pos);
            if (blockState.getBlock() instanceof CropBlock cropBlock) {
                blockState.getBlock().getDrops(blockState, (ServerLevel)level, pos, null).forEach(drop -> {
                    ItemStack stack = new ItemStack(drop.getItem());
                    Block.popResource(level, pos, stack);
                });
                // back to stage 0
                BlockState newState = cropBlock.defaultBlockState();
                level.setBlock(pos, newState, Block.UPDATE_ALL);
            }
        } else {
            // rest (frame, painting, pot, seeds...) sound for everyone incl the actor
            BlockState blockState = level.getBlockState(pos);
            SoundEvent useSound = blockState.getBlock().getSoundType(blockState, level, pos, player).getPlaceSound();
            if (useSound != null) {
                player.level().playSound(null, pos, useSound, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
        }

        LOGGER.debug("[{}] Replayed vanilla item-on-block interaction: {} at {} (hand={}, item={})",
                player.getScoreboardName(), state.getKind().name(), pos, hand,
                item.isEmpty() ? "empty" : item.getItem().getDescriptionId());
    }

    // same item same hand? if not cancel
    private static boolean validateItemInHand(ServerPlayer player, InteractionState state, String interactionType) {
        InteractionHand hand = state.getHand();
        ItemStack savedItem = state.getItemInHand();
        ItemStack currentItem = player.getItemInHand(hand);

        if (savedItem.isEmpty() && currentItem.isEmpty()) {
            return true;  // both empty
        }
        if (savedItem.isEmpty() != currentItem.isEmpty()) {
            LOGGER.debug("[{}] Cancelled: {} — item in hand changed ({} → {})",
                    player.getScoreboardName(), interactionType,
                    savedItem.isEmpty() ? "empty" : savedItem.getItem().getDescriptionId(),
                    currentItem.isEmpty() ? "empty" : currentItem.getItem().getDescriptionId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }
        if (!ItemStack.isSameItem(savedItem, currentItem)) {
            LOGGER.debug("[{}] Cancelled: {} — item in hand changed ({} → {})",
                    player.getScoreboardName(), interactionType,
                    savedItem.getItem().getDescriptionId(), currentItem.getItem().getDescriptionId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return false;
        }
        return true;
    }

    // slot or hand changed = cancel
    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Pre event) {
        Player playerEntity = event.getEntity();
        if (playerEntity.level().isClientSide()) return;
        
        ServerPlayer player = (ServerPlayer) playerEntity;
        InteractionState state = activeInteractions.get(player.getUUID());
        if (state == null) return;

        InteractionHand currentHand = player.getUsedItemHand();
        if (currentHand != InteractionHand.MAIN_HAND && currentHand != InteractionHand.OFF_HAND) {
            // eating or drinking something, cancel
            LOGGER.debug("[{}] Cancelled: {} — player started using item",
                    player.getScoreboardName(), describeTarget(state));
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
            return;
        }

        // item moved (swap hands, other hotbar slot)
        InteractionHand hand = state.getHand();
        ItemStack savedItem = state.getItemInHand();
        ItemStack currentItem = player.getItemInHand(hand);

        if (!savedItem.isEmpty() && !ItemStack.isSameItem(savedItem, currentItem)) {
            LOGGER.debug("[{}] Cancelled: {} — inventory slot changed ({} → {})",
                    player.getScoreboardName(), describeTarget(state),
                    savedItem.getItem().getDescriptionId(),
                    currentItem.isEmpty() ? "empty" : currentItem.getItem().getDescriptionId());
            activeInteractions.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ConfirmCancelS2C());
        }
    }
}
