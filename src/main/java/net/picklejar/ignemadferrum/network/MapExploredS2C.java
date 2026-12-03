package net.picklejar.ignemadferrum.network;

import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * Server → Client: map cells the player has uncovered, the packs charted from map scrolls and the
 * territories (packs) set foot in
 * ({@code reset}: all of them, replacing what the client had; otherwise only the new ones).
 * The client sets {@link #clientHandler} to receive them.
 */
public record MapExploredS2C(boolean reset, int[] cells, String[] charted, String[] discovered) implements CustomPacketPayload {

    public static final Type<MapExploredS2C> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "map_explored"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MapExploredS2C> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeBoolean(packet.reset());
                buf.writeVarInt(packet.cells().length);
                for (int cell : packet.cells()) {
                    buf.writeInt(cell);
                }
                buf.writeVarInt(packet.charted().length);
                for (String pack : packet.charted()) {
                    buf.writeUtf(pack);
                }
                buf.writeVarInt(packet.discovered().length);
                for (String pack : packet.discovered()) {
                    buf.writeUtf(pack);
                }
            },
            buf -> {
                boolean reset = buf.readBoolean();
                int[] cells = new int[buf.readVarInt()];
                for (int i = 0; i < cells.length; i++) {
                    cells[i] = buf.readInt();
                }
                String[] charted = new String[buf.readVarInt()];
                for (int i = 0; i < charted.length; i++) {
                    charted[i] = buf.readUtf();
                }
                String[] discovered = new String[buf.readVarInt()];
                for (int i = 0; i < discovered.length; i++) {
                    discovered[i] = buf.readUtf();
                }
                return new MapExploredS2C(reset, cells, charted, discovered);
            });

    public static volatile Consumer<MapExploredS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MapExploredS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Consumer<MapExploredS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
