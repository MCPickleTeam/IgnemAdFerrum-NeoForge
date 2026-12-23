package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.smithing.AnvilBlock;
import net.picklejar.ignemadferrum.smithing.AnvilBlockEntity;
import net.picklejar.ignemadferrum.smithing.Target;
import org.joml.Vector3f;

final class AnvilMark {
    private static final int GRID = 16;
    private static final double HALF = 0.28;
    private static final Map<AnvilBlockEntity, Mark> MARKS = new WeakHashMap<>();

    private static final Map<AnvilBlockEntity, Mark> STRUCK = new WeakHashMap<>();

    record Mark(float seedX, float seedZ, ItemStack piece, float flat, float turn, float x, float z, float y, List<float[]> later) {
    }

    private AnvilMark() {
    }

    static Mark struck(AnvilBlockEntity anvil) {
        return STRUCK.get(anvil);
    }

    static Mark last(AnvilBlockEntity anvil) {
        return MARKS.get(anvil);
    }

    static Mark of(AnvilBlockEntity anvil, ItemStackRenderState item, PoseStack.Pose placed, float flat, float rise, float turn) {
        Mark known = MARKS.get(anvil);
        if (known != null && known.seedX() == anvil.markX() && known.seedZ() == anvil.markZ() && known.piece() == anvil.piece() && known.flat() == flat && known.turn() == turn) {
            return known;
        }
        List<float[]> solid = solid(anvil, item, placed);
        float[] at = snap(anvil.target().current(), solid);
        List<float[]> later = anvil.target().later().stream().map(point -> snap(point, solid)).toList();
        float y = flat;
        for (float[] on : solid) {
            y = Math.max(y, on[2] + rise);
        }
        if (known != null && (known.seedX() != anvil.markX() || known.seedZ() != anvil.markZ())) {
            STRUCK.put(anvil, known);
        }
        Mark mark = new Mark(anvil.markX(), anvil.markZ(), anvil.piece(), flat, turn, at[0], at[1], y, later);
        MARKS.put(anvil, mark);
        return mark;
    }

    static float[] snap(Target.Point point, List<float[]> solid) {
        if (solid.isEmpty()) {
            return new float[] {point.x(), point.z()};
        }
        int seed = Float.floatToIntBits(point.x()) * 31 + Float.floatToIntBits(point.z());
        return solid.get(Math.floorMod(seed ^ seed >>> 15, solid.size()));
    }

    private static List<float[]> solid(AnvilBlockEntity anvil, ItemStackRenderState item, PoseStack.Pose placed) {
        var facing = anvil.getBlockState().getValue(AnvilBlock.FACING);
        double[] centre = anvil.centre();
        return solid(item, placed, (x, z) -> {
            double along = x * facing.getStepX() + z * facing.getStepZ();
            boolean side = anvil.horn() ? along < -0.22 : along > -0.18;
            return side && Math.hypot(x - centre[0], z - centre[1]) <= HALF;
        });
    }

    interface Spot {
        boolean fits(float x, float z);
    }

    static float top(ItemStackRenderState item, PoseStack.Pose placed, float least) {
        float[] top = {-1};
        ((PieceLayers) item).iaf$quads((layer, quad) -> {
            for (int i = 0; i < 4; i++) {
                top[0] = Math.max(top[0], new Vector3f(quad.position(i)).mulPosition(layer.pose()).mulPosition(placed.pose()).y);
            }
        });
        return Math.max(least, top[0]);
    }

    static List<float[]> solid(ItemStackRenderState item, PoseStack.Pose placed, Spot spot) {
        List<float[]> found = new ArrayList<>();
        ((PieceLayers) item).iaf$quads((layer, quad) -> {
            Vector3f[] corner = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                corner[i] = new Vector3f(quad.position(i)).mulPosition(layer.pose()).mulPosition(placed.pose());
            }
            float ax = corner[1].x - corner[0].x;
            float az = corner[1].z - corner[0].z;
            float bx = corner[3].x - corner[0].x;
            float bz = corner[3].z - corner[0].z;
            if (Math.abs(ax * bz - az * bx) < 1.0E-5F) {
                return;
            }
            for (int i = 0; i < GRID * GRID; i++) {
                float a = (i % GRID + 0.5F) / GRID;
                float b = (i / GRID + 0.5F) / GRID;
                float x = corner[0].x + ax * a + bx * b - 0.5F;
                float z = corner[0].z + az * a + bz * b - 0.5F;
                if (spot.fits(x, z) && opaque(quad, a, b)) {
                    found.add(new float[] {x, z, corner[0].y + (corner[1].y - corner[0].y) * a + (corner[3].y - corner[0].y) * b});
                }
            }
        });
        return found;
    }

    private static boolean opaque(BakedQuad quad, float a, float b) {
        var sprite = quad.materialInfo().sprite();
        float u = mix(UVPair.unpackU(quad.packedUV(0)), UVPair.unpackU(quad.packedUV(1)), UVPair.unpackU(quad.packedUV(3)), a, b);
        float v = mix(UVPair.unpackV(quad.packedUV(0)), UVPair.unpackV(quad.packedUV(1)), UVPair.unpackV(quad.packedUV(3)), a, b);
        int width = sprite.contents().width();
        int height = sprite.contents().height();
        int px = Math.clamp((int) ((u - sprite.getU0()) / (sprite.getU1() - sprite.getU0()) * width), 0, width - 1);
        int py = Math.clamp((int) ((v - sprite.getV0()) / (sprite.getV1() - sprite.getV0()) * height), 0, height - 1);
        return !sprite.contents().isTransparent(0, px, py);
    }

    private static float mix(float from, float first, float second, float a, float b) {
        return from + (first - from) * a + (second - from) * b;
    }
}
