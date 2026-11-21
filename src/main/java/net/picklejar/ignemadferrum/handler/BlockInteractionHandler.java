package net.picklejar.ignemadferrum.handler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.InteractionTimer;

/**
 * Server-side handler for RightClickBlock events.
 * This is the authoritative side: it cancels vanilla interaction for timed blocks
 * and delegates to InteractionTimer for the actual timing logic.
 *
 * Stage 1: Diagnostic logging only (no behavior change).
 * Stage 2: Server-side cancel + timer start.
 */
public class BlockInteractionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(BlockInteractionHandler.class);

    /**
     * Server-side RightClickBlock handler.
     *
     * Stage 1: Logs every RightClickBlock event for diagnostics.
     * Stage 2: Cancels event for timed blocks and starts timer.
     */
    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        // Only server side
        if (event.getSide() != LogicalSide.SERVER) return;

        ServerPlayer player = (ServerPlayer) event.getEntity();
        BlockPos pos = event.getPos();
        Identifier blockId = BuiltInRegistries.BLOCK.getKey(
                event.getLevel().getBlockState(pos).getBlock());
        String blockIdStr = blockId.toString();
        InteractionHand hand = event.getHand();
        ItemStack itemInHand = event.getItemStack();
        BlockHitResult hitVec = event.getHitVec();

        // Stage 1: Diagnostic logging
        boolean hasActiveInteraction = InteractionTimer.hasActiveInteraction(player.getUUID());
        LOGGER.info("[Server] RightClickBlock: {} at {} hand={} item={} useBlock={} useItem={} activeInteraction={}",
                blockIdStr, pos, hand, itemInHand.isEmpty() ? "empty" : itemInHand.getItem().getDescriptionId(),
                event.getUseBlock(), event.getUseItem(), hasActiveInteraction);

        // Stage 2: Server-side cancel for timed blocks
        if (!ModConfigs.getTiming().isEnabled()) {
            LOGGER.info("[Server] RightClickBlock: {} — SKIPPED (module disabled)", blockIdStr);
            return;
        }

        // Skip creative/spectator
        if (ModConfigs.getTiming().isSkipInCreative() &&
                (player.getAbilities().instabuild || player.isSpectator())) {
            LOGGER.info("[Server] RightClickBlock: {} — SKIPPED (creative/spectator)", blockIdStr);
            return;
        }

        // Check if block is timed
        if (!ModConfigs.getTiming().isTimedBlock(blockIdStr)) {
            LOGGER.info("[Server] RightClickBlock: {} — SKIPPED (not a timed block)", blockIdStr);
            return;
        }

        int duration = ModConfigs.getTiming().getBlockDuration(blockIdStr);
        if (duration <= 0) {
            LOGGER.info("[Server] RightClickBlock: {} — SKIPPED (duration <= 0)", blockIdStr);
            return;
        }

        // Cancel vanilla interaction — this prevents instant chest opening
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        LOGGER.info("[Server] RightClickBlock: {} — CANCELED on server, starting timer for {} ticks",
                blockIdStr, duration);

        // Delegate to InteractionTimer to start the interaction
        InteractionTimer.handleStart(player, pos, hitVec, hand, itemInHand.copy(), duration);
    }
}
