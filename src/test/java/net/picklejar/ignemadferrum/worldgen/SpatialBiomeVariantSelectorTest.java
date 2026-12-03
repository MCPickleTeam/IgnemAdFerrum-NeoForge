package net.picklejar.ignemadferrum.worldgen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpatialBiomeVariantSelectorTest {
    @Test
    void seededFieldIsSmoothNonRepeatingAndKeepsTheWeightedPeakShare() {
        long seed = 0x4B524F564D41524CL;
        assertEquals(SpatialBiomeVariantSelector.sample(seed, 128, -256, 512),
                SpatialBiomeVariantSelector.sample(seed, 128, -256, 512));

        int peaks = 0;
        int samples = 0;
        int changedAcrossChunkOffsets = 0;
        for (int z = -4096; z < 4096; z += 32) {
            for (int x = -4096; x < 4096; x += 32) {
                double field = SpatialBiomeVariantSelector.sample(seed, x, z, 512);
                if (field >= 0.85) {
                    peaks++;
                }
                if ((field >= 0.85) != (SpatialBiomeVariantSelector.sample(seed, x + 64, z, 512) >= 0.85)) {
                    changedAcrossChunkOffsets++;
                }
                samples++;
            }
        }

        double peakShare = peaks / (double) samples;
        assertTrue(peakShare > 0.10 && peakShare < 0.20, "Unexpected peak share: " + peakShare);
        assertTrue(changedAcrossChunkOffsets > 0, "Peak selection repeats on the old 64-block map-pixel grid");
        assertNotEquals(SpatialBiomeVariantSelector.sample(seed, -4096, -4096, 512),
                SpatialBiomeVariantSelector.sample(seed, -4032, -4096, 512));
    }
}