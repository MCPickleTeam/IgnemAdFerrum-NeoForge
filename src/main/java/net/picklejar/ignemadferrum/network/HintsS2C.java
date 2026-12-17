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

public record HintsS2C(boolean fresh, List<Hint> hints) implements CustomPacketPayload {
    public record Hint(Identifier id, String chapter) {
        static final StreamCodec<ByteBuf, Hint> STREAM_CODEC = StreamCodec.composite(Identifier.STREAM_CODEC, Hint::id,
                ByteBufCodecs.STRING_UTF8, Hint::chapter, Hint::new);

        public String key(String what) {
            return "hint." + id.getNamespace() + "." + id.getPath().replace('/', '.') + "." + what;
        }
    }

    public static final Type<HintsS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hints"));
    public static final StreamCodec<ByteBuf, HintsS2C> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, HintsS2C::fresh,
            Hint.STREAM_CODEC.apply(ByteBufCodecs.list()), HintsS2C::hints, HintsS2C::new);
    public static volatile Consumer<HintsS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HintsS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (clientHandler != null) {
                clientHandler.accept(packet);
            }
        });
    }
}
