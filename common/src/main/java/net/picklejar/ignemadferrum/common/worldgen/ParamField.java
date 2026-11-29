package net.picklejar.ignemadferrum.common.worldgen;

public final class ParamField {
    private static final int BLOCK_SAMPLE_STEP = 16;

    private ParamField() {
    }

    public static double sample(double pixelX, double pixelZ, int radiusPixels, PixelSampler sampler) {
        return sampleProfile(pixelX, pixelZ, radiusPixels,
                (x, z) -> Sample.single(sampler.sample(x, z), 1.0, 2.0)).value(0);
    }

    public static Sample sampleProfile(double pixelX, double pixelZ, int radiusPixels, PixelProfileSampler sampler) {
        if (radiusPixels < 1) {
            throw new IllegalArgumentException("radiusPixels must be positive");
        }

        int minX = (int) Math.floor(pixelX) - radiusPixels;
        int maxX = (int) Math.ceil(pixelX) + radiusPixels;
        int minZ = (int) Math.floor(pixelZ) - radiusPixels;
        int maxZ = (int) Math.ceil(pixelZ) + radiusPixels;
        Sample first = null;
        double[] weightedValues = null;
        double totalWeight = 0.0;

        for (int z = minZ; z <= maxZ; z++) {
            double zWeight = pixelWeight(pixelZ - z, radiusPixels);
            if (zWeight == 0.0) {
                continue;
            }
            for (int x = minX; x <= maxX; x++) {
                double weight = pixelWeight(pixelX - x, radiusPixels) * zWeight;
                if (weight == 0.0) {
                    continue;
                }
                Sample sample = sampler.sample(x, z);
                if (first == null) {
                    first = sample;
                    weightedValues = new double[sample.size()];
                }
                requireSameSize(sample, weightedValues.length);
                for (int index = 0; index < weightedValues.length; index++) {
                    weightedValues[index] += sample.value(index) * weight;
                }
                totalWeight += weight;
            }
        }

        if (first == null) {
            throw new IllegalStateException("No profile samples fall within the requested radius");
        }
        for (int index = 0; index < weightedValues.length; index++) {
            weightedValues[index] /= totalWeight;
        }
        return new Sample(weightedValues, first.transitionRadius(), first.transitionFalloff());
    }

    public static Sample sampleProfileInBlocks(int blockX, int blockZ, int radiusBlocks, long seed,
                                               ProfileSampler sampler) {
        return sampleProfileInBlocks((double) blockX, blockZ, radiusBlocks, seed, sampler);
    }

    public static Sample sampleProfileInBlocks(double blockX, double blockZ, int radiusBlocks, long seed,
                                               ProfileSampler sampler) {
        if (radiusBlocks < 0) {
            throw new IllegalArgumentException("Invalid block-space blend radius");
        }

        Sample center = sampler.sample((int) Math.floor(blockX), (int) Math.floor(blockZ), seed);
        Accumulator accumulator = new Accumulator(center.size());
        int minX = Math.floorDiv((int) Math.floor(blockX - radiusBlocks - 8), BLOCK_SAMPLE_STEP)
                * BLOCK_SAMPLE_STEP + 8;
        int maxX = Math.floorDiv((int) Math.floor(blockX + radiusBlocks - 8), BLOCK_SAMPLE_STEP)
                * BLOCK_SAMPLE_STEP + 8;
        int minZ = Math.floorDiv((int) Math.floor(blockZ - radiusBlocks - 8), BLOCK_SAMPLE_STEP)
                * BLOCK_SAMPLE_STEP + 8;
        int maxZ = Math.floorDiv((int) Math.floor(blockZ + radiusBlocks - 8), BLOCK_SAMPLE_STEP)
                * BLOCK_SAMPLE_STEP + 8;
        for (int sampleZ = minZ; sampleZ <= maxZ; sampleZ += BLOCK_SAMPLE_STEP) {
            for (int sampleX = minX; sampleX <= maxX; sampleX += BLOCK_SAMPLE_STEP) {
                double distance = Math.hypot(sampleX - blockX, sampleZ - blockZ);
                if (distance <= radiusBlocks) {
                    accumulator.add(sampler.sample(sampleX, sampleZ, seed), distance);
                }
            }
        }

        if (accumulator.totalWeight == 0.0) {
            return center;
        }
        return accumulator.result(center);
    }

    private static void requireSameSize(Sample sample, int expectedSize) {
        if (sample.size() != expectedSize) {
            throw new IllegalArgumentException("All parameter profiles must have the same number of values");
        }
    }

    private static double pixelWeight(double distance, int radiusPixels) {
        double normalizedDistance = Math.abs(distance) / radiusPixels;
        if (normalizedDistance >= 1.0) {
            return 0.0;
        }
        double remaining = 1.0 - normalizedDistance * normalizedDistance;
        return remaining * remaining;
    }

    private static double blockWeight(double distance, double radius, double falloff) {
        if (distance == 0.0) {
            return 1.0;
        }
        if (radius <= 0.0 || distance >= radius) {
            return 0.0;
        }
        double remaining = 1.0 - distance * distance / (radius * radius);
        return Math.pow(remaining, falloff);
    }

    @FunctionalInterface
    public interface PixelSampler {
        double sample(int pixelX, int pixelZ);
    }

    @FunctionalInterface
    public interface PixelProfileSampler {
        Sample sample(int pixelX, int pixelZ);
    }

    @FunctionalInterface
    public interface ProfileSampler {
        Sample sample(int blockX, int blockZ, long seed);
    }

    public static final class Sample {
        private final double[] values;
        private final double transitionRadius;
        private final double transitionFalloff;

        public Sample(double[] values, double transitionRadius, double transitionFalloff) {
            if (values == null || values.length == 0 || !Double.isFinite(transitionRadius)
                    || transitionRadius < 0.0 || !Double.isFinite(transitionFalloff)
                    || transitionFalloff <= 0.0) {
                throw new IllegalArgumentException("Invalid parameter field sample");
            }
            this.values = values.clone();
            for (double value : this.values) {
                if (!Double.isFinite(value)) {
                    throw new IllegalArgumentException("Parameter field values must be finite");
                }
            }
            this.transitionRadius = transitionRadius;
            this.transitionFalloff = transitionFalloff;
        }

        public static Sample single(double value, double transitionRadius, double transitionFalloff) {
            return new Sample(new double[]{value}, transitionRadius, transitionFalloff);
        }

        public int size() {
            return values.length;
        }

        public double value(int index) {
            return values[index];
        }

        public double[] values() {
            return values.clone();
        }

        public double transitionRadius() {
            return transitionRadius;
        }

        public double transitionFalloff() {
            return transitionFalloff;
        }
    }

    private static final class Accumulator {
        private final double[] weightedValues;
        private double totalWeight;

        private Accumulator(int size) {
            weightedValues = new double[size];
        }

        private void add(Sample sample, double distance) {
            requireSameSize(sample, weightedValues.length);
            double weight = blockWeight(distance, sample.transitionRadius(), sample.transitionFalloff());
            for (int index = 0; index < weightedValues.length; index++) {
                weightedValues[index] += sample.value(index) * weight;
            }
            totalWeight += weight;
        }

        private Sample result(Sample center) {
            for (int index = 0; index < weightedValues.length; index++) {
                weightedValues[index] /= totalWeight;
            }
            return new Sample(weightedValues, center.transitionRadius(), center.transitionFalloff());
        }
    }
}