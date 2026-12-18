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
import net.picklejar.ignemadferrum.knowledge.Knowledge;

public record KnowledgeS2C(List<String> known, List<String> categories, List<String> fresh) implements CustomPacketPayload {
    public static final Type<KnowledgeS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "knowledge"));
    public static final StreamCodec<ByteBuf, KnowledgeS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(4096)), KnowledgeS2C::known,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(4096)), KnowledgeS2C::categories,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(4096)), KnowledgeS2C::fresh,
            KnowledgeS2C::new);

    public static volatile Consumer<KnowledgeS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(KnowledgeS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Knowledge.receive(packet.known(), packet.categories());
            Consumer<KnowledgeS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
