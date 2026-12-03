package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.util.Set;

/**
 * Client → Server: teleport to a point picked on the Terrumbra map. Only players allowed to
 * use {@code /tp} may do it; the server checks that again because the client can not be trusted.
 */
public record MapTeleportC2S(int blockX, int blockZ) implements CustomPacketPayload {

    public static final Type<MapTeleportC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "map_teleport_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MapTeleportC2S> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MapTeleportC2S::blockX,
            ByteBufCodecs.VAR_INT, MapTeleportC2S::blockZ,
            MapTeleportC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MapTeleportC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                return;
            }
            ServerLevel level = player.level().getServer().getLevel(IgnemAdFerrum.TERRUMBRA_LEVEL);
            if (level == null || !level.getWorldBorder().isWithinBounds(packet.blockX(), packet.blockZ())) {
                return;
            }
            // Loading the chunk generates it, so the height is the real surface.
            level.getChunk(packet.blockX() >> 4, packet.blockZ() >> 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, packet.blockX(), packet.blockZ());
            player.teleportTo(level, packet.blockX() + 0.5, y, packet.blockZ() + 0.5, Set.of(),
                    player.getYRot(), player.getXRot(), true);
        });
    }
}
