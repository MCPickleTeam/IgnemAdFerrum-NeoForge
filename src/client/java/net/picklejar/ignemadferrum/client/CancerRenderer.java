package net.picklejar.ignemadferrum.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.entity.Cancer;
import net.picklejar.ignemadferrum.entity.ModEntities;

/** the bog cancer, small and low, and the bolotnyk: the same body, bigger, in its own shell */
public final class CancerRenderer extends MobRenderer<Cancer, CancerRenderer.State, CancerModel> {
    public static final class State extends LivingEntityRenderState {
    }

    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "cancer"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/entity/cancer.png");
    private static final Identifier BOLOTNYK = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/entity/bolotnyk.png");
    private final Identifier texture;
    private final float size;

    public CancerRenderer(EntityRendererProvider.Context context, Identifier texture, float size) {
        super(context, new CancerModel(context.bakeLayer(LAYER)), 0.35F * size);
        this.texture = texture;
        this.size = size;
    }

    @Override
    protected void scale(State state, com.mojang.blaze3d.vertex.PoseStack poseStack) {
        poseStack.scale(size, size, size);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return texture;
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, CancerModel::createBodyLayer);
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CANCER.get(), context -> new CancerRenderer(context, TEXTURE, 1.0F));
        event.registerEntityRenderer(ModEntities.BOLOTNYK.get(), context -> new CancerRenderer(context, BOLOTNYK, 1.8F));
    }
}
