package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.Smithing;

public record StationC2S(BlockPos station, boolean at) implements CustomPacketPayload {
    public static final Type<StationC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "station"));
    public static final StreamCodec<ByteBuf, StationC2S> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StationC2S::station, ByteBufCodecs.BOOL, StationC2S::at, StationC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StationC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Smithing.setStation(player, packet.at() && player.distanceToSqr(packet.station().getCenter()) < 49
                        && net.picklejar.ignemadferrum.smithing.Strikes.mayWork(player, packet.station()) ? packet.station() : null);
                if (packet.at() && Smithing.at(player, packet.station())
                        && player.level().getBlockState(packet.station()).getBlock() instanceof net.picklejar.ignemadferrum.smithing.AnvilBlock) {
                    net.picklejar.ignemadferrum.smithing.Hammers.take(player);
                }
            }
        });
    }
}
