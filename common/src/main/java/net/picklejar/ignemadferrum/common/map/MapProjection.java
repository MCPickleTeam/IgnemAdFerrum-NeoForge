package net.picklejar.ignemadferrum.common.map;

public class MapProjection {
    private final int scale;
    private final int originX;
    private final int originZ;
    private final int mapWidth;
    private final int mapHeight;

    public MapProjection(int scale, int originX, int originZ, int mapWidth, int mapHeight) {
        if (scale <= 0 || (scale & (scale - 1)) != 0) {
            throw new IllegalArgumentException("scale must be a positive power of 2, got: " + scale);
        }
        if (mapWidth <= 0 || mapHeight <= 0) {
            throw new IllegalArgumentException("map dimensions must be positive");
        }
        this.scale = scale;
        this.originX = originX;
        this.originZ = originZ;
        this.mapWidth = mapWidth;
        this.mapHeight = mapHeight;
    }

    public int blockToPixelX(int blockX) {
        return Math.floorDiv(blockX - originX, scale);
    }

    public int blockToPixelZ(int blockZ) {
        return Math.floorDiv(blockZ - originZ, scale);
    }

    public int pixelToBlockX(int pixelX) {
        return pixelX * scale + originX;
    }

    public int pixelToBlockZ(int pixelZ) {
        return pixelZ * scale + originZ;
    }

    public boolean isInMapBounds(int pixelX, int pixelZ) {
        return pixelX >= 0 && pixelX < mapWidth && pixelZ >= 0 && pixelZ < mapHeight;
    }

    public int getScale() {
        return scale;
    }

    public int getOriginX() {
        return originX;
    }

    public int getOriginZ() {
        return originZ;
    }

    public int getMapWidth() {
        return mapWidth;
    }

    public int getMapHeight() {
        return mapHeight;
    }
}