package net.picklejar.ignemadferrum.worldgen;

public final class SpatialBiomeVariantSelector {
    private static final long X_SALT = 0x9E3779B97F4A7C15L;
    private static final long Z_SALT = 0xC2B2AE3D27D4EB4FL;
    private static final long DETAIL_SALT = 0xD1B54A32D192ED03L;

    private SpatialBiomeVariantSelector() {
    }

    public static double sample(long seed, int blockX, int blockZ, int scaleBlocks) {
        if (scaleBlocks < 1) {
            throw new IllegalArgumentException("scaleBlocks must be positive");
        }

        double broad = valueNoise(seed, blockX, blockZ, scaleBlocks);
        double detail = valueNoise(seed ^ DETAIL_SALT, blockX, blockZ, Math.max(32, scaleBlocks / 3));
        double field = broad * 0.8 + detail * 0.2;
        return 0.5 + Math.atan((field - 0.5) * 6.0) / (2.0 * Math.atan(3.0));
    }

    private static double valueNoise(long seed, int blockX, int blockZ, int scaleBlocks) {
        double x = blockX / (double) scaleBlocks;
        double z = blockZ / (double) scaleBlocks;
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double localX = fade(x - x0);
        double localZ = fade(z - z0);

        double north = lerp(randomValue(seed, x0, z0), randomValue(seed, x0 + 1, z0), localX);
        double south = lerp(randomValue(seed, x0, z0 + 1), randomValue(seed, x0 + 1, z0 + 1), localX);
        return lerp(north, south, localZ);
    }

    private static double randomValue(long seed, int x, int z) {
        long hash = mix64(seed ^ ((long) x * X_SALT) ^ Long.rotateLeft((long) z * Z_SALT, 29));
        return (hash >>> 11) * 0x1.0p-53;
    }

    private static double fade(double value) {
        return value * value * value * (value * (value * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double from, double to, double amount) {
        return from + (to - from) * amount;
    }

    private static long mix64(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }
}