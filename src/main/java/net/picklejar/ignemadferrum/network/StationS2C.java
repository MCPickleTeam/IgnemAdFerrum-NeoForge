package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record StationS2C(int entityId, BlockPos station, boolean at, Vec3 spot, int ticks) implements CustomPacketPayload {
    public static final Type<StationS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "station_worker"));
    public static final StreamCodec<ByteBuf, StationS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StationS2C::entityId,
            BlockPos.STREAM_CODEC, StationS2C::station,
            ByteBufCodecs.BOOL, StationS2C::at,
            Vec3.STREAM_CODEC, StationS2C::spot,
            ByteBufCodecs.VAR_INT, StationS2C::ticks,
            StationS2C::new);

    public static volatile Consumer<StationS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StationS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<StationS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
