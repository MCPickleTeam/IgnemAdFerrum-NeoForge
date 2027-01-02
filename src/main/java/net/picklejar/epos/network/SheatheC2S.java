package net.picklejar.epos.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;
import net.picklejar.epos.equipment.Sheathing;


public record SheatheC2S() implements CustomPacketPayload {
    public static final SheatheC2S INSTANCE = new SheatheC2S();
    public static final Type<SheatheC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "sheathe"));
    public static final StreamCodec<ByteBuf, SheatheC2S> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SheatheC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Sheathing.toggle(player);
            }
        });
    }
}
