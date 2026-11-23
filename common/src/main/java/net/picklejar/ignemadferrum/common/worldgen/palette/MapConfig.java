package net.picklejar.ignemadferrum.common.worldgen.palette;

import java.util.List;
import java.util.Map;

/**
 * Configuration for a map-driven world generation.
 * Contains the map path, palette mappings, noise settings, and projection parameters.
 *
 * <p>This class is data-only and has no Minecraft dependencies, so it lives in the common module.
 */
public record MapConfig(
        String map,
        int scalePower,
        int originX,
        int originZ,
        Map<Integer, PaletteEntry> palette,
        Map<Integer, PaletteEntry> riverPalette,
        String unknownColorPolicy,
        NoiseConfig noiseConfig
) {
    /**
     * Noise configuration for subtype, variant, and river layers.
     */
    public record NoiseConfig(
            int subtypeLayers,
            int variantCoarseScale,
            int variantFineScale,
            int riverErosionPasses
    ) {
        public NoiseConfig {
            if (subtypeLayers < 0) {
                throw new IllegalArgumentException("subtypeLayers must be non-negative");
            }
            if (variantCoarseScale <= 0) {
                throw new IllegalArgumentException("variantCoarseScale must be positive");
            }
            if (variantFineScale <= 0) {
                throw new IllegalArgumentException("variantFineScale must be positive");
            }
            if (riverErosionPasses < 0) {
                throw new IllegalArgumentException("riverErosionPasses must be non-negative");
            }
        }

        public static NoiseConfig defaults() {
            return new NoiseConfig(3, 128, 16, 2);
        }
    }

    /**
     * Creates a MapConfig with validation.
     *
     * @param map                 the resource identifier for the PNG map (e.g., "iaf:maps/TerralBiomepackMap3.png")
     * @param scalePower          the power-of-2 scale factor for map projection (e.g., 6 means 2^6 = 64 blocks per pixel)
     * @param originX             the world X coordinate of the map origin
     * @param originZ             the world Z coordinate of the map origin
     * @param palette             color ARGB int -> biome mapping
     * @param riverPalette        color ARGB int -> river biome mapping
     * @param unknownColorPolicy  policy for unknown colors: "ocean" or "error"
     * @param noiseConfig         noise layer configuration
     */
    public MapConfig {
        if (map == null || map.isBlank()) {
            throw new IllegalArgumentException("Map path must not be blank");
        }
        if (scalePower < 0 || scalePower > 16) {
            throw new IllegalArgumentException("scalePower must be between 0 and 16, got: " + scalePower);
        }
        if (palette == null || palette.isEmpty()) {
            throw new IllegalArgumentException("Palette must not be empty");
        }
        if (riverPalette == null) {
            riverPalette = Map.of();
        }
        if (unknownColorPolicy == null) {
            unknownColorPolicy = "ocean";
        }
        if (!unknownColorPolicy.equals("ocean") && !unknownColorPolicy.equals("error")) {
            throw new IllegalArgumentException("unknownColorPolicy must be 'ocean' or 'error', got: " + unknownColorPolicy);
        }
        if (noiseConfig == null) {
            noiseConfig = NoiseConfig.defaults();
        }
    }

    /**
     * Returns the blocks-per-pixel scale factor (2^scalePower).
     */
    public int scale() {
        return 1 << scalePower;
    }
}
