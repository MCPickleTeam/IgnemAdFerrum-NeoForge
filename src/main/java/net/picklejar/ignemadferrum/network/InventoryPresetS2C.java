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
import net.picklejar.ignemadferrum.equipment.TooHeavyTho;
import net.picklejar.ignemadferrum.fire.Hearths;
import net.picklejar.ignemadferrum.settings.Features;

public record InventoryPresetS2C(String preset, Map<String, Boolean> features, int hearthCapacity) implements CustomPacketPayload {
    public static final Type<InventoryPresetS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "inventory_preset"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InventoryPresetS2C> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, InventoryPresetS2C::preset,
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.BOOL), InventoryPresetS2C::features,
                    ByteBufCodecs.VAR_INT, InventoryPresetS2C::hearthCapacity,
                    InventoryPresetS2C::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(InventoryPresetS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            TooHeavyTho.preset = TooHeavyTho.Preset.of(packet.preset());
            Features.apply(packet.features());
            Hearths.capacity = packet.hearthCapacity();
        });
    }
}
