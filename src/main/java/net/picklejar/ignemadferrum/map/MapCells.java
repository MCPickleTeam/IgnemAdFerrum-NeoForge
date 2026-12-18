package net.picklejar.ignemadferrum.map;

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
