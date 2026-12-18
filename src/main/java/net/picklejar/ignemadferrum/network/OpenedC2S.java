package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.guide.Guide;

public record OpenedC2S(String what) implements CustomPacketPayload {
    public static final OpenedC2S MAP = new OpenedC2S("map_opened");
    public static final OpenedC2S BOOK = new OpenedC2S("book_opened");
    public static final OpenedC2S QUESTS = new OpenedC2S("quests_opened");
    private static final Set<String> KNOWN = Set.of(MAP.what, BOOK.what, QUESTS.what);
    public static final Type<OpenedC2S> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "opened"));
    public static final StreamCodec<ByteBuf, OpenedC2S> STREAM_CODEC =
            ByteBufCodecs.stringUtf8(32).map(OpenedC2S::new, OpenedC2S::what);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenedC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && KNOWN.contains(packet.what())) {
                Guide.did(player, packet.what());
            }
        });
    }
}
