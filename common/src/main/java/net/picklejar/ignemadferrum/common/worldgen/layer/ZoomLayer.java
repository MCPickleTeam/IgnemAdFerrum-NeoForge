package net.picklejar.ignemadferrum.common.worldgen.layer;

import net.picklejar.ignemadferrum.common.worldgen.noise.DeterministicNoise;

/**
 * Zoom layer that adds variation at smaller scales using deterministic noise.
 *
 * <p>When zoom > 1, the layer samples the parent at a coarser resolution and uses
 * noise to pick values from neighboring cells, creating natural-looking boundaries.
 */
public class ZoomLayer extends Layer {
    private final Layer parent;
    private final int zoom;

    /**
     * Creates a zoom layer.
     *
     * @param seed the world seed
     * @param parent the parent layer to sample
     * @param zoom the zoom factor (2 = half resolution, 3 = third resolution, etc.)
     */
    public ZoomLayer(long seed, Layer parent, int zoom) {
        super(seed);
        this.parent = parent;
        this.zoom = zoom;
        if (zoom < 1) {
            throw new IllegalArgumentException("zoom must be >= 1");
        }
    }

    @Override
    public int getValue(int x, int z) {
        if (zoom == 1) {
            return parent.getValue(x, z);
        }

        int parentX = x / zoom;
        int parentZ = z / zoom;

        // Use noise to determine which neighboring cell to sample
        double noise = DeterministicNoise.get(getSeed(), parentX, parentZ);
        int offset = (int) ((noise + 1.0) * 0.5 * 2) % 2; // 0 or 1

        int sampleX = parentX * zoom + (offset > 0 ? 1 : 0);
        int sampleZ = parentZ * zoom + (offset > 0 ? 0 : 1);

        return parent.getValue(sampleX, sampleZ);
    }
}
