package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * Server → Client: how a blow went through the layers (see {@code HitFlow}): the body part, the leading kind of
 * damage, the result at the armour, under-armour and clothing (-1 none, 0 blocked, 1 worn, 2 pierced), the wound,
 * the damage, and whether this player took the blow (or dealt it).
 */
public record HitFlowS2C(String part, int kind, int armour, int underArmour, int clothing, int wound, float damage,
                         boolean taken) implements CustomPacketPayload {
    public static final Type<HitFlowS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hit_flow"));
    public static final StreamCodec<ByteBuf, HitFlowS2C> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, packet.part());
                buf.writeByte(packet.kind());
                buf.writeByte(packet.armour());
                buf.writeByte(packet.underArmour());
                buf.writeByte(packet.clothing());
                buf.writeByte(packet.wound());
                buf.writeFloat(packet.damage());
                buf.writeBoolean(packet.taken());
            },
            buf -> new HitFlowS2C(ByteBufCodecs.STRING_UTF8.decode(buf), buf.readByte(), buf.readByte(),
                    buf.readByte(), buf.readByte(), buf.readByte(), buf.readFloat(), buf.readBoolean()));

    public static volatile Consumer<HitFlowS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HitFlowS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<HitFlowS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
