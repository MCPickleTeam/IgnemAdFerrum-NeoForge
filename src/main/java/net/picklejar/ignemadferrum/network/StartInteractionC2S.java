package net.picklejar.ignemadferrum.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * Client → Server: player started interacting with a timed block.
 */
public record StartInteractionC2S(BlockPos targetPos) implements CustomPacketPayload {

    public static final Type<StartInteractionC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "start_interaction_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StartInteractionC2S> STREAM_CODEC =
            StreamCodec.ofMember(
                    (StartInteractionC2S pkt, RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(pkt.targetPos()),
                    (RegistryFriendlyByteBuf buf) -> new StartInteractionC2S(buf.readBlockPos()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StartInteractionC2S packet, IPayloadContext context) {
        // Deprecated: server now handles RightClickBlock directly via BlockInteractionHandler.
        // This packet is kept for backward compatibility but no longer starts interactions.
        context.enqueueWork(() -> {
            // No-op — server-side RightClickBlock handler takes care of starting interactions
        });
    }
}
