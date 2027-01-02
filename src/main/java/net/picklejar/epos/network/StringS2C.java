package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.Stringing;

public record StringS2C(int entityId, float bend, boolean offhand) implements CustomPacketPayload {
    public static final Type<StringS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "string_bend"));
    public static final StreamCodec<ByteBuf, StringS2C> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, StringS2C::entityId,
            ByteBufCodecs.FLOAT, StringS2C::bend, ByteBufCodecs.BOOL, StringS2C::offhand, StringS2C::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StringS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> Stringing.show(packet));
    }
}
