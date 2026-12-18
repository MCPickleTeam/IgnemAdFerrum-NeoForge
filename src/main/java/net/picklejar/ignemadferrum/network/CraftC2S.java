package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.timing.crafting.TimedCrafting;

public record CraftC2S(int container, int slot, boolean quick, boolean start) implements CustomPacketPayload {
    public static final Type<CraftC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "craft"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftC2S> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftC2S::container, ByteBufCodecs.VAR_INT, CraftC2S::slot,
            ByteBufCodecs.BOOL, CraftC2S::quick, ByteBufCodecs.BOOL, CraftC2S::start, CraftC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                if (packet.start()) {
                    TimedCrafting.start(player, packet.container(), packet.slot(), packet.quick());
                } else {
                    TimedCrafting.stop(player);
                }
            }
        });
    }
}
