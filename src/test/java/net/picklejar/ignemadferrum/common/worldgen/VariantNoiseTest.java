package net.picklejar.ignemadferrum.common.worldgen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VariantNoiseTest {
    @Test
    void noiseIsDeterministicAndChangesWithTheWorldSeed() {
        long seed = 0x4B524F564D41524CL;
        double sample = GradientNoise.sample(seed, 128.25, -256.75);

        assertEquals(sample, GradientNoise.sample(seed, 128.25, -256.75));
        assertNotEquals(sample, GradientNoise.sample(seed + 1, 128.25, -256.75));

        for (NoiseKinds.Kind kind : NoiseKinds.Kind.values()) {
            double value = NoiseKinds.sample(kind, seed, 38.5, -91.25, 0.0125, 4, 2.0, 0.5);
            assertEquals(value, NoiseKinds.sample(kind, seed, 38.5, -91.25, 0.0125, 4, 2.0, 0.5));
            assertTrue(value >= -1.0 && value <= 1.0, kind + " returned " + value);
        }

        assertNotEquals(NoiseKinds.sample(NoiseKinds.Kind.FBM, seed, 38.5, -91.25, 0.0125, 4, 2.0, 0.5),
                NoiseKinds.sample(NoiseKinds.Kind.FBM, seed + 1, 38.5, -91.25, 0.0125, 4, 2.0, 0.5));

        int changedMasks = 0;
        for (int z = -16; z <= 16; z++) {
            for (int x = -16; x <= 16; x++) {
                double firstMask = maskAt(NoiseKinds.Kind.FBM, seed, x * 7, z * 7);
                double secondMask = maskAt(NoiseKinds.Kind.FBM, seed + 1, x * 7, z * 7);
                if (firstMask != secondMask) {
                    changedMasks++;
                }
            }
        }
        assertTrue(changedMasks > 0, "Different world seeds did not change any sampled variant masks");
    }

    @Test
    void fractionalOctavesAndRidgeSharpnessAreSupportedContinuously() {
        long seed = 0x4B524F564D41524CL;
        double before = NoiseKinds.sample(NoiseKinds.Kind.FBM, seed, 128.25, -256.75,
                1.0 / 256.0, 3.999, 2.0, 0.5);
        double after = NoiseKinds.sample(NoiseKinds.Kind.FBM, seed, 128.25, -256.75,
                1.0 / 256.0, 4.0, 2.0, 0.5);
        double softRidge = NoiseKinds.sample(NoiseKinds.Kind.RIDGED, seed, 128.25, -256.75,
                1.0 / 256.0, 4.0, 2.0, 0.5, 0.0);
        double sharpRidge = NoiseKinds.sample(NoiseKinds.Kind.RIDGED, seed, 128.25, -256.75,
                1.0 / 256.0, 4.0, 2.0, 0.5, 1.0);

        assertTrue(Math.abs(before - after) < 0.01);
        assertNotEquals(softRidge, sharpRidge);
    }

    @Test
    void seededVariantMaskChangesSmoothlyAcrossAdjacentBlocks() {
        long seed = 0x54455252554D4252L;
        for (NoiseKinds.Kind kind : NoiseKinds.Kind.values()) {
            if (kind == NoiseKinds.Kind.CUESTA || kind == NoiseKinds.Kind.CANYON || kind == NoiseKinds.Kind.FOLDS || kind == NoiseKinds.Kind.FJORDS) {
                continue; // relief with scarps by design, not a variant mask
            }
            double previous = maskAt(kind, seed, -1024, 37);
            for (int x = -1023; x <= 1024; x++) {
                double current = maskAt(kind, seed, x, 37);
                assertTrue(Math.abs(current - previous) < 0.15,
                        kind + " mask jumped from " + previous + " to " + current + " at x=" + x);
                previous = current;
            }
        }

    }

    @Test
    void weightedAxisIntervalsMatchChanceTimesWeight() {
        double chance = 0.4;
        double firstWeight = 3.0;
        double secondWeight = 1.0;
        double totalWeight = firstWeight + secondWeight;
        double firstUpperBound = chance * firstWeight / totalWeight;
        double secondUpperBound = chance;
        int samples = 100_000;
        int firstVariant = 0;
        int secondVariant = 0;

        for (int index = 0; index < samples; index++) {
            double axisPosition = (index + 0.5) / samples;
            if (VariantMask.sample(axisPosition, 0.0, firstUpperBound, 0.04) >= 0.5) {
                firstVariant++;
            }
            if (VariantMask.sample(axisPosition, firstUpperBound, secondUpperBound, 0.04) >= 0.5) {
                secondVariant++;
            }
        }

        assertEquals(chance * firstWeight / totalWeight, firstVariant / (double) samples, 0.001);
        assertEquals(chance * secondWeight / totalWeight, secondVariant / (double) samples, 0.001);
    }

    private static double maskAt(NoiseKinds.Kind kind, long seed, int x, int z) {
        double noise = NoiseKinds.sample(kind, seed, x, z, 1.0 / 256.0, 3, 2.0, 0.5);
        double axisPosition = 0.5 + noise * 0.5;
        return VariantMask.sample(axisPosition, 0.35, 0.65, 0.05);
    }
}