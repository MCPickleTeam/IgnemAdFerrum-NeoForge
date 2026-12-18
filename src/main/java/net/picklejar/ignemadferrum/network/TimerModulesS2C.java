package net.picklejar.ignemadferrum.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record TimerModulesS2C(boolean breaking, boolean crafting) implements CustomPacketPayload {
    public static final Type<TimerModulesS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "timer_modules"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TimerModulesS2C> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, TimerModulesS2C::breaking, ByteBufCodecs.BOOL, TimerModulesS2C::crafting, TimerModulesS2C::new);
    public static volatile boolean breakingOn;
    public static volatile boolean craftingOn;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TimerModulesS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            breakingOn = packet.breaking();
            craftingOn = packet.crafting();
        });
    }
}
