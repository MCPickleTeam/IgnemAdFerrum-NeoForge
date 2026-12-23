package net.picklejar.ignemadferrum.network;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.client.InteractionProgressRenderer;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;
import org.slf4j.LoggerFactory;

public record ConfigSyncS2C(
        boolean enabled,
        boolean holdToUse,
        boolean skipInCreative,
        double globalMultiplier,
        Map<String, Double> classMultipliers,
        Map<String, Double> targetMultipliers,
        Map<String, String> timedItems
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
                    ByteBufCodecs.DOUBLE,
                    ConfigSyncS2C::globalMultiplier,
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.DOUBLE),
                    ConfigSyncS2C::classMultipliers,
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.DOUBLE),
                    ConfigSyncS2C::targetMultipliers,
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8),
                    ConfigSyncS2C::timedItems,
                    ConfigSyncS2C::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConfigSyncS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            InteractionProgressRenderer.syncConfig(packet.enabled(), packet.holdToUse(), packet.skipInCreative(),
                    packet.globalMultiplier(), packet.classMultipliers(), packet.targetMultipliers());
            TimerResolver.instance().setTimedItems(packet.timedItems());
            LoggerFactory.getLogger(ConfigSyncS2C.class).info(
                    "[Client] Received ConfigSyncS2C: enabled={}, globalMultiplier={}, {} class multipliers, {} target multipliers",
                    packet.enabled(), packet.globalMultiplier(),
                    packet.classMultipliers().size(), packet.targetMultipliers().size());
        });
    }
}
