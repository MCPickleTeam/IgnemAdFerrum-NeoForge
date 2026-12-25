package net.picklejar.ignemadferrum.client.banner;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.object.banner.BannerFlagModel;
import net.minecraft.client.model.object.banner.BannerModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.blockentity.state.BannerRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.special.BannerSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.furniture.LongBannerBlock;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public final class IafBannerRenderer extends BannerRenderer {
    private static final long PERIOD_MS = 5000;
    private static final ModelLayerLocation STANDING_FORKED = layer("standing_forked");
    private static final ModelLayerLocation WALL_FORKED = layer("wall_forked");
    private static final ModelLayerLocation LONG_CLOTH = layer("long_cloth");
    private static final ModelLayerLocation LONG_FORKED = layer("long_forked");
    private static final ModelLayerLocation LONG_POLE = layer("long_pole");
    private static final TagKey<BannerPattern> FACTION = TagKey.create(Registries.BANNER_PATTERN,
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "faction"));

    private record Models(BannerModel pole, Model<Float> plain, Model<Float> forked) {
        private Model<Float> cloth(BannerPatternLayers patterns) {
            return patterns.layers().stream().anyMatch(layer -> layer.pattern().is(FACTION)) ? forked : plain;
        }
    }

    private final SpriteGetter sprites;
    private final Models standing;
    private final Models wall;
    private final Models tall;
    private final boolean longer;

    private IafBannerRenderer(EntityModelSet models, SpriteGetter sprites, boolean longer) {
        super(models, sprites);
        this.sprites = sprites;
        this.longer = longer;
        standing = new Models(new BannerModel(models.bakeLayer(ModelLayers.STANDING_BANNER)),
                new BannerFlagModel(models.bakeLayer(ModelLayers.STANDING_BANNER_FLAG)), new BannerCloth(models.bakeLayer(STANDING_FORKED)));
        wall = new Models(new BannerModel(models.bakeLayer(ModelLayers.WALL_BANNER)),
                new BannerFlagModel(models.bakeLayer(ModelLayers.WALL_BANNER_FLAG)), new BannerCloth(models.bakeLayer(WALL_FORKED)));
        tall = new Models(new BannerModel(models.bakeLayer(LONG_POLE)),
                new BannerCloth(models.bakeLayer(LONG_CLOTH)), new BannerCloth(models.bakeLayer(LONG_FORKED)));
    }

    private static ModelLayerLocation layer(String part) {
        return new ModelLayerLocation(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "banner"), part);
    }

    public static void register(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(STANDING_FORKED, () -> BannerCloth.layer(BannerCloth.STANDING_TOP, 0.0F, true));
            event.registerLayerDefinition(WALL_FORKED, () -> BannerCloth.layer(BannerCloth.WALL_TOP, BannerCloth.WALL_DEPTH, true));
            event.registerLayerDefinition(LONG_CLOTH, () -> BannerCloth.layer(BannerCloth.TOP, 0.0F, false));
            event.registerLayerDefinition(LONG_FORKED, () -> BannerCloth.layer(BannerCloth.TOP, 0.0F, true));
            event.registerLayerDefinition(LONG_POLE, IafBannerRenderer::pole);
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(BlockEntityType.BANNER,
                context -> new IafBannerRenderer(context.entityModelSet(), context.sprites(), false)));
        bus.addListener((RegisterSpecialModelRendererEvent event) -> event.register(
                Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "banner"), Held.CODEC));
    }

    private static LayerDefinition pole() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        float top = BannerCloth.TOP;
        CubeListBuilder bar = CubeListBuilder.create().texOffs(0, 42).addBox(-10.0F, top, -0.75F, 20.0F, 1.5F, 1.5F);
        for (int side = -1; side <= 1; side += 2) {
            bar.texOffs(0, 42).addBox(side * 10.75F - 1.25F, top - 0.5F, -1.25F, 2.5F, 2.5F, 2.5F);
        }
        root.addOrReplaceChild("bar", bar, PartPose.ZERO);
        root.addOrReplaceChild("pole", CubeListBuilder.create().texOffs(44, 4).addBox(-1.0F, -36.0F, -1.0F, 2.0F, 36.0F, 2.0F)
                .texOffs(44, 0).addBox(-1.0F, top - 3.0F, -1.0F, 2.0F, -33.0F - top, 2.0F)
                .texOffs(0, 42).addBox(-1.5F, top - 5.0F, -1.5F, 3.0F, 2.0F, 3.0F)
                .texOffs(0, 42).addBox(-1.0F, top - 7.0F, -1.0F, 2.0F, 2.0F, 2.0F)
                .texOffs(0, 42).addBox(-0.5F, top - 9.0F, -0.5F, 1.0F, 2.0F, 1.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static final class State extends BannerRenderState {
        private boolean longer;
    }

    private Models models(BannerBlock.AttachmentType type, boolean longer) {
        return longer ? tall : type == BannerBlock.AttachmentType.WALL ? wall : standing;
    }

    @Override
    public BannerRenderState createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BannerBlockEntity banner, BannerRenderState state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay cracks) {
        super.extractRenderState(banner, state, partialTicks, camera, cracks);
        ((State) state).longer = banner.getBlockState().getBlock() instanceof LongBannerBlock;
    }

    @Override
    public void submit(BannerRenderState state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
        poses.pushPose();
        poses.mulPose(state.transformation);
        draw(poses, nodes, state.lightCoords, OverlayTexture.NO_OVERLAY, models(state.attachmentType, ((State) state).longer), state.phase, state.baseColor,
                state.patterns, state.breakProgress, 0);
        poses.popPose();
    }

    @Override
    public void submitSpecial(BannerBlock.AttachmentType type, PoseStack poses, SubmitNodeCollector nodes, int light, int overlay,
                              DyeColor color, BannerPatternLayers patterns, int outline) {
        draw(poses, nodes, light, overlay, models(type, longer),
                longer ? Util.getMillis() % PERIOD_MS / (float) PERIOD_MS : 0.0F, color, patterns, null, outline);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        if (!longer) {
            super.getExtents(output);
            return;
        }
        PoseStack poses = new PoseStack();
        tall.pole().root().getExtentsForGui(poses, output);
        tall.plain().setupAnim(0.0F);
        tall.plain().root().getExtentsForGui(poses, output);
    }

    @Override
    public AABB getRenderBoundingBox(BannerBlockEntity banner) {
        AABB box = super.getRenderBoundingBox(banner);
        return banner.getBlockState().getBlock() instanceof LongBannerBlock ? box.expandTowards(0, 2, 0) : box;
    }

    private void draw(PoseStack poses, SubmitNodeCollector nodes, int light, int overlay, Models models, float phase, DyeColor color,
                      BannerPatternLayers patterns, ModelFeatureRenderer.@Nullable CrumblingOverlay cracks, int outline) {
        Model<Float> cloth = models.cloth(patterns);
        nodes.submitModel(models.pole(), Unit.INSTANCE, poses, light, overlay, -1, Sheets.BANNER_BASE, sprites, outline, cracks);
        nodes.submitModel(cloth, phase, poses, light, overlay, -1, Sheets.BANNER_BASE, sprites, outline, cracks);
        submitPatterns(sprites, poses, nodes, light, overlay, cloth, phase, true, color, patterns, cracks);
    }

    private record Held(DyeColor color, BannerBlock.AttachmentType attachment, boolean longer) implements SpecialModelRenderer.Unbaked<BannerPatternLayers> {
        private static final MapCodec<Held> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                DyeColor.CODEC.fieldOf("color").forGetter(Held::color),
                BannerBlock.AttachmentType.CODEC.optionalFieldOf("attachment", BannerBlock.AttachmentType.GROUND).forGetter(Held::attachment),
                Codec.BOOL.optionalFieldOf("long", false).forGetter(Held::longer)
        ).apply(instance, Held::new));

        @Override
        public MapCodec<Held> type() {
            return CODEC;
        }

        @Override
        public SpecialModelRenderer<BannerPatternLayers> bake(SpecialModelRenderer.BakingContext context) {
            return new BannerSpecialRenderer(color, new IafBannerRenderer(context.entityModelSet(), context.sprites(), longer), attachment);
        }
    }
}
