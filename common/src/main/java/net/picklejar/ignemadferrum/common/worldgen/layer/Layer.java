package net.picklejar.ignemadferrum.common.worldgen.layer;

import net.picklejar.ignemadferrum.common.worldgen.palette.MapConfig;
import net.picklejar.ignemadferrum.common.worldgen.palette.PaletteEntry;
import net.picklejar.ignemadferrum.common.worldgen.projection.MapProjection;

import java.util.Map;

/**
 * Base layer in the world generation pipeline.
 * Each layer takes integer values at coordinates and produces new integer values.
 *
 * <p>Layers are stateless and deterministic: the same seed and coordinates always produce the same result.
 */
public abstract class Layer {
    private final long seed;

    protected Layer(long seed) {
        this.seed = seed;
    }

    /**
     * Gets the value at the given coordinates.
     *
     * @param x the X coordinate
     * @param z the Z coordinate
     * @return the layer value at (x, z)
     */
    public abstract int getValue(int x, int z);

    /**
     * @return the seed used by this layer
     */
    public long getSeed() {
        return seed;
    }
}
