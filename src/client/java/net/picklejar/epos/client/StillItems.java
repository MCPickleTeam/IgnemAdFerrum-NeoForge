package net.picklejar.epos.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.smithing.PieceLayers;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class StillItems {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.ITEM_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Epos.MODID, "pipeline/still_item"))
            .withVertexShader(Identifier.fromNamespaceAndPath(Epos.MODID, "core/still_item"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F).build();
    private static final long RECHECK_MS = 1000;
    private static final long UNSEEN_MS = 60000;
    private static final long SWEEP_MS = 5000;
    private static final int RELIGHTS_PER_FRAME = 4;
    private static final int ROOM = 1 << 16;

    private static final Map<BlockEntity, StillItems> ALL = new IdentityHashMap<>();
    private static final List<Shown> SHOWN = new ArrayList<>();
    private static long swept;
    private static int relit;

    public interface Placed {
        ItemStack stack();

        int seed();

        float drop();

        default float around() {
            return 0;
        }

        boolean falling();

        void at(PoseStack pose, ItemStackRenderState item, float drop, Runnable each);
    }

    private record Mesh(GpuBuffer vertices, int indices) {
    }

    private record Shown(StillItems still, Vector3f offset) {
    }

    private final Map<Identifier, Mesh> meshes = new HashMap<>();
    private List<? extends Placed> placed = List.of();
    private ItemStackRenderState[] items = new ItemStackRenderState[0];
    private boolean[] loose = new boolean[0];
    private boolean[] falling = new boolean[0];
    private long signature;
    private long looks;
    private int light = -1;
    private long checked;
    private long seen;

    private StillItems() {
    }

    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        forget();
    }

    static void forgetAll() {
        RenderSystem.assertOnRenderThread();
        forget();
    }

    private static void forget() {
        ALL.values().forEach(StillItems::close);
        ALL.clear();
        SHOWN.clear();
    }

    public static long sign(long signature, ItemStack stack) {
        return (signature * 31 + System.identityHashCode(stack)) * 31 + stack.getCount();
    }

    public static StillItems of(BlockEntity entity, long signature, int light, ItemModelResolver resolver,
            Supplier<List<? extends Placed>> layout) {
        StillItems still = ALL.computeIfAbsent(entity, key -> new StillItems());
        still.refresh(entity, signature, light, resolver, layout);
        return still;
    }

    private void refresh(BlockEntity entity, long signature, int light, ItemModelResolver resolver,
            Supplier<List<? extends Placed>> layout) {
        long now = System.currentTimeMillis();
        boolean fresh = seen == 0;
        seen = now;
        boolean rebuild = false;
        if (fresh || signature != this.signature) {
            this.signature = signature;
            placed = layout.get();
            falling = new boolean[placed.size()];
            resolve(entity, resolver);
            checked = now - (System.identityHashCode(entity) & 511);
            rebuild = true;
        } else if (now - checked > RECHECK_MS) {
            checked = now;
            long before = looks;
            resolve(entity, resolver);
            rebuild = before != looks;
        }
        for (int i = 0; i < placed.size(); i++) {
            boolean falls = placed.get(i).falling();
            rebuild |= falls != falling[i];
            falling[i] = falls;
        }
        if (!rebuild && light != this.light && relit < RELIGHTS_PER_FRAME) {
            relit++;
            rebuild = true;
        }
        if (rebuild) {
            this.light = light;
            build();
        }
    }

    private void resolve(BlockEntity entity, ItemModelResolver resolver) {
        items = new ItemStackRenderState[placed.size()];
        loose = new boolean[items.length];
        looks = items.length;
        for (int i = 0; i < items.length; i++) {
            ItemStackRenderState item = new ItemStackRenderState();
            resolver.updateForTopItem(item, placed.get(i).stack(), ItemDisplayContext.FIXED, entity.getLevel(), null, placed.get(i).seed());
            HandSize.fit(item, placed.get(i).stack(), entity.getLevel(), placed.get(i).around(), true);
            items[i] = item;
            SubmitNodeStorage caught = new SubmitNodeStorage();
            item.submit(new PoseStack(), caught, 0, OverlayTexture.NO_OVERLAY, 0);
            List<SubmitNodeStorage.ItemSubmit> layers = caught.order(0).getItemSubmits();
            loose[i] = layers.size() != ((PieceLayers) item).epos$count();
            for (SubmitNodeStorage.ItemSubmit layer : layers) {
                loose[i] |= layer.foilType() != ItemStackRenderState.FoilType.NONE;
                looks = (looks * 31 + Arrays.hashCode(layer.tintLayers())) * 31 + layer.lightCoords();
                for (BakedQuad quad : layer.quads()) {
                    loose[i] |= quad.materialInfo().itemRenderType().hasBlending();
                    looks = looks * 31 + System.identityHashCode(quad);
                }
            }
            looks = looks * 31 + (loose[i] ? 1 : 0);
        }
    }

    private void build() {
        close();
        SubmitNodeStorage caught = new SubmitNodeStorage();
        PoseStack pose = new PoseStack();
        for (int i = 0; i < items.length; i++) {
            if (!loose[i] && !falling[i]) {
                ItemStackRenderState item = items[i];
                placed.get(i).at(pose, item, 0, () -> item.submit(pose, caught, light, OverlayTexture.NO_OVERLAY, 0));
            }
        }
        Map<Identifier, ByteBufferBuilder> memory = new HashMap<>();
        Map<Identifier, BufferBuilder> builders = new HashMap<>();
        QuadInstance look = new QuadInstance();
        try {
            for (SubmitNodeStorage.ItemSubmit layer : caught.order(0).getItemSubmits()) {
                look.setLightCoords(layer.lightCoords());
                look.setOverlayCoords(layer.overlayCoords());
                int[] tints = layer.tintLayers();
                for (BakedQuad quad : layer.quads()) {
                    int tint = quad.materialInfo().tintIndex();
                    look.setColor(tint >= 0 && tint < tints.length ? tints[tint] : -1);
                    builders.computeIfAbsent(quad.materialInfo().sprite().atlasLocation(), atlas -> new BufferBuilder(
                            memory.computeIfAbsent(atlas, key -> new ByteBufferBuilder(ROOM)), VertexFormat.Mode.QUADS,
                            PIPELINE.getVertexFormat())).putBakedQuad(layer.pose(), quad, look);
                }
            }
            builders.forEach((atlas, builder) -> {
                try (MeshData mesh = builder.build()) {
                    if (mesh != null) {
                        meshes.put(atlas, new Mesh(RenderSystem.getDevice().createBuffer(() -> "Epos still items",
                                GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()), mesh.drawState().indexCount()));
                    }
                }
            });
        } finally {
            memory.values().forEach(ByteBufferBuilder::close);
        }
    }

    private void close() {
        meshes.values().forEach(mesh -> mesh.vertices().close());
        meshes.clear();
    }

    public void submit(PoseStack pose, SubmitNodeCollector collector, int light) {
        if (!meshes.isEmpty()) {
            SHOWN.add(new Shown(this, pose.last().pose().getTranslation(new Vector3f())));
        }
        for (int i = 0; i < items.length; i++) {
            if (loose[i] || falling[i]) {
                ItemStackRenderState item = items[i];
                placed.get(i).at(pose, item, placed.get(i).drop(),
                        () -> item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0));
            }
        }
    }

    public static void beforeFeatures(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        SHOWN.clear();
        relit = 0;
        long now = System.currentTimeMillis();
        if (now - swept > SWEEP_MS) {
            swept = now;
            ALL.entrySet().removeIf(entry -> {
                boolean gone = entry.getKey().isRemoved() || now - entry.getValue().seen > UNSEEN_MS;
                if (gone) {
                    entry.getValue().close();
                }
                return gone;
            });
        }
    }

    public static void afterFeatures(RenderLevelStageEvent.AfterOpaqueFeatures event) {
        if (SHOWN.isEmpty()) {
            return;
        }
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix());
        Vector4f white = new Vector4f(1, 1, 1, 1);
        Matrix4f plain = new Matrix4f();
        Map<Identifier, List<Mesh>> meshes = new HashMap<>();
        Map<Identifier, List<GpuBufferSlice>> places = new HashMap<>();
        int most = 0;
        for (Shown shown : SHOWN) {
            GpuBufferSlice place = RenderSystem.getDynamicUniforms().writeTransform(view, white, shown.offset(), plain);
            for (Map.Entry<Identifier, Mesh> mesh : shown.still().meshes.entrySet()) {
                meshes.computeIfAbsent(mesh.getKey(), key -> new ArrayList<>()).add(mesh.getValue());
                places.computeIfAbsent(mesh.getKey(), key -> new ArrayList<>()).add(place);
                most = Math.max(most, mesh.getValue().indices());
            }
        }
        SHOWN.clear();
        if (meshes.isEmpty()) {
            return;
        }
        RenderSystem.AutoStorageIndexBuffer order = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indices = order.getBuffer(most);
        Minecraft mc = Minecraft.getInstance();
        RenderTarget target = mc.getMainRenderTarget();
        var colour = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        var depth = RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Epos still items",
                colour, OptionalInt.empty(), depth, OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Sampler2", mc.gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.setIndexBuffer(indices, order.type());
            meshes.forEach((atlas, parts) -> {
                var texture = mc.getTextureManager().getTexture(atlas);
                pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
                for (int i = 0; i < parts.size(); i++) {
                    pass.setUniform("DynamicTransforms", places.get(atlas).get(i));
                    pass.setVertexBuffer(0, parts.get(i).vertices());
                    pass.drawIndexed(0, 0, parts.get(i).indices(), 1);
                }
            });
        }
    }
}
