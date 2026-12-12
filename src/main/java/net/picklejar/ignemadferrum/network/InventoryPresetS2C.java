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
import net.picklejar.ignemadferrum.equipment.Carrying;
import net.picklejar.ignemadferrum.settings.Features;

/** Server → client: the server's gameplay settings: how much a body carries (Carrying.Preset) and which systems are on. */
public record InventoryPresetS2C(String preset, Map<String, Boolean> features) implements CustomPacketPayload {
    public static final Type<InventoryPresetS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "inventory_preset"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InventoryPresetS2C> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, InventoryPresetS2C::preset,
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.BOOL), InventoryPresetS2C::features,
                    InventoryPresetS2C::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(InventoryPresetS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Carrying.preset = Carrying.Preset.of(packet.preset());
            Features.apply(packet.features());
        });
    }
}
