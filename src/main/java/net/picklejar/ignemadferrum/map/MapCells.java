package net.picklejar.ignemadferrum.map;

/**
 * The fog-of-war grid of the world map: a cell is {@link #CELL_PIXELS} map pixels square; walking uncovers a disc of
 * {@link #REVEAL_RADIUS_CELLS} cells. A cell is known by its key: its column in the low 16 bits, its row above them.
 */
public final class MapCells {
    public static final int CELL_PIXELS = 2;
    public static final int REVEAL_RADIUS_CELLS = 2;

    private MapCells() {
    }

    public static int key(int cellX, int cellZ) {
        return (cellZ << 16) | cellX;
    }

    public static int x(int key) {
        return key & 0xFFFF;
    }

    public static int z(int key) {
        return key >>> 16;
    }
}
