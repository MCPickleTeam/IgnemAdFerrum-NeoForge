package net.picklejar.epos.client;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.furniture.ShelfBlockEntity;
import org.jspecify.annotations.Nullable;

public final class ShelfRenderer implements BlockEntityRenderer<ShelfBlockEntity, ShelfRenderer.State> {
    private static final float SIZE = 0.5F;
    private static final float STACKED = 0.38F;
    private static final float GAP = 0.105F;
    private static final float ABOVE_GROUND = 0.03F;
    private static final long FALL_MS = 700;
    private static final double[][] JITTER = {{0, 0}, {0.03, -0.02}, {-0.025, 0.025}, {0.02, 0.03}, {-0.03, -0.02}, {0.025, 0.01}};

    private final ItemModelResolver resolver;

    public ShelfRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
        StillItems.forgetAll();
    }

    public static final class State extends BlockEntityRenderState {
        StillItems still;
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
        long signature = shelf.getBlockState().hashCode();
        for (int i = 0; i < shelf.layout().cells(); i++) {
            signature = signature * 31 + i;
            for (ItemStack stack : shelf.cell(i)) {
                signature = StillItems.sign(signature, stack);
            }
        }
        state.still = StillItems.of(shelf, signature, state.lightCoords, resolver, () -> lay(shelf));
    }

    static StillItems.Placed lying(ItemStack stack, int seed, double[] spot) {
        return new Layer(stack, seed, 0, 0, mix(seed), spot, ABOVE_GROUND, 0, ShelfBlockEntity.pieces(stack), ShelfBlockEntity.upright(stack),
                ShelfBlockEntity.fullBlock(stack.getItem()), ShelfBlockEntity.bulky(stack), ShelfBlockEntity.stacked(stack), mix(seed) & 255, false);
    }

    private static List<Layer> lay(ShelfBlockEntity shelf) {
        List<Layer> laid = new ArrayList<>();
        int seed = (int) shelf.getBlockPos().asLong();
        for (int i = 0; i < shelf.layout().cells(); i++) {
            double[] spot = shelf.layout().spot(shelf.facing(), i);
            float y = shelf.layout().board(i);
            List<ItemStack> pile = shelf.cell(i);
            for (int l = 0; l < pile.size(); l++) {
                ItemStack stack = pile.get(l);
                laid.add(new Layer(stack, seed + i * 16 + l, i, l, mix(seed ^ mix(i * 31 + l * 977)), spot, y,
                        l == pile.size() - 1 ? shelf.placedAt[i] : 0, ShelfBlockEntity.pieces(stack), ShelfBlockEntity.upright(stack),
                        ShelfBlockEntity.fullBlock(stack.getItem()), ShelfBlockEntity.bulky(stack), ShelfBlockEntity.stacked(stack), shelf.facing().toYRot(), shelf.layout().boards().length > 1));
                y += ShelfBlockEntity.height(stack);
            }
        }
        return laid;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        state.still.submit(pose, collector, state.lightCoords);
    }

    private record Layer(ItemStack stack, int seed, int cell, int level, int hash, double[] spot, float y, long placedAt, int pieces,
            boolean upright, boolean full, boolean bulky, boolean stacked, float yaw, boolean boarded) implements StillItems.Placed {
        @Override
        public float drop() {
            return ShelfRenderer.drop(placedAt);
        }

        @Override
        public float around() {
            return stacked || full || upright || bulky ? 0 : SIZE;
        }

        @Override
        public boolean falling() {
            return placedAt != 0 && System.currentTimeMillis() - placedAt <= FALL_MS;
        }

        @Override
        public void at(PoseStack pose, ItemStackRenderState item, float drop, Runnable each) {
            if (stacked) {
                float thick = ShelfBlockEntity.thickness(stack);
                for (int p = 0; p < pieces; p++) {
                    pose.pushPose();
                    pose.translate(spot[0], y + drop + thick * (p / ShelfBlockEntity.STACK_ROW + 0.5F), spot[1]);
                    pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                    pose.translate((p % ShelfBlockEntity.STACK_ROW - 1) * GAP, 0, 0);
                    pose.mulPose(Axis.XP.rotationDegrees(90));
                    pose.scale(STACKED, STACKED, STACKED);
                    each.run();
                    pose.popPose();
                }
                return;
            }
            float turn = boarded ? 45 - yaw + ((hash & 15) - 7.5F) : (hash & 1023) * 360F / 1024;
            double shiftA = ((hash >> 6 & 15) - 7.5) * 0.006;
            double shiftB = ((hash >> 10 & 15) - 7.5) * 0.006;
            for (int p = 0; p < pieces; p++) {
                double[] off = JITTER[(p + level + cell) % JITTER.length];
                int piece = mix(hash + p);
                float tilt = ((piece >>> 20 & 7) - 3.5F) * 1.6F;
                pose.pushPose();
                float lift = bulky ? ShelfBlockEntity.BULKY / 2
                        : full ? ShelfBlockEntity.BLOCK_SIZE / 4
                        : upright ? ShelfBlockEntity.BLOCK_MODEL / 2
                        : ShelfBlockEntity.FLAT_SLICE * (p + 0.5F);
                pose.translate(spot[0] + off[0] + shiftA, y + lift + drop, spot[1] + off[1] + shiftB);
                pose.mulPose(Axis.YP.rotationDegrees(turn + (p == 0 || boarded ? 0 : (piece >>> 8 & 255) * 360F / 256)));
                if (!upright && !full) {
                    pose.mulPose(Axis.ZP.rotationDegrees(tilt));
                    if (!item.usesBlockLight()) {
                        pose.mulPose(Axis.XP.rotationDegrees(90));
                    }
                }
                float size = full ? ShelfBlockEntity.BLOCK_SIZE : SIZE;
                pose.scale(size, size, size);
                each.run();
                pose.popPose();
            }
        }
    }
}
