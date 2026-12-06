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
 * Server → Client: how much danger the player is in, for the sign at the top of the screen: 0 none, 1 noticed (a foe
 * has seen them and is coming), 2 attacked (a foe is on them); how many foes; and the bearing of the nearest one
 * relative to where the player faces (degrees, 0 ahead, positive to the right).
 */
public record ThreatS2C(int level, int foes, float bearing) implements CustomPacketPayload {
    public static final int NONE = 0;
    public static final int NOTICED = 1;
    public static final int ATTACKED = 2;

    public static final Type<ThreatS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "threat"));
    public static final StreamCodec<ByteBuf, ThreatS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ThreatS2C::level,
            ByteBufCodecs.VAR_INT, ThreatS2C::foes,
            ByteBufCodecs.FLOAT, ThreatS2C::bearing,
            ThreatS2C::new);

    public static volatile Consumer<ThreatS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ThreatS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<ThreatS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
