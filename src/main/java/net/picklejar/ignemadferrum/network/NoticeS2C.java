package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record NoticeS2C(String heading, String text, List<String> args, String item) implements CustomPacketPayload {
    public static final Type<NoticeS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "notice"));
    public static final StreamCodec<ByteBuf, NoticeS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, NoticeS2C::heading,
            ByteBufCodecs.STRING_UTF8, NoticeS2C::text,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(16)), NoticeS2C::args,
            ByteBufCodecs.STRING_UTF8, NoticeS2C::item,
            NoticeS2C::new);

    public static volatile Consumer<NoticeS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(NoticeS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<NoticeS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
