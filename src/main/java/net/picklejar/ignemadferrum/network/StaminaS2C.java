package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/** Server → Client: the player's stamina, the most they can have now, their nourishment, and whether they are winded (for the hud). */
public record StaminaS2C(float stamina, float max, float nourishment, boolean winded) implements CustomPacketPayload {
    public static final Type<StaminaS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "stamina"));
    public static final StreamCodec<ByteBuf, StaminaS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, StaminaS2C::stamina,
            ByteBufCodecs.FLOAT, StaminaS2C::max,
            ByteBufCodecs.FLOAT, StaminaS2C::nourishment,
            ByteBufCodecs.BOOL, StaminaS2C::winded,
            StaminaS2C::new);

    public static volatile Consumer<StaminaS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StaminaS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<StaminaS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
