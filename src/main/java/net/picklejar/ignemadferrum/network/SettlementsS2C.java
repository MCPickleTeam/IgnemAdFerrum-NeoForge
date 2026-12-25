package net.picklejar.ignemadferrum.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.KnownSettlements;

public record SettlementsS2C(boolean survey, boolean reset, List<KnownSettlements.Place> places,
                             List<KnownSettlements.Road> roads) implements CustomPacketPayload {
    public static final Type<SettlementsS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "settlements"));

    private static final StreamCodec<RegistryFriendlyByteBuf, KnownSettlements.Place> PLACE = StreamCodec.composite(
            Identifier.STREAM_CODEC, KnownSettlements.Place::id,
            ByteBufCodecs.INT, KnownSettlements.Place::x,
            ByteBufCodecs.INT, KnownSettlements.Place::z,
            ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC), KnownSettlements.Place::name,
            KnownSettlements.Place::new);
    private static final StreamCodec<RegistryFriendlyByteBuf, KnownSettlements.Road> ROAD = StreamCodec.of(
            (buf, road) -> buf.writeVarIntArray(road.line()), buf -> new KnownSettlements.Road(buf.readVarIntArray()));

    public static final StreamCodec<RegistryFriendlyByteBuf, SettlementsS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SettlementsS2C::survey,
            ByteBufCodecs.BOOL, SettlementsS2C::reset,
            ByteBufCodecs.collection(ArrayList::new, PLACE), packet -> new ArrayList<>(packet.places()),
            ByteBufCodecs.collection(ArrayList::new, ROAD), packet -> new ArrayList<>(packet.roads()),
            SettlementsS2C::new);

    public static volatile Consumer<SettlementsS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SettlementsS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<SettlementsS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
