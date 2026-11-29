package net.picklejar.ignemadferrum.common.worldgen;

public final class TerrainParameterBlender {
    private TerrainParameterBlender() {
    }

    public static double sample(double pixelX, double pixelZ, int radiusPixels, PixelSampler sampler) {
        return ParamField.sample(pixelX, pixelZ, radiusPixels, sampler::sample);
    }

    public static Sample sampleProfile(double pixelX, double pixelZ, int radiusPixels, ProfileSampler sampler) {
        return fromField(ParamField.sampleProfile(pixelX, pixelZ, radiusPixels,
                (x, z) -> toField(sampler.sample(x, z))));
    }

    public static Sample sampleProfileInBlocks(int blockX, int blockZ, int radiusBlocks, ProfileSampler sampler) {
        return sampleProfileInBlocks(blockX, blockZ, radiusBlocks, 0L, sampler);
    }

    public static Sample sampleProfileInBlocks(double blockX, double blockZ, int radiusBlocks,
                                               ProfileSampler sampler) {
        return sampleProfileInBlocks(blockX, blockZ, radiusBlocks, 0L, sampler);
    }

    public static Sample sampleProfileInBlocks(int blockX, int blockZ, int radiusBlocks, long seed,
                                               ProfileSampler sampler) {
        return sampleProfileInBlocks((double) blockX, blockZ, radiusBlocks, seed, sampler);
    }

    public static Sample sampleProfileInBlocks(double blockX, double blockZ, int radiusBlocks, long seed,
                                               ProfileSampler sampler) {
        return fromField(ParamField.sampleProfileInBlocks(blockX, blockZ, radiusBlocks, seed,
                (x, z, ignoredSeed) -> toField(sampler.sample(x, z))));
    }

    private static ParamField.Sample toField(Sample sample) {
        return new ParamField.Sample(new double[]{sample.baseHeight(), sample.amplitude(),
                sample.ridgeStrength(), sample.ridgeSharpness()}, sample.transitionRadius(), sample.transitionFalloff());
    }

    private static Sample fromField(ParamField.Sample sample) {
        return new Sample(sample.value(0), sample.value(1), sample.value(2), sample.value(3),
                sample.transitionRadius(), sample.transitionFalloff());
    }

    @FunctionalInterface
    public interface PixelSampler {
        double sample(int pixelX, int pixelZ);
    }

    @FunctionalInterface
    public interface ProfileSampler {
        Sample sample(int pixelX, int pixelZ);
    }

    public record Sample(double baseHeight, double amplitude, double ridgeStrength, double ridgeSharpness,
                         double transitionRadius, double transitionFalloff) {
        public Sample(double baseHeight, double amplitude, double ridgeStrength, double ridgeSharpness) {
            this(baseHeight, amplitude, ridgeStrength, ridgeSharpness, 1.0, 2.0);
        }
    }
}