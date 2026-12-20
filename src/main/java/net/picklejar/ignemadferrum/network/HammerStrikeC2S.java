package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.Strikes;


public record HammerStrikeC2S(BlockPos target, double x, double y, double z, float markX, float markZ, double time) implements CustomPacketPayload {
    public static final Type<HammerStrikeC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hammer_strike"));
    public static final StreamCodec<ByteBuf, HammerStrikeC2S> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, HammerStrikeC2S::target, ByteBufCodecs.DOUBLE, HammerStrikeC2S::x,
            ByteBufCodecs.DOUBLE, HammerStrikeC2S::y, ByteBufCodecs.DOUBLE, HammerStrikeC2S::z,
            ByteBufCodecs.FLOAT, HammerStrikeC2S::markX, ByteBufCodecs.FLOAT, HammerStrikeC2S::markZ,
            ByteBufCodecs.DOUBLE, HammerStrikeC2S::time, HammerStrikeC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HammerStrikeC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Strikes.raise(player, packet.target(), new Vec3(packet.x(), packet.y(), packet.z()), packet.markX(), packet.markZ(), packet.time());
            }
        });
    }
}
