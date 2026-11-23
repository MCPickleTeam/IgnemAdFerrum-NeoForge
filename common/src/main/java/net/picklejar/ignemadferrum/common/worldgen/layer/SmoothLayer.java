package net.picklejar.ignemadferrum.common.worldgen.layer;

/**
 * Smooth layer that blends values from neighboring cells to reduce sharp boundaries.
 *
 * <p>Uses a 3x3 kernel to compute a weighted average of the parent layer values.
 */
public class SmoothLayer extends Layer {
    private final Layer parent;

    /**
     * Creates a smooth layer.
     *
     * @param seed   the world seed
     * @param parent the parent layer to smooth
     */
    public SmoothLayer(long seed, Layer parent) {
        super(seed);
        this.parent = parent;
    }

    @Override
    public int getValue(int x, int z) {
        // 3x3 kernel with center weight
        int[] weights = {1, 2, 1, 2, 4, 2, 1, 2, 1};
        int[] values = new int[9];
        int count = 0;

        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                values[count] = parent.getValue(x + dx, z + dz);
                count++;
            }
        }

        // Find the most common value (mode)
        int bestValue = values[4]; // center
        int bestWeight = 0;

        // Count occurrences weighted by kernel
        for (int i = 0; i < 9; i++) {
            int w = 0;
            for (int j = 0; j < 9; j++) {
                if (values[j] == values[i]) {
                    w += weights[j];
                }
            }
            if (w > bestWeight) {
                bestWeight = w;
                bestValue = values[i];
            }
        }

        return bestValue;
    }
}
