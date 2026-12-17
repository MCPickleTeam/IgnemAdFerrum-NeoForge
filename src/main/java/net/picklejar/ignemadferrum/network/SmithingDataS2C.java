package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.SmithingSync;

public record SmithingDataS2C(String files) implements CustomPacketPayload {
    public static final Type<SmithingDataS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_data"));
    public static final StreamCodec<ByteBuf, SmithingDataS2C> STREAM_CODEC =
            ByteBufCodecs.stringUtf8(1 << 21).map(SmithingDataS2C::new, SmithingDataS2C::files);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SmithingDataS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> SmithingSync.accept(packet.files()));
    }
}
