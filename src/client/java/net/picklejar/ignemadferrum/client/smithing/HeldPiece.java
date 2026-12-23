package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.Smithing;
import net.picklejar.ignemadferrum.smithing.TongsItem;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public record HeldPiece(ItemTransforms transforms, Matrix4fc jaws) implements ItemModel {
    public static void register(RegisterItemModelsEvent event) {
        event.register(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "held_piece"), Unbaked.MAP_CODEC);
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext context,
            @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        ItemStack held = TongsItem.held(item);
        output.appendModelIdentityElement(this);
        if (held.isEmpty()) {
            return;
        }
        resolver.appendItemLayers(output, held, ItemDisplayContext.NONE, level, owner, seed);
        ((PieceLayers) output).iaf$place(transforms.getTransform(context), jaws);
        if (held.has(Smithing.HEAT.get())) {
            output.setAnimated();
        }
    }

    public record Unbaked(Identifier base, Vector3fc at, float size) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("base").forGetter(Unbaked::base),
                ExtraCodecs.VECTOR3F.fieldOf("at").forGetter(Unbaked::at),
                ExtraCodecs.POSITIVE_FLOAT.fieldOf("size").forGetter(Unbaked::size)).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            resolver.markDependency(base);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            return new HeldPiece(context.blockModelBaker().getModel(base).getTopTransforms(),
                    new Matrix4f(transformation).translate(at).scale(size).translate(-0.5F, -0.5F, -0.5F));
        }
    }
}
