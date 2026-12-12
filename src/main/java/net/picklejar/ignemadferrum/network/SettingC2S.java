package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.equipment.Carrying;
import net.picklejar.ignemadferrum.settings.Features;

/**
 * Client → server: a server setting changed from the mod's settings screen (gameplay: the inventory, the systems on
 * or off; the interaction timing). Only the owner of the world or an operator may: it changes the game for everyone,
 * is saved in the server's settings and sent to every player.
 * Keys: "inventory" (hard, standard, casual), "feature.<key>" (true, false), "timing.enabled", "timing.hold",
 * "timing.skip_creative" (true, false), "timing.multiplier" (a number).
 */
public record SettingC2S(String key, String value) implements CustomPacketPayload {
    public static final Type<SettingC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "setting"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SettingC2S> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, SettingC2S::key, ByteBufCodecs.STRING_UTF8, SettingC2S::value, SettingC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // whether this player may change the server's settings: the world's owner, or an operator
    public static boolean allowed(ServerPlayer player) {
        var server = player.level().getServer();
        return server.isSingleplayerOwner(player.nameAndId()) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    // FIXME тільки оп або власник. треба ноди пермішенів шоб лакперми могли роздавати по ролях
    public static void handle(SettingC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) {
                return;
            }
            var server = player.level().getServer();
            String key = packet.key();
            String value = packet.value();
            if (key.equals("inventory")) {
                Carrying.preset = Carrying.Preset.of(value);
                IgnemAdFerrum.applyGameplayChange(server);
            } else if (key.startsWith("feature.")) {
                Features.Feature feature = Features.Feature.byKey(key.substring("feature.".length()));
                if (feature != null) {
                    Features.set(feature, Boolean.parseBoolean(value));
                    IgnemAdFerrum.applyGameplayChange(server);
                }
            } else if (key.startsWith("timing.") && ModConfigs.getTiming() != null) {
                var timing = ModConfigs.getTiming();
                switch (key) {
                    case "timing.enabled" -> timing.setEnabled(Boolean.parseBoolean(value));
                    case "timing.hold" -> timing.setHoldToUse(Boolean.parseBoolean(value));
                    case "timing.skip_creative" -> timing.setSkipInCreative(Boolean.parseBoolean(value));
                    case "timing.multiplier" -> timing.setGlobalMultiplier(Double.parseDouble(value));
                    default -> {
                        return;
                    }
                }
                IgnemAdFerrum.applyTimingChange(server);
            }
        });
    }
}
