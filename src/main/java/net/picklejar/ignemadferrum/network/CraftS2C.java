package net.picklejar.ignemadferrum.network;

import java.util.function.IntConsumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record CraftS2C(int ticks) implements CustomPacketPayload {
    public static final Type<CraftS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "craft_time"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftS2C> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, CraftS2C::ticks, CraftS2C::new);
    public static volatile IntConsumer clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (clientHandler != null) {
                clientHandler.accept(packet.ticks());
            }
        });
    }
}
