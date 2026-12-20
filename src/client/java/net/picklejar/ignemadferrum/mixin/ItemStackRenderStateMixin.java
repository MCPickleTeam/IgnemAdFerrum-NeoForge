package net.picklejar.ignemadferrum.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.picklejar.ignemadferrum.client.smithing.HeatGlow;
import net.picklejar.ignemadferrum.client.smithing.PieceLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin implements HeatGlow, PieceLayers {
    @Shadow
    private int activeLayerCount;
    @Shadow
    private ItemStackRenderState.LayerRenderState[] layers;
    @Unique
    private boolean iaf$glowing;

    @Override
    public void iaf$quads(java.util.function.BiConsumer<PoseStack.Pose, BakedQuad> into) {
        for (int i = 0; i < activeLayerCount; i++) {
            PoseStack.Pose pose = new PoseStack.Pose();
            ((ItemLayerInvoker) layers[i]).iaf$applyTransform(pose);
            layers[i].prepareQuadList().forEach(quad -> into.accept(pose, quad));
        }
    }

    @Override
    public void iaf$glow(int colour) {
        iaf$glowing = true;
        for (int i = 0; i < activeLayerCount; i++) {
            IntList tints = layers[i].tintLayers();
            if (tints.isEmpty()) {
                tints.add(colour);
            } else {
                for (int t = 0; t < tints.size(); t++) {
                    tints.set(t, iaf$multiply(tints.getInt(t), colour));
                }
            }
        }
    }

    @Override
    public void iaf$grade(int colour, boolean foil, boolean bright) {
        for (int i = 0; i < activeLayerCount; i++) {
            if (colour != -1) {
                IntList tints = layers[i].tintLayers();
                if (tints.isEmpty()) {
                    tints.add(colour);
                } else {
                    for (int t = 0; t < tints.size(); t++) {
                        tints.set(t, iaf$multiply(tints.getInt(t), colour));
                    }
                }
            }
            if (foil) {
                layers[i].setFoilType(ItemStackRenderState.FoilType.STANDARD);
            }
        }
        iaf$glowing |= bright;
    }

    @Unique
    private static final Map<BakedQuad, BakedQuad[]> IAF$TINTED = new IdentityHashMap<>();

    @Override
    public void iaf$tint(int colour) {
        ((ItemStackRenderState) (Object) this).appendModelIdentityElement("iaf:doneness:" + colour);
        for (int i = 0; i < activeLayerCount; i++) {
            IntList tints = layers[i].tintLayers();
            for (int t = 0; t < tints.size(); t++) {
                tints.set(t, iaf$multiply(tints.getInt(t), colour));
            }
            int index = tints.size();
            tints.add(colour);
            List<BakedQuad> quads = layers[i].prepareQuadList();
            for (int q = 0; q < quads.size(); q++) {
                BakedQuad quad = quads.get(q);
                if (!quad.materialInfo().isTinted()) {
                    quads.set(q, iaf$tinted(quad, index));
                }
            }
        }
    }

    @Unique
    private static BakedQuad iaf$tinted(BakedQuad quad, int index) {
        if (index >= 8) {
            return quad;
        }
        if (IAF$TINTED.size() > 8192) {
            IAF$TINTED.clear();
        }
        BakedQuad[] byIndex = IAF$TINTED.computeIfAbsent(quad, q -> new BakedQuad[8]);
        if (byIndex[index] == null) {
            BakedQuad.MaterialInfo m = quad.materialInfo();
            byIndex[index] = new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
                    quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(),
                    new BakedQuad.MaterialInfo(m.sprite(), m.layer(), m.itemRenderType(), index, m.shade(), m.lightEmission(), m.ambientOcclusion()),
                    quad.bakedNormals(), quad.bakedColors());
        }
        return byIndex[index];
    }

    @Unique
    private static int iaf$multiply(int a, int b) {
        int r = (a >> 16 & 255) * (b >> 16 & 255) / 255;
        int g = (a >> 8 & 255) * (b >> 8 & 255) / 255;
        int bl = (a & 255) * (b & 255) / 255;
        return (a & 0xFF000000) | r << 16 | g << 8 | bl;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void iaf$clearGlow(CallbackInfo info) {
        iaf$glowing = false;
    }

    @ModifyVariable(method = "submit", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int iaf$glowLight(int lightCoords) {
        return iaf$glowing ? 0xF000F0 : lightCoords;
    }
}
