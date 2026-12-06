package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.FistGuard;

/** Client → Server: the player raised (or lowered) their bare fists to guard. */
public record FistGuardC2S(boolean raised) implements CustomPacketPayload {
    public static final Type<FistGuardC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "fist_guard"));
    public static final StreamCodec<ByteBuf, FistGuardC2S> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(FistGuardC2S::new, FistGuardC2S::raised);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FistGuardC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                FistGuard.set(player, packet.raised());
            }
        });
    }
}
