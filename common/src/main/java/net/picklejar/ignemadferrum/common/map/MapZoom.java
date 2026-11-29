package net.picklejar.ignemadferrum.common.map;

public final class MapZoom {
    private MapZoom() {
    }

    public static int levelsForScale(int blocksPerPixel) {
        if (blocksPerPixel < 4 || (blocksPerPixel & (blocksPerPixel - 1)) != 0) {
            throw new IllegalArgumentException("blocksPerPixel must be a power of 2 and at least 4");
        }
        return Integer.numberOfTrailingZeros(blocksPerPixel / 4);
    }

    public static int sample(PixelSampler pixels, int quartX, int quartZ, int blocksPerPixel, long seed) {
        int levels = levelsForScale(blocksPerPixel);
        return sampleLevel(pixels, quartX, quartZ, levels, seed);
    }

    private static int sampleLevel(PixelSampler pixels, int x, int z, int level, long seed) {
        if (level == 0) {
            return pixels.sample(x, z);
        }

        int parentX = Math.floorDiv(x, 2);
        int parentZ = Math.floorDiv(z, 2);
        int cornerX = Math.floorMod(x, 2);
        int cornerZ = Math.floorMod(z, 2);
        int northWest = sampleLevel(pixels, parentX, parentZ, level - 1, seed);
        int northEast = sampleLevel(pixels, parentX + 1, parentZ, level - 1, seed);
        int southWest = sampleLevel(pixels, parentX, parentZ + 1, level - 1, seed);
        int southEast = sampleLevel(pixels, parentX + 1, parentZ + 1, level - 1, seed);

        return choose(northWest, northEast, southWest, southEast, cornerX, cornerZ,
                random01(seed, x, z, level));
    }

    private static int choose(int northWest, int northEast, int southWest, int southEast,
                              int cornerX, int cornerZ, double random) {
        double northWestWeight = cornerX == 0 && cornerZ == 0 ? 0.75 : 0.0;
        double northEastWeight = cornerX == 1 && cornerZ == 0 ? 0.75 : 0.0;
        double southWestWeight = cornerX == 0 && cornerZ == 1 ? 0.75 : 0.0;
        double southEastWeight = cornerX == 1 && cornerZ == 1 ? 0.75 : 0.0;

        if (cornerX == 0) {
            northEastWeight += 0.125;
            southEastWeight += 0.125;
        } else {
            northWestWeight += 0.125;
            southWestWeight += 0.125;
        }
        if (cornerZ == 0) {
            southWestWeight += 0.125;
            southEastWeight += 0.125;
        } else {
            northWestWeight += 0.125;
            northEastWeight += 0.125;
        }

        if ((random -= northWestWeight) < 0.0) {
            return northWest;
        }
        if ((random -= northEastWeight) < 0.0) {
            return northEast;
        }
        if ((random -= southWestWeight) < 0.0) {
            return southWest;
        }
        return southEast;
    }

    private static double random01(long seed, int x, int z, int level) {
        long value = seed ^ (long) x * 0x9E3779B97F4A7C15L ^ Long.rotateLeft((long) z * 0xC2B2AE3D27D4EB4FL, 29);
        value ^= (long) level * 0x165667B19E3779F9L;
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        value ^= value >>> 31;
        return (value >>> 11) * 0x1.0p-53;
    }

    @FunctionalInterface
    public interface PixelSampler {
        int sample(int pixelX, int pixelZ);
    }
}