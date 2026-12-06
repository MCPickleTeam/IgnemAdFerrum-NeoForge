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

/**
 * Server → Client: what a player wears, place by place (in the order of {@code EquipmentSlotKind}; an empty string
 * for nothing), so that everyone around sees their clothing and armour on them.
 */
public record WornS2C(int entityId, List<String> items) implements CustomPacketPayload {
    public static final Type<WornS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "worn"));
    public static final StreamCodec<ByteBuf, WornS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WornS2C::entityId,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), WornS2C::items,
            WornS2C::new);

    public static volatile Consumer<WornS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WornS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<WornS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
