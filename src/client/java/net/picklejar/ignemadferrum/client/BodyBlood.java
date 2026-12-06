package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.client.anim.EntityIdHolder;
import net.picklejar.ignemadferrum.combat.WeaponBlood;

/**
 * Blood on bodies, after Kingdom Come Combat's bloodied textures (MIT): each wounding blow a body takes leaves more
 * blood on it (a mask of blotches and runs laid over its skin, under what it wears), which dries off over a couple of
 * minutes and washes off in water. For players and the foes with a human skin (zombies, piglins); things that do
 * not bleed stay clean.
 */
public final class BodyBlood {
    private static final Identifier MASK = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/entity/body_blood.png");
    private static final float PER_WOUND = 0.22F;
    private static final float DRY_PER_TICK = 1.0F / 2400;
    private static final Map<Integer, Float> BLOOD = new HashMap<>();

    private BodyBlood() {
    }

    /** A wounding blow landed on this body. */
    public static void wounded(int entityId) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(entityId);
        if (entity == null || entity.getType().builtInRegistryHolder().is(WeaponBlood.BLOODLESS)) {
            return;
        }
        BLOOD.merge(entityId, PER_WOUND, (a, b) -> Math.min(1.0F, a + b));
    }

    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            BLOOD.clear();
            return;
        }
        BLOOD.replaceAll((id, value) -> {
            Entity entity = level.getEntity(id);
            if (entity == null || !entity.isAlive() && entity.isRemoved()) {
                return 0F;
            }
            return value - (entity.isInWater() ? 0.02F : DRY_PER_TICK);
        });
        BLOOD.values().removeIf(value -> value <= 0);
    }

    public static float of(int entityId) {
        return BLOOD.getOrDefault(entityId, 0F);
    }

    public static void clear() {
        BLOOD.clear();
    }

    /** The layer drawing the blood over a humanoid body. */
    public static final class Layer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
        public Layer(RenderLayerParent<S, M> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (state.isInvisible || !(state instanceof EntityIdHolder holder)) {
                return;
            }
            float blood = of(holder.iaf$entityId());
            if (blood <= 0) {
                return;
            }
            int alpha = (int) (Math.min(1.0F, 0.3F + blood) * 255);
            collector.order(1).submitModel(getParentModel(), state, poseStack, RenderTypes.entityTranslucent(MASK), light,
                    OverlayTexture.NO_OVERLAY, alpha << 24 | 0xFFFFFF, null, state.outlineColor, null);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                ((LivingEntityRenderer) renderer).addLayer(new Layer((RenderLayerParent) renderer));
            }
        }
        for (String id : new String[]{"zombie", "husk", "drowned", "piglin", "piglin_brute", "zombified_piglin"}) {
            EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(id));
            if (event.getRenderer(type) instanceof LivingEntityRenderer renderer
                    && renderer.getModel() instanceof HumanoidModel) {
                renderer.addLayer(new Layer((RenderLayerParent) renderer));
            }
        }
    }
}
