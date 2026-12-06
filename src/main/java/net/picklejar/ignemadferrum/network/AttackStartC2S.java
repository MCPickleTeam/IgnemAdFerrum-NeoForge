package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.Swing;

/** Client → Server: the player clicked to swing their weapon in this direction. */
public record AttackStartC2S(int direction) implements CustomPacketPayload {
    public static final Type<AttackStartC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "attack_start"));
    public static final StreamCodec<ByteBuf, AttackStartC2S> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(AttackStartC2S::new, AttackStartC2S::direction);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AttackStartC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Swing.start(player, AttackDirection.byIndex(packet.direction()));
            }
        });
    }
}
