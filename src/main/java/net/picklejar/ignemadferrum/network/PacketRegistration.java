package net.picklejar.ignemadferrum.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Registers all network packets for the interaction timing system.
 */
public class PacketRegistration {

    @SubscribeEvent
    public void registerPayloads(RegisterPayloadHandlersEvent event) {
        var builder = event.registrar("iaf-timing");

        // C2S packets
        builder.playToServer(
                StartInteractionC2S.TYPE,
                StartInteractionC2S.STREAM_CODEC,
                StartInteractionC2S::handle);

        builder.playToServer(
                CancelInteractionC2S.TYPE,
                CancelInteractionC2S.STREAM_CODEC,
                CancelInteractionC2S::handle);

        // S2C packets
        builder.playToClient(
                ConfigSyncS2C.TYPE,
                ConfigSyncS2C.STREAM_CODEC,
                ConfigSyncS2C::handle);

        builder.playToClient(
                ConfirmStartS2C.TYPE,
                ConfirmStartS2C.STREAM_CODEC,
                ConfirmStartS2C::handle);

        builder.playToClient(
                ConfirmCancelS2C.TYPE,
                ConfirmCancelS2C.STREAM_CODEC,
                ConfirmCancelS2C::handle);

        builder.playToClient(
                ConfirmCompleteS2C.TYPE,
                ConfirmCompleteS2C.STREAM_CODEC,
                ConfirmCompleteS2C::handle);
    }
}
