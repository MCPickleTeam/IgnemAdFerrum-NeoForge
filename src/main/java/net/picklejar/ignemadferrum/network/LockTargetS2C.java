package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.function.IntConsumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/** Server → Client: a fight began with this entity (it struck the player, or the player struck it first). */
public record LockTargetS2C(int entityId) implements CustomPacketPayload {
    public static final Type<LockTargetS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "lock_target"));
    public static final StreamCodec<ByteBuf, LockTargetS2C> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(LockTargetS2C::new, LockTargetS2C::entityId);

    public static volatile IntConsumer clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LockTargetS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            IntConsumer handler = clientHandler;
            if (handler != null) {
                handler.accept(packet.entityId());
            }
        });
    }
}
