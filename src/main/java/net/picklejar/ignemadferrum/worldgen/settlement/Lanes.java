package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Arrays;

final class Lanes {
    private static final int PAD = 1;
    private static final double VERGE = 2.2;
    private static final double BANK = 8.0;

    private final BoundingBox area;
    private final int sizeZ;
    private final double[] edge;
    private final long[] stretch;
    private final double[] slope;
    private final double[] weight;
    private final double[] height;
    private final double[] depth;
    private final int[] top;
    private final BlockState[] soil;

    Lanes(BoundingBox area) {
        this.area = area;
        this.sizeZ = area.getZSpan() + PAD * 2;
        this.edge = new double[(area.getXSpan() + PAD * 2) * sizeZ];
        this.stretch = new long[edge.length];
        this.slope = new double[edge.length];
        this.weight = new double[edge.length];
        this.height = new double[edge.length];
        this.depth = new double[edge.length];
        this.top = new int[edge.length];
        this.soil = new BlockState[edge.length];
        Arrays.fill(edge, Double.MAX_VALUE);
        Arrays.fill(slope, Double.MAX_VALUE);
    }

    int minX() {
        return area.minX() - PAD;
    }

    int maxX() {
        return area.maxX() + PAD;
    }

    int minZ() {
        return area.minZ() - PAD;
    }

    int maxZ() {
        return area.maxZ() + PAD;
    }

    int size() {
        return edge.length;
    }

    int index(int x, int z) {
        return (x - minX()) * sizeZ + z - minZ();
    }

    int x(int index) {
        return minX() + index / sizeZ;
    }

    int z(int index) {
        return minZ() + index % sizeZ;
    }

    boolean inside(int x, int z) {
        return x >= area.minX() && x <= area.maxX() && z >= area.minZ() && z <= area.maxZ();
    }

    void mark(int index, double distance, long part) {
        if (distance < edge[index]) {
            edge[index] = distance;
            stretch[index] = part;
        }
    }

    void level(int index, double distance, int y) {
        double near = 1.0 / Mth.square(Math.max(0.0, distance) + 0.5);
        slope[index] = Math.min(slope[index], Math.max(0.0, distance));
        weight[index] += near;
        height[index] += near * y;
    }

    int height(int x, int z) {
        int index = index(x, z);
        return (int) Math.round(height[index] / weight[index]);
    }

    interface Ground {
        double at(int x, int z, int natural);

        boolean firm(int x, int z);
    }

    void shape(WorldGenLevel level, Terrain terrain, Ground ground) {
        for (int x = minX(); x <= maxX(); x++) {
            for (int z = minZ(); z <= maxZ(); z++) {
                int natural = terrain.top(x, z);
                double target = ground.at(x, z, natural);
                double away = slope[index(x, z)];
                if (away != Double.MAX_VALUE && (away <= 0.0 || !terrain.wet(x, z)) && !ground.firm(x, z)) {
                    double road = height[index(x, z)] / weight[index(x, z)];
                    double give = away * away / BANK + away * 0.25;
                    target = Math.clamp(target, road - give, road + give);
                }
                top[index(x, z)] = (int) Math.round(target);
                if (inside(x, z) && Math.round(target) != natural) {
                    terrain.shape(level, x, z, (int) Math.round(target));
                }
            }
        }
    }

    void survey(WorldGenLevel level, Terrain terrain) {
        for (int index = 0; index < edge.length; index++) {
            if (edge[index] != Double.MAX_VALUE && inside(x(index), z(index))) {
                soil[index] = level.getBlockState(new BlockPos(x(index), terrain.found(level, x(index), z(index)), z(index)));
            }
        }
    }

    BlockState soil(int index) {
        return soil[index];
    }

    int top(int x, int z) {
        return top[index(x, z)];
    }

    double edge(int x, int z) {

        return edge[index(x, z)];
    }

    long stretch(int x, int z) {
        return stretch[index(x, z)];
    }

    void claim(int index, double distance) {
        depth[index] = distance;
    }

    double depth(int x, int z) {
        return depth[index(x, z)];
    }

    boolean claimed(int x, int z) {
        return depth(x, z) > 0.0;
    }

    boolean verge(int x, int z) {
        return rim(edge, x, z, VERGE);
    }

    boolean rim(double[] distance, int x, int z, double limit) {
        if (!inside(x, z) || distance[index(x, z)] > limit) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (distance[index(x + dx, z + dz)] > limit) {
                    return true;
                }
            }
        }
        return false;
    }
}
