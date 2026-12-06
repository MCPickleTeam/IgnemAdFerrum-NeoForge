package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * Server → Client: the player's condition for the status icons, the paper doll and the condition screen: wounds by
 * zone (head, torso, arms, legs, feet: bruises and cuts 0..3, broken bones 0/1), bleeding (0..3), the condition of
 * each worn layer (3 per zone: 0 none, 1 whole, 2 worn, 3 damaged, 4 broken), the conditions around the body (bits),
 * and what is worn weighs (kg) and how warm it keeps.
 */
public record StatusS2C(int[] bruises, int[] cuts, int[] fractures, int bleeding, int[] layers, int flags,
                        float weight, float warmth) implements CustomPacketPayload {
    public static final int WET = 1;
    public static final int COLD = 1 << 1;
    public static final int SEVERE_COLD = 1 << 2;
    public static final int HEAT = 1 << 3;
    public static final int BURDEN = 1 << 4;
    public static final int HEAVY_BURDEN = 1 << 5;
    public static final int EXHAUSTED = 1 << 6;
    public static final int SEVERE_EXHAUSTION = 1 << 7;
    public static final int NOISY = 1 << 8;
    public static final int HIDDEN = 1 << 9;
    public static final int DIRTY = 1 << 10;
    public static final int FILTHY = 1 << 11;
    public static final int BLOODY = 1 << 12;
    public static final int SOAKED_IN_BLOOD = 1 << 13;

    public static final Type<StatusS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "status"));
    public static final StreamCodec<ByteBuf, StatusS2C> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                writeBytes(buf, packet.bruises());
                writeBytes(buf, packet.cuts());
                writeBytes(buf, packet.fractures());
                buf.writeByte(packet.bleeding());
                writeBytes(buf, packet.layers());
                buf.writeInt(packet.flags());
                buf.writeFloat(packet.weight());
                buf.writeFloat(packet.warmth());
            },
            buf -> new StatusS2C(readBytes(buf), readBytes(buf), readBytes(buf), buf.readByte(), readBytes(buf),
                    buf.readInt(), buf.readFloat(), buf.readFloat()));

    public static volatile Consumer<StatusS2C> clientHandler;

    private static void writeBytes(ByteBuf buf, int[] values) {
        buf.writeByte(values.length);
        for (int value : values) {
            buf.writeByte(value);
        }
    }

    private static int[] readBytes(ByteBuf buf) {
        int[] values = new int[buf.readByte()];
        for (int i = 0; i < values.length; i++) {
            values[i] = buf.readByte();
        }
        return values;
    }

    /** A digest, to send only changes. */
    public int hash() {
        return Arrays.hashCode(new int[]{Arrays.hashCode(bruises), Arrays.hashCode(cuts), Arrays.hashCode(fractures),
                bleeding, Arrays.hashCode(layers), flags, Math.round(weight * 10), Math.round(warmth * 10)});
    }

    public boolean has(int flag) {
        return (flags & flag) != 0;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StatusS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<StatusS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
