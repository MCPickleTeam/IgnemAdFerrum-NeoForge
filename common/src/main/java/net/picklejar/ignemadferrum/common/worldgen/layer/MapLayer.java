package net.picklejar.ignemadferrum.common.worldgen.layer;

import net.picklejar.ignemadferrum.common.worldgen.palette.MapConfig;
import net.picklejar.ignemadferrum.common.worldgen.projection.MapProjection;

/**
 * The base layer that reads pixel colors from the map image and returns palette indices.
 *
 * <p>Each pixel color is mapped to a palette entry index. Out-of-bounds pixels return -1 (fallback).
 */
public class MapLayer extends Layer {
    private final MapProjection projection;
    private final int[] mapData;
    private final int mapWidth;
    private final int mapHeight;
    private final MapConfig config;
    // Cached palette keys list for fast index lookup
    private final java.util.List<Integer> paletteKeys;

    /**
     * Creates a map layer.
     *
     * @param seed     the world seed
     * @param projection the pixel ↔ block projection
     * @param mapData  the map pixel data as ARGB integers, indexed as [y * width + x]
     * @param mapWidth the map width in pixels
     * @param mapHeight the map height in pixels
     * @param config   the map configuration with palette
     */
    public MapLayer(long seed, MapProjection projection, int[] mapData, int mapWidth, int mapHeight, MapConfig config) {
        super(seed);
        this.projection = projection;
        this.mapData = mapData;
        this.mapWidth = mapWidth;
        this.mapHeight = mapHeight;
        this.config = config;
        this.paletteKeys = new java.util.ArrayList<>(config.palette().keySet());
    }

    @Override
    public int getValue(int x, int z) {
        int pixelX = projection.blockToPixelX(x);
        int pixelZ = projection.blockToPixelZ(z);

        if (!projection.isInMapBounds(pixelX, pixelZ)) {
            return -1; // out of bounds — fallback biome
        }

        int color = mapData[pixelZ * mapWidth + pixelX];

        // Check river palette first
        if (config.riverPalette().containsKey(color)) {
            // Return negative index for river to distinguish from normal palette
            return -1000;
        }

        // Check main palette using cached keys list
        int idx = paletteKeys.indexOf(color);
        if (idx >= 0) {
            return idx;
        }

        // Unknown color
        return -1;
    }

    /**
     * Gets the raw color at the given pixel coordinates.
     *
     * @param pixelX the pixel X
     * @param pixelZ the pixel Z
     * @return the ARGB color int, or -1 if out of bounds
     */
    public int getColorAtPixel(int pixelX, int pixelZ) {
        if (!projection.isInMapBounds(pixelX, pixelZ)) {
            return -1;
        }
        return mapData[pixelZ * mapWidth + pixelX];
    }
}
