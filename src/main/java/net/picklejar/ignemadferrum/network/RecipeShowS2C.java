package net.picklejar.ignemadferrum.network;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record RecipeShowS2C(List<Shown> recipes) implements CustomPacketPayload {
    public record Shown(Identifier id, RecipeDisplay display) {
        static final StreamCodec<RegistryFriendlyByteBuf, Shown> STREAM_CODEC =
                StreamCodec.composite(Identifier.STREAM_CODEC, Shown::id, RecipeDisplay.STREAM_CODEC, Shown::display, Shown::new);
    }

    public static final Type<RecipeShowS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "recipe_show"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RecipeShowS2C> STREAM_CODEC =
            StreamCodec.composite(Shown.STREAM_CODEC.apply(ByteBufCodecs.list()), RecipeShowS2C::recipes, RecipeShowS2C::new);
    public static volatile Consumer<RecipeShowS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RecipeShowS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (clientHandler != null) {
                clientHandler.accept(packet);
            }
        });
    }
}
