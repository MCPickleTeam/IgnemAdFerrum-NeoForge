package net.picklejar.ignemadferrum.common.worldgen;

public final class GradientNoise {
    private static final long X_SALT = 0x9E3779B97F4A7C15L;
    private static final long Z_SALT = 0xC2B2AE3D27D4EB4FL;
    private static final double INVERSE_SQRT_TWO = 1.0 / Math.sqrt(2.0);

    private GradientNoise() {
    }

    public static double sample(long seed, double x, double z) {
        requireCoordinate(x);
        requireCoordinate(z);

        long x0 = (long) Math.floor(x);
        long z0 = (long) Math.floor(z);
        double localX = x - x0;
        double localZ = z - z0;
        double fadeX = fade(localX);
        double fadeZ = fade(localZ);

        double north = lerp(gradient(seed, x0, z0, localX, localZ),
                gradient(seed, x0 + 1, z0, localX - 1.0, localZ), fadeX);
        double south = lerp(gradient(seed, x0, z0 + 1, localX, localZ - 1.0),
                gradient(seed, x0 + 1, z0 + 1, localX - 1.0, localZ - 1.0), fadeX);
        return clamp(lerp(north, south, fadeZ) * Math.sqrt(2.0));
    }

    private static double gradient(long seed, long x, long z, double dx, double dz) {
        long hash = mix64(seed ^ x * X_SALT ^ Long.rotateLeft(z * Z_SALT, 29));
        return switch ((int) hash & 7) {
            case 0 -> dx;
            case 1 -> -dx;
            case 2 -> dz;
            case 3 -> -dz;
            case 4 -> (dx + dz) * INVERSE_SQRT_TWO;
            case 5 -> (dx - dz) * INVERSE_SQRT_TWO;
            case 6 -> (-dx + dz) * INVERSE_SQRT_TWO;
            default -> (-dx - dz) * INVERSE_SQRT_TWO;
        };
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

    private static double clamp(double value) {
        return Math.max(-1.0, Math.min(1.0, value));
    }

    private static void requireCoordinate(double coordinate) {
        if (!Double.isFinite(coordinate) || coordinate < -0x1.0p63 || coordinate >= 0x1.0p63) {
            throw new IllegalArgumentException("Noise coordinates must be finite and within the supported range");
        }
    }
}