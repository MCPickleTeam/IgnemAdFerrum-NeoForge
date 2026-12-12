package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.Swing;

/** Client → Server: the direction the player picked on the combat rose. */
public record AttackDirectionC2S(int direction) implements CustomPacketPayload {
    public static final Type<AttackDirectionC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "attack_direction"));
    public static final StreamCodec<ByteBuf, AttackDirectionC2S> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(AttackDirectionC2S::new, AttackDirectionC2S::direction);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AttackDirectionC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            AttackDirection direction = AttackDirection.byIndex(packet.direction());
            AttackDirection.choose(player, direction);
            // others see the fighter's guard move
            PacketDistributor.sendToPlayersTrackingEntity(player, new SwingS2C(
                    player.getId(), SwingS2C.STANCE, direction.ordinal(), 0,
                    Swing.style(player.getMainHandItem())));
        });
    }
}
