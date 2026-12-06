package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.CombatData;

/** Server → Client: the combat values of weapons and worn pieces (for tooltips and the inventory screen). */
public record CombatDataS2C(String json) implements CustomPacketPayload {
    public static final Type<CombatDataS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "combat_data"));
    public static final StreamCodec<ByteBuf, CombatDataS2C> STREAM_CODEC =
            ByteBufCodecs.stringUtf8(1 << 21).map(CombatDataS2C::new, CombatDataS2C::json);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CombatDataS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> CombatData.accept(packet.json()));
    }
}
