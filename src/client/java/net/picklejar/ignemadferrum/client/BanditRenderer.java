package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.entity.Bandit;
import net.picklejar.ignemadferrum.entity.ModEntities;

/** The bandit: a player-shaped body in his own skin (one of the faces of his recipe), wearing his clothes and armour as players do, bloodied as they are. */
public final class BanditRenderer extends HumanoidMobRenderer<Bandit, BanditRenderer.State, HumanoidModel<BanditRenderer.State>> {
    // what is drawn of a bandit: a human body, and the face (skin) he was rolled with
    public static final class State extends HumanoidRenderState {
        public Identifier face = TEXTURE;
    }

    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bandit"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/entity/bandit.png");

    public BanditRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(LAYER)), 0.5F);
        addLayer(new BodyBlood.Layer<>(this));
        addLayer(new WornLayer<>(this));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Bandit bandit, State state, float partialTick) {
        super.extractRenderState(bandit, state, partialTick);
        state.face = bandit.face();
    }

    // drawn at a player's size (the player model is shrunk so; his own height comes on top, from his scale)
    @Override
    protected void scale(State state, PoseStack poseStack) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return state.face;
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, () -> LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64));
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BANDIT.get(), BanditRenderer::new);
    }
}
