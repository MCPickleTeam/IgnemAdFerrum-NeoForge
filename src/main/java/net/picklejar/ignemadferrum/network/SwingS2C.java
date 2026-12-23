package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;


public record SwingS2C(int entityId, int kind, int direction, int durationTicks, int style)
        implements CustomPacketPayload {
    public static final int ATTACK = 0;
    public static final int STANCE = 1;
    public static final int BLOCK = 2;
    public static final int STAGGER = 3;
    public static final int COMBO = 4;
    public static final int EXECUTION = 5;
    public static final int EXECUTED = 6;
    public static final int HIT = 7;
    public static final int WORK = 8;
    public static final int SMITH = 9;

    public static final Type<SwingS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "swing"));
    public static final StreamCodec<ByteBuf, SwingS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SwingS2C::entityId,
            ByteBufCodecs.VAR_INT, SwingS2C::kind,
            ByteBufCodecs.VAR_INT, SwingS2C::direction,
            ByteBufCodecs.VAR_INT, SwingS2C::durationTicks,
            ByteBufCodecs.VAR_INT, SwingS2C::style,
            SwingS2C::new);

    public static volatile Consumer<SwingS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SwingS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<SwingS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
