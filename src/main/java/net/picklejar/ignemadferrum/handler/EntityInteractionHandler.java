package net.picklejar.ignemadferrum.handler;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.InteractionTimer;

/**
 * Server-side handler for EntityInteractSpecific events.
 * Cancels vanilla interaction for timed entities (mounts, boats) and delegates to InteractionTimer.
 */
public class EntityInteractionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityInteractionHandler.class);

    @SubscribeEvent
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        // Only server side
        if (event.getSide() != LogicalSide.SERVER) return;

        ServerPlayer player = (ServerPlayer) event.getEntity();
        Entity target = event.getTarget();
        Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        String entityIdStr = entityId.toString();
        InteractionHand hand = event.getHand();
        ItemStack itemInHand = event.getItemStack();

        // Diagnostic logging
        boolean hasActiveInteraction = InteractionTimer.hasActiveInteraction(player.getUUID());
        LOGGER.info("[Server] EntityInteractSpecific: {} hand={} item={} activeInteraction={}",
                entityIdStr, hand, itemInHand.isEmpty() ? "empty" : itemInHand.getItem().getDescriptionId(),
                hasActiveInteraction);

        // Module disabled
        if (!ModConfigs.getTiming().isEnabled()) {
            LOGGER.info("[Server] EntityInteractSpecific: {} — SKIPPED (module disabled)", entityIdStr);
            return;
        }

        // Skip creative/spectator
        if (ModConfigs.getTiming().isSkipInCreative() &&
                (player.getAbilities().instabuild || player.isSpectator())) {
            LOGGER.info("[Server] EntityInteractSpecific: {} — SKIPPED (creative/spectator)", entityIdStr);
            return;
        }

        // Check if entity is timed
        if (!ModConfigs.getTiming().isTimedEntity(entityIdStr)) {
            LOGGER.info("[Server] EntityInteractSpecific: {} — SKIPPED (not a timed entity)", entityIdStr);
            return;
        }

        int duration = ModConfigs.getTiming().getEntityDuration(entityIdStr);
        if (duration <= 0) {
            LOGGER.info("[Server] EntityInteractSpecific: {} — SKIPPED (duration <= 0)", entityIdStr);
            return;
        }

        // Cancel vanilla interaction — this prevents instant mount/boat entry
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        LOGGER.info("[Server] EntityInteractSpecific: {} — CANCELED on server, starting timer for {} ticks",
                entityIdStr, duration);

        // Delegate to InteractionTimer to start the interaction
        InteractionTimer.handleEntityStart(player, target, hand, itemInHand.copy(), duration);
    }
}
