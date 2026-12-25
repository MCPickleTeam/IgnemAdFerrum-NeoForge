package net.picklejar.ignemadferrum.common.worldgen;

import java.util.Arrays;

public final class Groves {
    private static final double WIDE = 46.0;
    private static final double SMALL = 15.0;
    private static final double DETAIL = 0.55;
    private static final double THICKET = 18.0;
    private static final double LEAST = 0.05;
    private static final double MOST = 0.93;
    private static final double EDGE = 0.12;
    private static final int SAMPLES = 4096;
    private static final double[] SPREAD = spread();

    private Groves() {
    }

    public static double share(double density) {
        return Math.clamp(density / THICKET, LEAST, MOST);
    }

    public static boolean grows(long seed, double x, double z, double share, double chance) {
        return rank(noise(seed, x, z)) < share + (chance - 0.5) * EDGE;
    }

    private static double noise(long seed, double x, double z) {
        return GradientNoise.sample(seed, x / WIDE, z / WIDE) + DETAIL * GradientNoise.sample(~seed, x / SMALL, z / SMALL);
    }

    private static double rank(double value) {
        int at = Arrays.binarySearch(SPREAD, value);
        return (at < 0 ? ~at : at) / (double) SAMPLES;
    }

    private static double[] spread() {
        double[] found = new double[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            found[i] = noise(1L, (i % 64) * 37.3, (i / 64) * 41.7);
        }
        Arrays.sort(found);
        return found;
    }
}
