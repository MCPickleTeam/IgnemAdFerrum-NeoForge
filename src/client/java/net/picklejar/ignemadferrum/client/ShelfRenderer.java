package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.furniture.ShelfBlock;
import net.picklejar.ignemadferrum.furniture.ShelfBlockEntity;
import org.jspecify.annotations.Nullable;

public final class ShelfRenderer implements BlockEntityRenderer<ShelfBlockEntity, ShelfRenderer.State> {
    private static final float SIZE = 0.5F;
    private static final double[][] JITTER = {{0, 0}, {0.03, -0.02}, {-0.025, 0.025}, {0.02, 0.03}, {-0.03, -0.02}, {0.025, 0.01}};

    private final ItemModelResolver resolver;

    public ShelfRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    record Layer(ItemStackRenderState item, int pieces, float height, boolean upright, boolean full, boolean bulky) {
    }

    public static final class State extends BlockEntityRenderState {
        final List<List<Layer>> cells = new ArrayList<>();
        final List<Float> drops = new ArrayList<>();
        Direction facing = Direction.NORTH;
        int seed;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    static int mix(int h) {
        h ^= h >>> 16;
        h *= 0x7feb352d;
        h ^= h >>> 15;
        h *= 0x846ca68b;
        return h ^ h >>> 16;
    }

    static float drop(long placedAt) {
        float t = (System.currentTimeMillis() - placedAt) / 1000F;
        if (placedAt == 0 || t > 0.7F) {
            return 0;
        }
        return 0.2F * (float) Math.exp(-7 * t) * Math.abs((float) Math.cos(t * 11));
    }

    @Override
    public void extractRenderState(ShelfBlockEntity shelf, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(shelf, state, partialTicks, camera, breakProgress);
        state.cells.clear();
        state.drops.clear();
        state.facing = shelf.getBlockState().getValue(ShelfBlock.FACING);
        state.seed = (int) shelf.getBlockPos().asLong();
        for (int i = 0; i < ShelfBlockEntity.CELLS; i++) {
            List<Layer> layers = new ArrayList<>();
            int n = 0;
            for (ItemStack stack : shelf.cell(i)) {
                ItemStackRenderState item = new ItemStackRenderState();
                resolver.updateForTopItem(item, stack, ItemDisplayContext.FIXED, shelf.getLevel(), null, state.seed + i * 16 + n++);
                layers.add(new Layer(item, ShelfBlockEntity.pieces(stack), ShelfBlockEntity.height(stack),
                        ShelfBlockEntity.upright(stack), ShelfBlockEntity.fullBlock(stack.getItem()),
                        ShelfBlockEntity.bulky(stack)));
            }
            state.cells.add(layers);
            state.drops.add(drop(shelf.placedAt[i]));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.cells.size(); i++) {
            List<Layer> layers = state.cells.get(i);
            double[] spot = ShelfBlockEntity.spot(state.facing, i);
            float y = ShelfBlockEntity.board(i);
            for (int l = 0; l < layers.size(); l++) {
                Layer layer = layers.get(l);
                float fall = l == layers.size() - 1 ? state.drops.get(i) : 0;
                int hash = mix(state.seed ^ mix(i * 31 + l * 977));
                float turn = (hash & 1023) * 360F / 1024;
                double shiftA = ((hash >> 6 & 15) - 7.5) * 0.006;
                double shiftB = ((hash >> 10 & 15) - 7.5) * 0.006;
                for (int p = 0; p < layer.pieces(); p++) {
                    double[] off = JITTER[(p + l + i) % JITTER.length];
                    int piece = mix(hash + p);
                    float tilt = ((piece >>> 20 & 7) - 3.5F) * 1.6F;
                    pose.pushPose();
                    float lift = layer.bulky() ? ShelfBlockEntity.BULKY / 2
                            : layer.full() ? ShelfBlockEntity.BLOCK_SIZE / 4
                            : layer.upright() ? ShelfBlockEntity.BLOCK_MODEL / 2
                            : ShelfBlockEntity.FLAT_SLICE * (p + 0.5F);
                    pose.translate(spot[0] + off[0] + shiftA, y + lift + fall, spot[1] + off[1] + shiftB);
                    pose.mulPose(Axis.YP.rotationDegrees(turn + (p == 0 ? 0 : (piece >>> 8 & 255) * 360F / 256)));
                    if (!layer.upright() && !layer.full()) {
                        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
                        if (!layer.item().usesBlockLight()) {
                            pose.mulPose(Axis.XP.rotationDegrees(90));
                        }
                    }
                    float size = layer.full() ? ShelfBlockEntity.BLOCK_SIZE : SIZE;
                    pose.scale(size, size, size);
                    layer.item().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                    pose.popPose();
                }
                y += layer.height();
            }
        }
    }
}
