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
 * Server → Client: play a combat action on an entity's body: a swing, a change of stance, a blocked blow, or being
 * staggered; with its direction on the rose, its length and how the weapon is swung (its style).
 */
public record SwingS2C(int entityId, int kind, int direction, int durationTicks, int style)
        implements CustomPacketPayload {
    public static final int ATTACK = 0;
    public static final int STANCE = 1;
    public static final int BLOCK = 2;
    public static final int STAGGER = 3;
    /** A combo move: its finishing direction, and the combo (by its index) in the style field. */
    public static final int COMBO = 4;
    /** A finishing blow (the striker), and being finished (the foe). */
    public static final int EXECUTION = 5;
    public static final int EXECUTED = 6;
    /** A blow landed on this body (from the attacker's direction): it flinches. */
    public static final int HIT = 7;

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
