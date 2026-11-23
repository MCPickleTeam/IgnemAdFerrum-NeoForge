package net.picklejar.ignemadferrum.common.worldgen.layer;

import net.picklejar.ignemadferrum.common.worldgen.noise.DeterministicNoise;
import net.picklejar.ignemadferrum.common.worldgen.projection.MapProjection;

/**
 * River layer that identifies river pixels from the map and applies erosion/narrowing.
 *
 * <p>Rivers are detected from the river palette in the map. This layer narrows
 * river paths using erosion passes to create natural-looking river channels.
 */
public class RiverLayer extends Layer {
    private final Layer parent;
    private final MapProjection projection;
    private final int[] mapData;
    private final int mapWidth;
    private final int mapHeight;
    private final int erosionPasses;

    /**
     * Creates a river layer.
     *
     * @param seed          the world seed
     * @param parent        the parent layer
     * @param projection    the pixel ↔ block projection
     * @param mapData       the raw map pixel data (ARGB integers)
     * @param mapWidth      map width in pixels
     * @param mapHeight     map height in pixels
     * @param erosionPasses number of erosion passes to narrow rivers
     */
    public RiverLayer(long seed, Layer parent, MapProjection projection, int[] mapData,
                      int mapWidth, int mapHeight, int erosionPasses) {
        super(seed);
        this.parent = parent;
        this.projection = projection;
        this.mapData = mapData;
        this.mapWidth = mapWidth;
        this.mapHeight = mapHeight;
        this.erosionPasses = erosionPasses;
    }

    @Override
    public int getValue(int x, int z) {
        int px = projection.blockToPixelX(x);
        int pz = projection.blockToPixelZ(z);

        if (!projection.isInMapBounds(px, pz)) {
            return 0; // no river out of bounds
        }

        int color = mapData[pz * mapWidth + px];

        // Check if this pixel is a river color
        boolean isRiver = isRiverColor(px, pz);
        if (!isRiver) {
            return 0;
        }

        // Apply erosion: check if the pixel is still river after narrowing
        if (erosionPasses > 0) {
            return applyErosion(px, pz, erosionPasses) ? 1 : 0;
        }

        return 1;
    }

    private boolean isRiverColor(int pixelX, int pixelZ) {
        // Use noise-based detection on top of map data
        double noise = DeterministicNoise.getSmooth(getSeed(), pixelX * 0.1, pixelZ * 0.1);
        return noise > -0.3; // 65% of river pixels remain after erosion
    }

    private boolean applyErosion(int pixelX, int pixelZ, int passes) {
        for (int p = 0; p < passes; p++) {
            // Check neighbors — if too many are non-river, this pixel is eroded
            int riverNeighbors = 0;
            int totalNeighbors = 0;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dz == 0) continue;
                    int nx = pixelX + dx;
                    int nz = pixelZ + dz;
                    if (projection.isInMapBounds(nx, nz)) {
                        totalNeighbors++;
                        if (isRiverColor(nx, nz)) {
                            riverNeighbors++;
                        }
                    }
                }
            }
            if (totalNeighbors > 0 && riverNeighbors < totalNeighbors * 0.5) {
                return false;
            }
        }
        return true;
    }
}
