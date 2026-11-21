package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.client.InteractionProgressRenderer;

/**
 * Server → Client: sync timing config (enabled, holdToUse, skipInCreative, block durations, entity durations).
 */
public record ConfigSyncS2C(
        boolean enabled,
        boolean holdToUse,
        boolean skipInCreative,
        Map<String, Integer> blockDurations,
        Map<String, Integer> entityDurations
) implements CustomPacketPayload {

    public static final Type<ConfigSyncS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "config_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigSyncS2C> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL,
                    ConfigSyncS2C::enabled,
                    ByteBufCodecs.BOOL,
                    ConfigSyncS2C::holdToUse,
                    ByteBufCodecs.BOOL,
                    ConfigSyncS2C::skipInCreative,
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT),
                    ConfigSyncS2C::blockDurations,
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT),
                    ConfigSyncS2C::entityDurations,
                    ConfigSyncS2C::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConfigSyncS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            InteractionProgressRenderer.syncConfig(packet.enabled(), packet.holdToUse(), packet.skipInCreative(), packet.blockDurations(), packet.entityDurations());
            org.slf4j.LoggerFactory.getLogger(ConfigSyncS2C.class).info(
                    "[Client] Received ConfigSyncS2C: enabled={}, {} timed blocks, {} timed entities",
                    packet.enabled(), packet.blockDurations().size(), packet.entityDurations().size());
        });
    }
}
