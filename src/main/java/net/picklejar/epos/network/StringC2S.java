package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.Stringing;

public record StringC2S() implements CustomPacketPayload {
    public static final StringC2S CLICK = new StringC2S();
    public static final Type<StringC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "string_click"));
    public static final StreamCodec<ByteBuf, StringC2S> STREAM_CODEC = StreamCodec.unit(CLICK);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StringC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Stringing.click(player);
            }
        });
    }
}
