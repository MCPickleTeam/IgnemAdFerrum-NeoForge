package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record GatherS2C(int entityId, int bend) implements CustomPacketPayload {
    public static final int UPRIGHT = 0;
    public static final int REACH = 1;
    public static final int KNEEL = 2;
    public static final Type<GatherS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "gather"));
    public static final StreamCodec<ByteBuf, GatherS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GatherS2C::entityId,
            ByteBufCodecs.VAR_INT, GatherS2C::bend,
            GatherS2C::new);

    public static volatile Consumer<GatherS2C> clientHandler = packet -> { };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(GatherS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(packet));
    }
}
