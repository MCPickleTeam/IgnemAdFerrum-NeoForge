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
 * Adapts EntityInteractSpecific events to InteractionContext.
 * Delegates context building to InteractionContextFactory for consistency with the client side.
 */
public class EntityAdapter {

    @SubscribeEvent
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getSide() != LogicalSide.SERVER) return;

        ServerPlayer player = (ServerPlayer) event.getEntity();

        // Shift-click bypasses the timer system — vanilla priority logic handles it.
        if (player.isShiftKeyDown()) {
            return;
        }

        InteractionContext context = InteractionContextFactory.forEntityClick(
                player, event.getHand(), event.getItemStack(),
                event.getTarget());

        if (InteractionPipeline.instance().handle(context)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
