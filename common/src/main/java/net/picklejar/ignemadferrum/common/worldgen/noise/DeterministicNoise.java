package net.picklejar.ignemadferrum.common.worldgen.noise;

/**
 * Deterministic noise generator for world generation layers.
 *
 * <p>Uses a simple hash-based approach to generate reproducible noise values
 * from coordinates and seed. No Minecraft dependencies.
 *
 * <p>This is a minimal Perlin-like noise implementation for the common module.
 * The Minecraft runtime version (Mth.simpleNoise) can be used in the main module
 * when available.
 */
public class DeterministicNoise {

    private DeterministicNoise() {
        // Utility class
    }

    /**
     * Generates a deterministic noise value in the range [-1, 1] for the given coordinates and seed.
     *
     * @param seed the seed for reproducibility
     * @param x    the X coordinate
     * @param z    the Z coordinate
     * @return a noise value in the range [-1, 1]
     */
    public static double get(long seed, int x, int z) {
        long hash = hashCoordinates(seed, x, z);
        return (hash & 0x7FFFFFFFL) / (double) 0x7FFFFFFFL * 2.0 - 1.0;
    }

    /**
     * Generates smoothed noise using bilinear interpolation of corner values.
     *
     * @param seed the seed for reproducibility
     * @param x    the X coordinate (floating point for smooth interpolation)
     * @param z    the Z coordinate (floating point for smooth interpolation)
     * @return a smoothed noise value in the range [-1, 1]
     */
    public static double getSmooth(long seed, double x, double z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        int x1 = x0 + 1;
        int z1 = z0 + 1;

        double fx = x - x0;
        double fz = z - z0;

        // Smoothstep interpolation
        fx = fx * fx * (3.0 - 2.0 * fx);
        fz = fz * fz * (3.0 - 2.0 * fz);

        double v00 = get(seed, x0, z0);
        double v10 = get(seed, x1, z0);
        double v01 = get(seed, x0, z1);
        double v11 = get(seed, x1, z1);

        double v0 = v00 + (v10 - v00) * fx;
        double v1 = v01 + (v11 - v01) * fx;

        return v0 + (v1 - v0) * fz;
    }

    /**
     * Generates octave noise (fractal Brownian motion) for more natural patterns.
     *
     * @param seed       the seed for reproducibility
     * @param x          the X coordinate
     * @param z          the Z coordinate
     * @param octaves    number of noise layers
     * @param persistence amplitude multiplier per octave
     * @return combined noise value
     */
    public static double getOctaves(long seed, double x, double z, int octaves, double persistence) {
        double total = 0.0;
        double amplitude = 1.0;
        double frequency = 1.0;
        double maxValue = 0.0;

        for (int i = 0; i < octaves; i++) {
            total += getSmooth(seed, x * frequency, z * frequency) * amplitude;
            maxValue += amplitude;
            amplitude *= persistence;
            frequency *= 2.0;
        }

        if (maxValue == 0) {
            return 0.0;
        }
        return total / maxValue;
    }

    /**
     * Hashes coordinates with a seed to produce a deterministic long value.
     */
    private static long hashCoordinates(long seed, int x, int z) {
        long hash = seed ^ 0x5DEECE66DL;
        hash = hash * 0x2733_2733L;
        hash ^= x * 374761393L;
        hash = hash * 0x2733_2733L;
        hash ^= z * 668265263L;
        hash = hash * 0x2733_2733L;
        return hash;
    }
}
