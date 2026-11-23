package net.picklejar.ignemadferrum.timing.adapter;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import net.picklejar.ignemadferrum.timing.InteractionPipeline;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.InteractionContextFactory;

/**
 * Adapts RightClickBlock events to InteractionContext.
 * Delegates context building to InteractionContextFactory for consistency with the client side.
 */
public class BlockAdapter {

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getSide() != LogicalSide.SERVER) return;

        ServerPlayer player = (ServerPlayer) event.getEntity();

        // Ignore off-hand — NeoForge fires RightClickBlock for both hands.
        // If main hand has an item, we only want to process that hand.
        // If main hand is empty but off-hand has an item, process off-hand.
        // This prevents duplicate contexts (one with item, one empty) for the same click.
        if (event.getHand() != InteractionHand.MAIN_HAND && !player.getMainHandItem().isEmpty()) {
            return;
        }

        InteractionContext context = InteractionContextFactory.forBlockClick(
                player, event.getHand(), event.getItemStack(),
                event.getPos(), event.getHitVec());

        if (context == null) return;

        if (InteractionPipeline.instance().handle(context)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
