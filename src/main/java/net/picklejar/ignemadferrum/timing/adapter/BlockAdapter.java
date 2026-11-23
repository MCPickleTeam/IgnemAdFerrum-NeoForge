package net.picklejar.ignemadferrum.timing.adapter;

import net.minecraft.server.level.ServerPlayer;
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

        // Shift-click bypasses the timer system — vanilla priority logic handles it.
        // This prevents: shift+food on a block triggering block timer, shift+block on chest placing block instead of opening.
        if (player.isShiftKeyDown()) {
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
