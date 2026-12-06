package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/** Server → Client: how much breath a foe has left (0..1) and whether it is winded. */
public record FoeStaminaS2C(int entityId, float ratio, boolean winded) implements CustomPacketPayload {
    public static final Type<FoeStaminaS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "foe_stamina"));
    public static final StreamCodec<ByteBuf, FoeStaminaS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FoeStaminaS2C::entityId,
            ByteBufCodecs.FLOAT, FoeStaminaS2C::ratio,
            ByteBufCodecs.BOOL, FoeStaminaS2C::winded,
            FoeStaminaS2C::new);

    public static volatile Consumer<FoeStaminaS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FoeStaminaS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<FoeStaminaS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
