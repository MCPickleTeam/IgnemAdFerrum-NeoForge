package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.GrindstoneBlock;

public record GrindC2S(float along, boolean press, boolean push) implements CustomPacketPayload {
    public static final Type<GrindC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "grind"));
    public static final StreamCodec<ByteBuf, GrindC2S> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, GrindC2S::along,
            ByteBufCodecs.BOOL, GrindC2S::press, ByteBufCodecs.BOOL, GrindC2S::push, GrindC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(GrindC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                GrindstoneBlock.work(player, packet.along(), packet.press(), packet.push());
            }
        });
    }
}
