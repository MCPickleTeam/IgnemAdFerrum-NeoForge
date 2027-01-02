package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.Visor;


public record VisorC2S() implements CustomPacketPayload {
    public static final VisorC2S INSTANCE = new VisorC2S();
    public static final Type<VisorC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "visor"));
    public static final StreamCodec<ByteBuf, VisorC2S> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(VisorC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Visor.toggle(player);
            }
        });
    }
}
