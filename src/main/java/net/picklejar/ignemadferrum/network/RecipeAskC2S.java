package net.picklejar.ignemadferrum.network;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record RecipeAskC2S(List<Identifier> ids) implements CustomPacketPayload {
    private static final int MOST = 64;
    public static final Type<RecipeAskC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "recipe_ask"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RecipeAskC2S> STREAM_CODEC =
            StreamCodec.composite(Identifier.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), RecipeAskC2S::ids, RecipeAskC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RecipeAskC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            var recipes = player.level().getServer().getRecipeManager();
            List<RecipeShowS2C.Shown> shown = new ArrayList<>();
            for (Identifier id : packet.ids()) {
                recipes.byKey(ResourceKey.create(Registries.RECIPE, id)).ifPresent(holder -> {
                    var displays = holder.value().display();
                    if (!displays.isEmpty()) {
                        shown.add(new RecipeShowS2C.Shown(id, displays.getFirst()));
                    }
                });
            }
            PacketDistributor.sendToPlayer(player, new RecipeShowS2C(shown));
        });
    }
}
