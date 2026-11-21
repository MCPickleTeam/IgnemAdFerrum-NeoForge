package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.timing.InteractionTimer;

/**
 * Client → Server: player cancelled the interaction (released button, changed target, etc.).
 */
public record CancelInteractionC2S() implements CustomPacketPayload {

    public static final Type<CancelInteractionC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "cancel_interaction_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CancelInteractionC2S> STREAM_CODEC =
            StreamCodec.unit(new CancelInteractionC2S());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CancelInteractionC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp) {
                InteractionTimer.handleCancel(sp, "client_cancel");
            }
        });
    }
}
