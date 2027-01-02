package net.picklejar.epos.network;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.epos.Epos;

public record CarriedS2C(int entityId, List<ItemStack> items) implements CustomPacketPayload {
    public static final Type<CarriedS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Epos.MODID, "carried"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CarriedS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CarriedS2C::entityId,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), CarriedS2C::items,
            CarriedS2C::new);

    public static volatile Consumer<CarriedS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CarriedS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<CarriedS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
