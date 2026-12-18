package net.picklejar.ignemadferrum.network;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record BreakS2C(BlockPos pos, int ticks, boolean struck, boolean refused) implements CustomPacketPayload {
    public static final Type<BreakS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "break_blow"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BreakS2C> STREAM_CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, BreakS2C::pos, ByteBufCodecs.VAR_INT, BreakS2C::ticks,
                    ByteBufCodecs.BOOL, BreakS2C::struck, ByteBufCodecs.BOOL, BreakS2C::refused, BreakS2C::new);
    public static volatile Consumer<BreakS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BreakS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (clientHandler != null) {
                clientHandler.accept(packet);
            }
        });
    }
}
