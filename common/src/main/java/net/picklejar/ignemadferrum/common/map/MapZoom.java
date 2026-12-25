package net.picklejar.ignemadferrum.common.map;

public final class MapZoom {
    private static final int WINDOW = 3;

    private MapZoom() {
    }

    public static int levelsForScale(int blocksPerPixel) {
        if (blocksPerPixel < 4) {
            throw new IllegalArgumentException("blocksPerPixel must be at least 4");
        }
        return 32 - Integer.numberOfLeadingZeros((blocksPerPixel + 3) / 4 - 1);
    }

    public static int sample(PixelSampler pixels, int quartX, int quartZ, int blocksPerPixel, long seed) {
        int levels = levelsForScale(blocksPerPixel);
        long fine = 4L << levels;
        int x = (int) Math.floorDiv(quartX * fine, (long) blocksPerPixel);
        int z = (int) Math.floorDiv(quartZ * fine, (long) blocksPerPixel);
        int[] window = new int[WINDOW * WINDOW];
        int fromX = x >> levels;
        int fromZ = z >> levels;
        for (int i = 0; i < window.length; i++) {
            window[i] = pixels.sample(fromX + i % WINDOW, fromZ + i / WINDOW);
        }
        for (int level = 1; level <= levels; level++) {
            int nextX = x >> (levels - level);
            int nextZ = z >> (levels - level);
            int[] next = new int[window.length];
            for (int i = 0; i < next.length; i++) {
                int atX = nextX + i % WINDOW;
                int atZ = nextZ + i / WINDOW;
                int corner = (Math.floorDiv(atZ, 2) - fromZ) * WINDOW + Math.floorDiv(atX, 2) - fromX;
                if (i % WINDOW == WINDOW - 1 || i / WINDOW == WINDOW - 1) {
                    if (corner % WINDOW == WINDOW - 1 || corner >= WINDOW * (WINDOW - 1)) {
                        continue;
                    }
                }
                next[i] = choose(window[corner], window[corner + 1], window[corner + WINDOW], window[corner + WINDOW + 1],
                        Math.floorMod(atX, 2), Math.floorMod(atZ, 2), random01(seed, atX, atZ, level));
            }
            window = next;
            fromX = nextX;
            fromZ = nextZ;
        }
        return window[0];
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