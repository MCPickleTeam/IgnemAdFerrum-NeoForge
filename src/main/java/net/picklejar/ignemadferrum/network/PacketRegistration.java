package net.picklejar.ignemadferrum.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Registers C2S and ConfigSyncS2C network packets for the interaction timing system.
 * S2C packets (ConfirmStart, ConfirmCancel, ConfirmComplete, SwingArm) are registered
 * in InteractionTimingClientHandler (client source set) with client-side handlers.
 */
public class PacketRegistration {

    @SubscribeEvent
    public void registerPayloads(RegisterPayloadHandlersEvent event) {
        var builder = event.registrar("iaf-timing");

        // C2S packets
        builder.playToServer(
                CancelInteractionC2S.TYPE,
                CancelInteractionC2S.STREAM_CODEC,
                CancelInteractionC2S::handle);

        // ConfigSyncS2C — registered here because it doesn't need client-side methods
        builder.playToClient(
                ConfigSyncS2C.TYPE,
                ConfigSyncS2C.STREAM_CODEC,
                ConfigSyncS2C::handle);
    }
}
