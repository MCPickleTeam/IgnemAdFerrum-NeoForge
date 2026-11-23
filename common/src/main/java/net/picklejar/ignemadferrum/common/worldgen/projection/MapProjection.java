package net.picklejar.ignemadferrum.common.worldgen.projection;

/**
 * Projects between world block coordinates and map pixel coordinates.
 *
 * <p>This is the single source of truth for pixel ↔ block mapping.
 * Future structures, waypoints, and factions will use this API.
 *
 * <p>This class has no Minecraft dependencies, so it lives in the common module.
 */
public class MapProjection {
    private final int scale;
    private final int originX;
    private final int originZ;
    private final int mapWidth;
    private final int mapHeight;

    /**
     * Creates a projection.
     *
     * @param scale     blocks per pixel (power of 2, e.g., 64)
     * @param originX   world X coordinate of the map origin (pixel 0)
     * @param originZ   world Z coordinate of the map origin (pixel 0)
     * @param mapWidth  width of the map image in pixels
     * @param mapHeight height of the map image in pixels
     */
    public MapProjection(int scale, int originX, int originZ, int mapWidth, int mapHeight) {
        if (scale <= 0 || (scale & (scale - 1)) != 0) {
            throw new IllegalArgumentException("scale must be a positive power of 2, got: " + scale);
        }
        if (mapWidth <= 0) {
            throw new IllegalArgumentException("mapWidth must be positive");
        }
        if (mapHeight <= 0) {
            throw new IllegalArgumentException("mapHeight must be positive");
        }
        this.scale = scale;
        this.originX = originX;
        this.originZ = originZ;
        this.mapWidth = mapWidth;
        this.mapHeight = mapHeight;
    }

    /**
     * Converts a world block X coordinate to a map pixel X coordinate.
     *
     * @param blockX the world block X coordinate
     * @return the map pixel X coordinate
     */
    public int blockToPixelX(int blockX) {
        return (blockX - originX) / scale;
    }

    /**
     * Converts a world block Z coordinate to a map pixel Z coordinate.
     *
     * @param blockZ the world block Z coordinate
     * @return the map pixel Z coordinate
     */
    public int blockToPixelZ(int blockZ) {
        return (blockZ - originZ) / scale;
    }

    /**
     * Converts a map pixel X coordinate to a world block X coordinate.
     *
     * @param pixelX the map pixel X coordinate
     * @return the world block X coordinate
     */
    public int pixelToBlockX(int pixelX) {
        return pixelX * scale + originX;
    }

    /**
     * Converts a map pixel Z coordinate to a world block Z coordinate.
     *
     * @param pixelZ the map pixel Z coordinate
     * @return the world block Z coordinate
     */
    public int pixelToBlockZ(int pixelZ) {
        return pixelZ * scale + originZ;
    }

    /**
     * Checks whether the given pixel coordinates are within the map bounds.
     *
     * @param pixelX the map pixel X coordinate
     * @param pixelZ the map pixel Z coordinate
     * @return true if the pixel is within the map
     */
    public boolean isInMapBounds(int pixelX, int pixelZ) {
        return pixelX >= 0 && pixelX < mapWidth && pixelZ >= 0 && pixelZ < mapHeight;
    }

    /**
     * @return the blocks-per-pixel scale factor
     */
    public int getScale() {
        return scale;
    }

    /**
     * @return the world X coordinate of the map origin
     */
    public int getOriginX() {
        return originX;
    }

    /**
     * @return the world Z coordinate of the map origin
     */
    public int getOriginZ() {
        return originZ;
    }

    /**
     * @return the map width in pixels
     */
    public int getMapWidth() {
        return mapWidth;
    }

    /**
     * @return the map height in pixels
     */
    public int getMapHeight() {
        return mapHeight;
    }
}
