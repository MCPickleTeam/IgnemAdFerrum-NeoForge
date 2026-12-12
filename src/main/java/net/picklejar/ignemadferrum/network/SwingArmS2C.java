package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * Server → Client: tell a player to swing another player's arm.
 * Sent to all nearby players when a timed interaction completes.
 */
public record SwingArmS2C(int entityId) implements CustomPacketPayload {

    public static final Type<SwingArmS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "swing_arm"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SwingArmS2C> STREAM_CODEC =
            StreamCodec.ofMember(
                    (SwingArmS2C pkt, RegistryFriendlyByteBuf buf) -> buf.writeInt(pkt.entityId()),
                    (RegistryFriendlyByteBuf buf) -> new SwingArmS2C(buf.readInt())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SwingArmS2C packet, IPayloadContext context) {
        // Client-side handling is done via NetworkEvent in InteractionProgressBarRenderer
        context.enqueueWork(() -> {
            // No-op - handled by client source set
        });
    }
}
