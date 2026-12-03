package net.picklejar.ignemadferrum.common.worldgen;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerrainParameterBlenderTest {
    @Test
    void preservesUniformTerrainProfile() {
        double height = TerrainParameterBlender.sample(12.25, -8.75, 3, (x, z) -> 96.0);

        assertEquals(96.0, height, 1.0E-9);
    }

    @Test
    void blendsAdjacentProfilesSymmetricallyAcrossBoundary() {
        TerrainParameterBlender.PixelSampler twoRegions = (x, z) -> x < 0 ? 32.0 : 128.0;

        double atBoundary = TerrainParameterBlender.sample(-0.5, 4.0, 3, twoRegions);
        double justBefore = TerrainParameterBlender.sample(-0.5001, 4.0, 3, twoRegions);
        double justAfter = TerrainParameterBlender.sample(-0.4999, 4.0, 3, twoRegions);

        assertEquals(80.0, atBoundary, 1.0E-9);
        assertEquals(justBefore, justAfter, 0.01);
    }

    @Test
    void blendsAllFourProfilesAtDiagonalMapCorner() {
        TerrainParameterBlender.PixelSampler fourRegions = (x, z) -> (x < 0 ? 0.0 : 100.0) + (z < 0 ? 0.0 : 200.0);

        double atCorner = TerrainParameterBlender.sample(-0.5, -0.5, 3, fourRegions);

        assertEquals(150.0, atCorner, 1.0E-9);
        assertTrue(Math.abs(TerrainParameterBlender.sample(-0.4999, -0.5001, 3, fourRegions) - atCorner) < 0.1);
    }

    @Test
    void terrainFieldIsContinuousAcrossChunkBoundary() {
        TerrainParameterBlender.PixelSampler varying = (x, z) -> 80.0 + x * 2.0 + z * 3.0;

        double beforeChunkEdge = TerrainParameterBlender.sample(15.9999, 9.25, 3, varying);
        double afterChunkEdge = TerrainParameterBlender.sample(16.0001, 9.25, 3, varying);

        assertTrue(Math.abs(beforeChunkEdge - afterChunkEdge) < 0.01);
    }

    @Test
    void samplesAllTerrainParametersInOnePassWithUnchangedWeightedValues() {
        AtomicInteger sampleCount = new AtomicInteger();
        double pixelX = 0.2;
        double pixelZ = -0.1;
        int radius = 1;
        TerrainParameterBlender.Sample profile = TerrainParameterBlender.sampleProfile(
                pixelX, pixelZ, radius, (x, z) -> {
                    sampleCount.incrementAndGet();
                    return new TerrainParameterBlender.Sample(x + 2.0 * z, x - z, x * z, x + z);
                });

        assertEquals(4, sampleCount.get());
        assertEquals(TerrainParameterBlender.sample(pixelX, pixelZ, radius, (x, z) -> x + 2.0 * z),
                profile.baseHeight(), 1.0E-9);
        assertEquals(TerrainParameterBlender.sample(pixelX, pixelZ, radius, (x, z) -> x - z),
                profile.amplitude(), 1.0E-9);
        assertEquals(TerrainParameterBlender.sample(pixelX, pixelZ, radius, (x, z) -> x * z),
                profile.ridgeStrength(), 1.0E-9);
        assertEquals(TerrainParameterBlender.sample(pixelX, pixelZ, radius, (x, z) -> x + z),
                profile.ridgeSharpness(), 1.0E-9);
    }

    @Test
    void blockSpaceBlendingIsContinuousAcrossBiomeBoundary() {
        TerrainParameterBlender.ProfileSampler twoBiomes = (x, z) -> {
            double height = x < 0 ? 32.0 : 128.0;
            return new TerrainParameterBlender.Sample(height, height, height, 0.0, 192.0, 2.0);
        };

        double before = TerrainParameterBlender.sampleProfileInBlocks(-0.01, 0.0, 256, twoBiomes).baseHeight();
        double after = TerrainParameterBlender.sampleProfileInBlocks(0.01, 0.0, 256, twoBiomes).baseHeight();

        assertTrue(Math.abs(before - after) < 1.0,
                () -> "Block-space profile changed from " + before + " to " + after);
    }

    @Test
    void blockSpaceBlendingDoesNotImprintItsSamplingGridOnSmoothTerrain() {
        TerrainParameterBlender.ProfileSampler linearTerrain = (x, z) ->
                new TerrainParameterBlender.Sample(x + z, 1.0, 0.0, 0.0, 256.0, 2.0);

        double maximumError = 0.0;
        for (int x = -128; x <= 128; x += 8) {
            for (int z = -128; z <= 128; z += 8) {
                double blendedHeight = TerrainParameterBlender.sampleProfileInBlocks(x, z, 256,
                        linearTerrain).baseHeight();
                maximumError = Math.max(maximumError, Math.abs(blendedHeight - x - z));
            }
        }

        assertTrue(maximumError < 0.5,
                "Profile sampling grid shifted a smooth slope by up to " + maximumError + " blocks");
    }

    @Test
    void eachBiomeTransitionRadiusAndFalloffAffectItsInfluence() {
        TerrainParameterBlender.ProfileSampler narrower = (x, z) -> x < 0
                ? new TerrainParameterBlender.Sample(0.0, 0.0, 0.0, 0.0, 64.0, 2.0)
                : new TerrainParameterBlender.Sample(100.0, 100.0, 100.0, 0.0, 64.0, 2.0);
        TerrainParameterBlender.ProfileSampler wider = (x, z) -> x < 0
                ? new TerrainParameterBlender.Sample(0.0, 0.0, 0.0, 0.0, 64.0, 2.0)
                : new TerrainParameterBlender.Sample(100.0, 100.0, 100.0, 0.0, 128.0, 2.0);

        double narrowValue = TerrainParameterBlender.sampleProfileInBlocks(-48, 0, 128, narrower).baseHeight();
        double wideValue = TerrainParameterBlender.sampleProfileInBlocks(-48, 0, 128, wider).baseHeight();

        assertTrue(wideValue > narrowValue);

        TerrainParameterBlender.ProfileSampler softer = (x, z) -> new TerrainParameterBlender.Sample(
                x < 0 ? 0.0 : 100.0, x < 0 ? 0.0 : 100.0, x < 0 ? 0.0 : 100.0, 0.0, 128.0, 1.0);
        TerrainParameterBlender.ProfileSampler sharper = (x, z) -> new TerrainParameterBlender.Sample(
                x < 0 ? 0.0 : 100.0, x < 0 ? 0.0 : 100.0, x < 0 ? 0.0 : 100.0, 0.0, 128.0, 4.0);
        double softerValue = TerrainParameterBlender.sampleProfileInBlocks(-32, 0, 192, softer).baseHeight();
        double sharperValue = TerrainParameterBlender.sampleProfileInBlocks(-32, 0, 192, sharper).baseHeight();

        assertTrue(softerValue > sharperValue);
    }
}