package dev.theroer.datacraft.common.spec;

/**
 * Describes ore generation defaults used by worldgen and datagen.
 */
public record WorldgenSettings(String featureName, Defaults defaults, boolean enabled) {
    public static WorldgenSettings of(String featureName, int veinsPerChunk, int veinSize, int minY, int maxY) {
        return new WorldgenSettings(featureName, new Defaults(veinsPerChunk, veinSize, minY, maxY), true);
    }

    public static WorldgenSettings disabled(String featureName) {
        return new WorldgenSettings(featureName, new Defaults(0, 0, 0, 0), false);
    }

    public record Defaults(int veinsPerChunk, int veinSize, int minY, int maxY) {
    }
}
