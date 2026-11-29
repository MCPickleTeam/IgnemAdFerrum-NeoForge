package net.picklejar.ignemadferrum.common.worldgen;

public final class ColumnSlope {
    private ColumnSlope() {
    }

    public static double lowestNeighborHeight(int blockX, int blockZ, HeightSampler heightSampler) {
        return Math.min(Math.min(heightSampler.heightAt(blockX - 1, blockZ), heightSampler.heightAt(blockX + 1, blockZ)),
                Math.min(heightSampler.heightAt(blockX, blockZ - 1), heightSampler.heightAt(blockX, blockZ + 1)));
    }

    public static boolean isWithinNeighborHeightDifference(int blockX, int blockZ, double height,
                                                            double maxDifference, HeightSampler heightSampler) {
        return Math.abs(height - heightSampler.heightAt(blockX - 1, blockZ)) <= maxDifference
                && Math.abs(height - heightSampler.heightAt(blockX + 1, blockZ)) <= maxDifference
                && Math.abs(height - heightSampler.heightAt(blockX, blockZ - 1)) <= maxDifference
                && Math.abs(height - heightSampler.heightAt(blockX, blockZ + 1)) <= maxDifference;
    }

    @FunctionalInterface
    public interface HeightSampler {
        double heightAt(int blockX, int blockZ);
    }
}