package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.skills.Skills;

/** Client → Server: the player picks a perk on the skills screen (the server checks the level, rank and points). */
public record LearnPerkC2S(String perk) implements CustomPacketPayload {
    public static final Type<LearnPerkC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "learn_perk"));
    public static final StreamCodec<ByteBuf, LearnPerkC2S> STREAM_CODEC =
            ByteBufCodecs.stringUtf8(128).map(LearnPerkC2S::new, LearnPerkC2S::perk);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LearnPerkC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
                Skills.learn(player, packet.perk());
            }
        });
    }
}
