package net.picklejar.ignemadferrum.client;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Client-side handler for S2C timing packets.
 * Registers the same packet types as PacketRegistration but with client-side handlers
 * that call InteractionProgressBarRenderer methods directly.
 */
public class InteractionTimingClientHandler {

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var builder = event.registrar("iaf-timing-client");
        
        builder.playToClient(
                net.picklejar.ignemadferrum.network.ConfirmStartS2C.TYPE,
                net.picklejar.ignemadferrum.network.ConfirmStartS2C.STREAM_CODEC,
                (packet, context) -> InteractionProgressBarRenderer.onConfirmStart(packet.durationTicks()));

        builder.playToClient(
                net.picklejar.ignemadferrum.network.ConfirmCancelS2C.TYPE,
                net.picklejar.ignemadferrum.network.ConfirmCancelS2C.STREAM_CODEC,
                (packet, context) -> InteractionProgressBarRenderer.cancelClient("server_cancelled"));

        builder.playToClient(
                net.picklejar.ignemadferrum.network.ConfirmCompleteS2C.TYPE,
                net.picklejar.ignemadferrum.network.ConfirmCompleteS2C.STREAM_CODEC,
                (packet, context) -> InteractionProgressBarRenderer.onConfirmComplete());

        builder.playToClient(
                net.picklejar.ignemadferrum.network.SwingArmS2C.TYPE,
                net.picklejar.ignemadferrum.network.SwingArmS2C.STREAM_CODEC,
                (packet, context) -> InteractionProgressBarRenderer.onSwingArm(packet.entityId()));
    }
}
