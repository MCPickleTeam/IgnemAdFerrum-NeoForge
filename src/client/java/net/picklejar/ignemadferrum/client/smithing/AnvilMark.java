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
import org.joml.Vector3f;

final class AnvilMark {
    private static final int GRID = 16;
    private static final double HALF = 0.28;
    private static final Map<AnvilBlockEntity, Mark> MARKS = new WeakHashMap<>();

    record Mark(float seedX, float seedZ, ItemStack piece, float x, float z, float y) {
    }

    private AnvilMark() {
    }

    static Mark last(AnvilBlockEntity anvil) {
        return MARKS.get(anvil);
    }

    static Mark of(AnvilBlockEntity anvil, ItemStackRenderState item, PoseStack.Pose placed, float y) {
        Mark known = MARKS.get(anvil);
        if (known != null && known.seedX() == anvil.markX() && known.seedZ() == anvil.markZ() && known.piece() == anvil.piece() && known.y() == y) {
            return known;
        }
        List<float[]> solid = solid(anvil, item, placed);
        float x = anvil.markX();
        float z = anvil.markZ();
        if (!solid.isEmpty()) {
            int seed = Float.floatToIntBits(x) * 31 + Float.floatToIntBits(z);
            float[] at = solid.get(Math.floorMod(seed ^ seed >>> 15, solid.size()));
            x = at[0];
            z = at[1];
        }
        Mark mark = new Mark(anvil.markX(), anvil.markZ(), anvil.piece(), x, z, y);
        MARKS.put(anvil, mark);
        return mark;
    }

    private static List<float[]> solid(AnvilBlockEntity anvil, ItemStackRenderState item, PoseStack.Pose placed) {
        List<float[]> found = new ArrayList<>();
        var facing = anvil.getBlockState().getValue(AnvilBlock.FACING);
        double[] centre = anvil.centre();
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
                double along = x * facing.getStepX() + z * facing.getStepZ();
                boolean side = anvil.horn() ? along < -0.22 : along > -0.18;
                if (side && Math.hypot(x - centre[0], z - centre[1]) <= HALF && opaque(quad, a, b)) {
                    found.add(new float[] {x, z});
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
