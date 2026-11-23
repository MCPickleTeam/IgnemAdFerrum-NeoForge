package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.client.InteractionProgressRenderer;

/**
 * Server → Client: confirm interaction started with duration and server start tick.
 * startTick allows client to calculate accurate progress without drift.
 */
public record ConfirmStartS2C(int durationTicks, long startTick) implements CustomPacketPayload {

    public static final Type<ConfirmStartS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "confirm_start"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfirmStartS2C> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    ConfirmStartS2C::durationTicks,
                    ByteBufCodecs.VAR_LONG,
                    ConfirmStartS2C::startTick,
                    ConfirmStartS2C::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConfirmStartS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            InteractionProgressRenderer.confirmStart(packet.durationTicks(), packet.startTick());
        });
    }
}
