package net.picklejar.ignemadferrum.common.worldgen;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParamFieldTest {
    @Test
    void blendsMultipleParameterValuesContinuouslyAcrossBiomeBoundaries() {
        ParamField.ProfileSampler profiles = (x, z, seed) -> x < 0
                ? new ParamField.Sample(new double[]{32.0, 0.5, 1.0}, 128.0, 2.0)
                : new ParamField.Sample(new double[]{128.0, 1.5, 4.0}, 128.0, 2.0);

        ParamField.Sample before = ParamField.sampleProfileInBlocks(-0.01, 0.0, 128, 42L, profiles);
        ParamField.Sample after = ParamField.sampleProfileInBlocks(0.01, 0.0, 128, 42L, profiles);

        assertEquals(3, before.size());
        assertTrue(Math.abs(before.value(0) - after.value(0)) < 1.0);
        assertTrue(Math.abs(before.value(1) - after.value(1)) < 0.02);
        assertTrue(Math.abs(before.value(2) - after.value(2)) < 0.05);
    }

    @Test
    void passesTheWorldSeedExplicitlyToProfileSamplers() {
        AtomicLong sampledSeed = new AtomicLong(Long.MIN_VALUE);
        ParamField.ProfileSampler sampler = (x, z, seed) -> {
            sampledSeed.set(seed);
            return ParamField.Sample.single(x + z, 0.0, 2.0);
        };

        ParamField.sampleProfileInBlocks(8, 8, 0, 0x4B524F564D41524CL, sampler);

        assertEquals(0x4B524F564D41524CL, sampledSeed.get());
    }

    @Test
    void pixelFieldSupportsAnyParameterVectorLength() {
        ParamField.Sample result = ParamField.sampleProfile(0.5, 0.5, 1,
                (x, z) -> new ParamField.Sample(new double[]{x + z, x - z, x * z, 1.0}, 1.0, 2.0));

        assertEquals(4, result.size());
        assertTrue(Double.isFinite(result.value(0)));
        assertTrue(Double.isFinite(result.value(3)));
    }
}