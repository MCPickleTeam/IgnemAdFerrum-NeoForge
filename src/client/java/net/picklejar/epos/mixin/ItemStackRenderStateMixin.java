package net.picklejar.epos.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import net.picklejar.epos.client.smithing.HeatGlow;
import net.picklejar.epos.client.smithing.PieceLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin implements HeatGlow, PieceLayers {
    @Shadow
    private int activeLayerCount;
    @Shadow
    private ItemStackRenderState.LayerRenderState[] layers;
    @Unique
    private int epos$glowing;

    @Override
    public int epos$count() {
        return activeLayerCount;
    }

    @Override
    public float epos$size() {
        return activeLayerCount == 0 ? 0 : Math.abs(((ItemLayerInvoker) layers[0]).epos$itemTransform().scale().x());
    }

    @Override
    public void epos$resize(float size, float depth) {
        if (size == 1 && depth == 1) {
            return;
        }
        for (int i = 0; i < activeLayerCount; i++) {
            ItemTransform old = ((ItemLayerInvoker) layers[i]).epos$itemTransform();
            layers[i].setItemTransform(new ItemTransform(old.rotation(), old.translation(),
                    new org.joml.Vector3f(old.scale()).mul(size, size, depth), old.rightRotation()));
        }
    }

    @Override
    public void epos$place(int from, ItemTransform transform, Matrix4fc at) {
        for (int i = from; i < activeLayerCount; i++) {
            layers[i].setItemTransform(transform);
            layers[i].setLocalTransform(new Matrix4f(at).mul(((ItemLayerInvoker) layers[i]).epos$localTransform()));
        }
    }

    @Override
    public void epos$quads(java.util.function.BiConsumer<PoseStack.Pose, BakedQuad> into) {
        for (int i = 0; i < activeLayerCount; i++) {
            PoseStack.Pose pose = new PoseStack.Pose();
            ((ItemLayerInvoker) layers[i]).epos$applyTransform(pose);
            layers[i].prepareQuadList().forEach(quad -> into.accept(pose, quad));
        }
    }

    @Override
    public void epos$only(java.util.function.Predicate<String> kept) {
        ((ItemStackRenderState) (Object) this).appendModelIdentityElement(kept);
        for (int i = 0; i < activeLayerCount; i++) {
            layers[i].prepareQuadList().removeIf(quad -> !kept.test(quad.materialInfo().sprite().contents().name().getPath()));
        }
    }

    @Override
    public void epos$glow(int colour) {
        epos$glowing = activeLayerCount;
        for (int i = 0; i < activeLayerCount; i++) {
            IntList tints = layers[i].tintLayers();
            if (tints.isEmpty()) {
                tints.add(colour);
            } else {
                for (int t = 0; t < tints.size(); t++) {
                    tints.set(t, epos$multiply(tints.getInt(t), colour));
                }
            }
        }
    }

    @Override
    public void epos$grade(int colour, boolean foil, boolean bright) {
        for (int i = 0; i < activeLayerCount; i++) {
            if (colour != -1) {
                IntList tints = layers[i].tintLayers();
                if (tints.isEmpty()) {
                    tints.add(colour);
                } else {
                    for (int t = 0; t < tints.size(); t++) {
                        tints.set(t, epos$multiply(tints.getInt(t), colour));
                    }
                }
            }
            if (foil) {
                layers[i].setFoilType(ItemStackRenderState.FoilType.STANDARD);
            }
        }
        epos$glowing = bright ? activeLayerCount : epos$glowing;
    }

    @Unique
    private static final Map<BakedQuad, BakedQuad[]> Epos$TINTED = new IdentityHashMap<>();

    @Override
    public void epos$tint(int colour) {
        ((ItemStackRenderState) (Object) this).appendModelIdentityElement("epos:doneness:" + colour);
        for (int i = 0; i < activeLayerCount; i++) {
            IntList tints = layers[i].tintLayers();
            for (int t = 0; t < tints.size(); t++) {
                tints.set(t, epos$multiply(tints.getInt(t), colour));
            }
            int index = tints.size();
            tints.add(colour);
            List<BakedQuad> quads = layers[i].prepareQuadList();
            for (int q = 0; q < quads.size(); q++) {
                BakedQuad quad = quads.get(q);
                if (!quad.materialInfo().isTinted()) {
                    quads.set(q, epos$tinted(quad, index));
                }
            }
        }
    }

    @Unique
    private static BakedQuad epos$tinted(BakedQuad quad, int index) {
        if (index >= 8) {
            return quad;
        }
        if (Epos$TINTED.size() > 8192) {
            Epos$TINTED.clear();
        }
        BakedQuad[] byIndex = Epos$TINTED.computeIfAbsent(quad, q -> new BakedQuad[8]);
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
    private static int epos$multiply(int a, int b) {
        int r = (a >> 16 & 255) * (b >> 16 & 255) / 255;
        int g = (a >> 8 & 255) * (b >> 8 & 255) / 255;
        int bl = (a & 255) * (b & 255) / 255;
        return (a & 0xFF000000) | r << 16 | g << 8 | bl;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void epos$clearGlow(CallbackInfo info) {
        epos$glowing = 0;
    }

    @WrapOperation(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void epos$glowLight(ItemStackRenderState.LayerRenderState layer, PoseStack pose, SubmitNodeCollector collector, int light, int overlay,
            int outline, Operation<Void> submit) {
        boolean bright = false;
        for (int i = 0; i < epos$glowing; i++) {
            bright |= layers[i] == layer;
        }
        submit.call(layer, pose, collector, bright ? 0xF000F0 : light, overlay, outline);
    }
}
