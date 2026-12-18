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

public class BlockAdapter {
    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getSide() != LogicalSide.SERVER) return;

        ServerPlayer player = (ServerPlayer) event.getEntity();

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
