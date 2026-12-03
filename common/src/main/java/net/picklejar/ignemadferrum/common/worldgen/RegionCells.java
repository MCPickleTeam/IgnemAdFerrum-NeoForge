package net.picklejar.ignemadferrum.common.worldgen;

/**
 * Regions with one random value each (a random number per cell, zoomed with fuzzy borders):
 * the nearest of jittered cell points after a warp of the coordinates, so a region keeps its value and its border
 * wanders. Values are uniform in [0, 1).
 */
public final class RegionCells {
    private static final long WARP_X_SALT = 0x632BE59BD9B4E019L;
    private static final long WARP_Z_SALT = 0x85157AF5L;
    private static final long CELL_X_SALT = 0x9E3779B97F4A7C15L;
    private static final long CELL_Z_SALT = 0xC2B2AE3D27D4EB4FL;
    private static final long VALUE_SALT = 0x27D4EB2F165667C5L;
    private static final double WARP = 0.45;

    private RegionCells() {
    }

    public static double value(long seed, double blockX, double blockZ, double scaleBlocks) {
        double x = blockX / scaleBlocks;
        double z = blockZ / scaleBlocks;
        double warpedX = x + WARP * GradientNoise.sample(seed ^ WARP_X_SALT, x * 1.7, z * 1.7);
        double warpedZ = z + WARP * GradientNoise.sample(seed ^ WARP_Z_SALT, x * 1.7, z * 1.7);
        long cellX = (long) Math.floor(warpedX);
        long cellZ = (long) Math.floor(warpedZ);
        double nearest = Double.POSITIVE_INFINITY;
        long nearestHash = 0;
        for (long offsetZ = -1; offsetZ <= 1; offsetZ++) {
            for (long offsetX = -1; offsetX <= 1; offsetX++) {
                long hash = mix64(seed ^ (cellX + offsetX) * CELL_X_SALT ^ Long.rotateLeft((cellZ + offsetZ) * CELL_Z_SALT, 29));
                double pointX = cellX + offsetX + unit(hash);
                double pointZ = cellZ + offsetZ + unit(mix64(hash));
                double distance = (pointX - warpedX) * (pointX - warpedX) + (pointZ - warpedZ) * (pointZ - warpedZ);
                if (distance < nearest) {
                    nearest = distance;
                    nearestHash = hash;
                }
            }
        }
        return unit(mix64(nearestHash ^ VALUE_SALT));
    }

    private static double unit(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }

    private static long mix64(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }
}
