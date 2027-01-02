package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;


public record SwingS2C(int entityId, int kind, int direction, int durationTicks, int style, int at)
        implements CustomPacketPayload {
    public static final int ANYONE = -1;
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
    public static final int FINISH = 10;
    public static final int FINISHED = 11;
    public static final int DRAW = 12;
    public static final int SHEATHE = 13;

    public static final Type<SwingS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "swing"));
    public static final StreamCodec<ByteBuf, SwingS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SwingS2C::entityId,
            ByteBufCodecs.VAR_INT, SwingS2C::kind,
            ByteBufCodecs.VAR_INT, SwingS2C::direction,
            ByteBufCodecs.VAR_INT, SwingS2C::durationTicks,
            ByteBufCodecs.VAR_INT, SwingS2C::style,
            ByteBufCodecs.VAR_INT, SwingS2C::at,
            SwingS2C::new);

    public SwingS2C(int entityId, int kind, int direction, int durationTicks, int style) {
        this(entityId, kind, direction, durationTicks, style, ANYONE);
    }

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
