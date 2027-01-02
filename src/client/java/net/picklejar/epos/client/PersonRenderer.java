package net.picklejar.epos.client;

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
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Downed;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.entity.ModEntities;

public final class PersonRenderer extends HumanoidMobRenderer<Person, PersonRenderer.State, HumanoidModel<PersonRenderer.State>> {
    public static final class State extends HumanoidRenderState {
        public Identifier face = TEXTURE;
    }

    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(Epos.MODID, "bandit"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/entity/bandit.png");

    public PersonRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(LAYER)), 0.5F);
        addLayer(new BodyBlood.Layer<>(this));
        addLayer(new WornLayer<>(this));
        addLayer(new CarriedLayer<>(this));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Person bandit, State state, float partialTick) {
        super.extractRenderState(bandit, state, partialTick);
        state.face = bandit.face();
        if (bandit.deathTime > 0 && Downed.is(bandit)) {
            state.pose = Pose.SLEEPING;
            state.deathTime = 0;
        }
    }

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
        event.registerEntityRenderer(ModEntities.PERSON.get(), PersonRenderer::new);
    }
}
