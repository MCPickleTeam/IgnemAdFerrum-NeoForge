package net.picklejar.ignemadferrum.common.worldgen;

import java.util.Objects;

public final class NoiseKinds {
    private static final long OCTAVE_SALT = 0xD1B54A32D192ED03L;
    private static final long FEATURE_Z_SALT = 0x94D049BB133111EBL;
    private static final long X_SALT = 0x9E3779B97F4A7C15L;
    private static final long Z_SALT = 0xC2B2AE3D27D4EB4FL;
    private static final double INVERSE_SQRT_TWO = 1.0 / Math.sqrt(2.0);

    private NoiseKinds() {
    }

    public static double sample(Kind kind, long seed, double x, double z, double frequency,
                                int octaves, double lacunarity, double persistence) {
        return sample(kind, seed, x, z, frequency, octaves, lacunarity, persistence, 0.0);
    }

    public static double sample(Kind kind, long seed, double x, double z, double frequency,
                                double octaves, double lacunarity, double persistence) {
        return sample(kind, seed, x, z, frequency, octaves, lacunarity, persistence, 0.0);
    }

    public static double sample(Kind kind, long seed, double x, double z, double frequency,
                                double octaves, double lacunarity, double persistence, double sharpness) {
        Objects.requireNonNull(kind, "kind");
        if (!Double.isFinite(x) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Noise coordinates must be finite");
        }
        if (!Double.isFinite(frequency) || frequency <= 0.0) {
            throw new IllegalArgumentException("frequency must be finite and positive");
        }
        if (!Double.isFinite(octaves) || octaves < 1.0 || octaves > 8.0) {
            throw new IllegalArgumentException("octaves must be between 1 and 8");
        }
        if (!Double.isFinite(lacunarity) || lacunarity <= 0.0) {
            throw new IllegalArgumentException("lacunarity must be finite and positive");
        }
        if (!Double.isFinite(persistence) || persistence < 0.0 || persistence > 1.0) {
            throw new IllegalArgumentException("persistence must be between 0 and 1");
        }
        if (!Double.isFinite(sharpness) || sharpness < 0.0 || sharpness > 4.0) {
            throw new IllegalArgumentException("sharpness must be between 0 and 4");
        }

        double weightedNoise = 0.0;
        double totalAmplitude = 0.0;
        double amplitude = 1.0;
        double octaveFrequency = frequency;
        int octaveCount = (int) Math.ceil(octaves);
        for (int octave = 0; octave < octaveCount; octave++) {
            double octaveContribution = Math.min(1.0, octaves - octave);
            double sampleX = x * octaveFrequency;
            double sampleZ = z * octaveFrequency;
            if (!Double.isFinite(sampleX) || !Double.isFinite(sampleZ)) {
                throw new IllegalArgumentException("Noise frequency exceeds the supported coordinate range");
            }

            long octaveSeed = seed + octave * OCTAVE_SALT;
            double noise = switch (kind) {
                case FBM -> GradientNoise.sample(octaveSeed, sampleX, sampleZ);
                case RIDGED -> ridged(GradientNoise.sample(octaveSeed, sampleX, sampleZ), sharpness);
                case BILLOW -> 2.0 * Math.abs(GradientNoise.sample(octaveSeed, sampleX, sampleZ)) - 1.0;
                case CELLULAR -> cellular(octaveSeed, sampleX, sampleZ);
            };
            weightedNoise += noise * amplitude * octaveContribution;
            totalAmplitude += amplitude * octaveContribution;

            if (octave + 1 == octaveCount || persistence == 0.0) {
                break;
            }
            amplitude *= persistence;
            octaveFrequency *= lacunarity;
        }
        return clamp(weightedNoise / totalAmplitude);
    }

    private static double ridged(double value, double sharpness) {
        double ridge = 1.0 - Math.abs(value);
        return 2.0 * Math.pow(ridge, 1.0 + sharpness) - 1.0;
    }

    private static double cellular(long seed, double x, double z) {
        long cellX = floorCell(x);
        long cellZ = floorCell(z);
        double nearestDistanceSquared = Double.POSITIVE_INFINITY;
        for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
            for (int offsetX = -2; offsetX <= 2; offsetX++) {
                long featureCellX = cellX + offsetX;
                long featureCellZ = cellZ + offsetZ;
                long hash = mix64(seed ^ featureCellX * X_SALT
                        ^ Long.rotateLeft(featureCellZ * Z_SALT, 29));
                double featureX = featureCellX + unitDouble(hash);
                double featureZ = featureCellZ + unitDouble(mix64(hash ^ FEATURE_Z_SALT));
                double distanceX = x - featureX;
                double distanceZ = z - featureZ;
                nearestDistanceSquared = Math.min(nearestDistanceSquared,
                        distanceX * distanceX + distanceZ * distanceZ);
            }
        }

        double normalizedDistance = Math.min(1.0, Math.sqrt(nearestDistanceSquared) * INVERSE_SQRT_TWO);
        return 1.0 - 2.0 * normalizedDistance;
    }

    private static long floorCell(double coordinate) {
        if (coordinate < -0x1.0p63 || coordinate >= 0x1.0p63) {
            throw new IllegalArgumentException("Cellular noise coordinates exceed the supported range");
        }
        return (long) Math.floor(coordinate);
    }

    private static double unitDouble(long value) {
        return (mix64(value) >>> 11) * 0x1.0p-53;
    }

    private static long mix64(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }

    private static double clamp(double value) {
        return Math.max(-1.0, Math.min(1.0, value));
    }

    public enum Kind {
        FBM,
        RIDGED,
        BILLOW,
        CELLULAR
    }
}