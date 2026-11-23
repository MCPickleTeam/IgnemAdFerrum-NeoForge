package net.picklejar.ignemadferrum.common.worldgen.layer;

import net.picklejar.ignemadferrum.common.worldgen.palette.MapConfig;
import net.picklejar.ignemadferrum.common.worldgen.palette.PaletteEntry;
import net.picklejar.ignemadferrum.common.worldgen.projection.MapProjection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The main layer pipeline that chains all generation layers together.
 *
 * <p>Pipeline order:
 * 1. MapLayer — base biome from map pixels
 * 2. ZoomLayer — zoom variation
 * 3. SmoothLayer — boundary smoothing
 * 4. SubtypeLayer — noise-based biome subtypes
 * 5. VariantLayer — chunk-level variant attributes
 * 6. RiverLayer — river detection
 *
 * <p>Each layer is stateless and deterministic based on the seed.
 */
public class LayerPipeline {
    private final MapLayer mapLayer;
    private final Layer biomeLayer;
    private final VariantLayer variantLayer;
    private final RiverLayer riverLayer;
    private final MapConfig config;
    private final MapProjection projection;

    /**
     * Builds the layer pipeline from configuration and map data.
     *
     * @param seed     the world seed
     * @param config   the map configuration
     * @param projection the pixel ↔ block projection
     * @param mapData  the map pixel data as ARGB integers
     * @param mapWidth the map width in pixels
     * @param mapHeight the map height in pixels
     */
    public LayerPipeline(long seed, MapConfig config, MapProjection projection,
                         int[] mapData, int mapWidth, int mapHeight) {
        this.config = config;
        this.projection = projection;

        // Step 1: Map layer — reads pixels
        mapLayer = new MapLayer(seed, projection, mapData, mapWidth, mapHeight, config);

        // Step 2: Zoom layer — adds variation
        Layer layer = new ZoomLayer(seed + 1, mapLayer, 2);

        // Step 3: Smooth layer — softens boundaries
        layer = new SmoothLayer(seed + 2, layer);

        // Step 4: Subtype layer — noise-based biome subtypes
        int noiseScale = config.noiseConfig().variantCoarseScale();
        layer = new SubtypeLayer(seed + 3, layer, config.palette(), noiseScale);

        // Step 5: Variant layer — chunk-level attributes
        variantLayer = new VariantLayer(
                seed + 4, layer, config.palette(),
                config.noiseConfig().variantCoarseScale(),
                config.noiseConfig().variantFineScale()
        );

        // Step 6: River layer
        riverLayer = new RiverLayer(
                seed + 5, layer, projection, mapData,
                mapWidth, mapHeight,
                config.noiseConfig().riverErosionPasses()
        );

        this.biomeLayer = layer;
    }

    /**
     * Gets the biome palette index at the given world coordinates.
     *
     * @param x the world X coordinate
     * @param z the world Z coordinate
     * @return the palette index (>= 0), or -1 for fallback
     */
    public int getBiomeIndex(int x, int z) {
        return biomeLayer.getValue(x, z);
    }

    /**
     * Gets the variant index at the given world coordinates.
     *
     * @param x the world X coordinate
     * @param z the world Z coordinate
     * @return the variant index (0 = no variant, 1+ = variant)
     */
    public int getVariantIndex(int x, int z) {
        return variantLayer.getValue(x, z);
    }

    /**
     * Checks if the given world coordinates are in a river.
     *
     * @param x the world X coordinate
     * @param z the world Z coordinate
     * @return true if this position is a river
     */
    public boolean isRiver(int x, int z) {
        return riverLayer.getValue(x, z) > 0;
    }

    /**
     * @return the map configuration
     */
    public MapConfig getConfig() {
        return config;
    }

    /**
     * @return the map projection
     */
    public MapProjection getProjection() {
        return projection;
    }

    /**
     * @return the base map layer
     */
    public MapLayer getMapLayer() {
        return mapLayer;
    }
}
