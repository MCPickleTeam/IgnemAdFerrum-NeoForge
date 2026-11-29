package net.picklejar.ignemadferrum.worldgen;

public final class TreeDensity {
    private TreeDensity() {
    }

    public static double atHeight(int surfaceY, int fullDensityBelowY, int zeroDensityAtY,
                                  double baseDensity, double noiseValue, double noiseStrength) {
        if (surfaceY >= zeroDensityAtY) {
            return 0.0;
        }
        double heightFactor = 1.0;
        if (surfaceY > fullDensityBelowY) {
            double progress = (double) (surfaceY - fullDensityBelowY) / (zeroDensityAtY - fullDensityBelowY);
            double smoothProgress = progress * progress * (3.0 - 2.0 * progress);
            heightFactor = 1.0 - smoothProgress;
        }
        double noiseFactor = Math.max(0.0, 1.0 + Math.max(-1.0, Math.min(1.0, noiseValue)) * noiseStrength);
        return Math.max(0.0, Math.min(1.0, baseDensity * heightFactor * noiseFactor));
    }

    public static boolean isGentleSlope(int surfaceY, int[] neighborHeights, int maxNeighborHeightDifference) {
        for (int neighborHeight : neighborHeights) {
            if (Math.abs(surfaceY - neighborHeight) > maxNeighborHeightDifference) {
                return false;
            }
        }
        return true;
    }
}