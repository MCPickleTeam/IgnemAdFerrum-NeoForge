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


public record SettingC2S(String key, String value) implements CustomPacketPayload {
    public static final Type<SettingC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "setting"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SettingC2S> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, SettingC2S::key, ByteBufCodecs.STRING_UTF8, SettingC2S::value, SettingC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // whether this player may change the server's settings. mb the world's owner, or an operator
    public static boolean allowed(ServerPlayer player) {
        var server = player.level().getServer();
        return server.isSingleplayerOwner(player.nameAndId()) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static double number(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException exception) {
            return Double.NaN;
        }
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
                    case "timing.breaking" -> timing.setBreakingEnabled(Boolean.parseBoolean(value));
                    case "timing.crafting" -> timing.setCraftingEnabled(Boolean.parseBoolean(value));
                    case "timing.bare_hand" -> timing.setBreakingBareHandHurts(Boolean.parseBoolean(value));
                    case "timing.breaking_multiplier", "timing.crafting_multiplier" -> {
                        double multiplier = number(value);
                        if (!ModConfigs.validMultiplier(multiplier)) {
                            return;
                        }
                        if (key.equals("timing.breaking_multiplier")) {
                            timing.setBreakingMultiplier(multiplier);
                        } else {
                            timing.setCraftingMultiplier(multiplier);
                        }
                    }
                    case "timing.multiplier" -> {
                        double multiplier = number(value);
                        if (!ModConfigs.validMultiplier(multiplier)) {
                            return;
                        }
                        timing.setGlobalMultiplier(multiplier);
                    }
                    default -> {
                        return;
                    }
                }
                IgnemAdFerrum.applyTimingChange(server);
            }
        });
    }
}
