package net.picklejar.ignemadferrum.common.worldgen.layer;

import net.picklejar.ignemadferrum.common.worldgen.noise.DeterministicNoise;
import net.picklejar.ignemadferrum.common.worldgen.palette.MapConfig;
import net.picklejar.ignemadferrum.common.worldgen.palette.PaletteEntry;

import java.util.List;
import java.util.Map;

/**
 * Subtype layer that uses noise to select biome subtypes based on thresholds.
 *
 * <p>For each palette entry with subtypes defined, the noise value determines
 * whether a subtype biome is used instead of the base biome.
 */
public class SubtypeLayer extends Layer {
    private final Layer parent;
    private final Map<Integer, PaletteEntry> palette;
    private final int noiseScale;

    /**
     * Creates a subtype layer.
     *
     * @param seed       the world seed
     * @param parent     the parent layer (provides palette indices)
     * @param palette    the full palette map for looking up subtypes
     * @param noiseScale the scale factor for noise sampling
     */
    public SubtypeLayer(long seed, Layer parent, Map<Integer, PaletteEntry> palette, int noiseScale) {
        super(seed);
        this.parent = parent;
        this.palette = palette;
        this.noiseScale = noiseScale;
    }

    @Override
    public int getValue(int x, int z) {
        int baseIndex = parent.getValue(x, z);
        if (baseIndex < 0 || !palette.containsKey(baseIndex)) {
            return baseIndex; // fallback or unknown
        }

        PaletteEntry entry = palette.get(baseIndex);
        if (entry.subtypes().isEmpty()) {
            return baseIndex; // no subtypes
        }

        // Get noise value for this position
        double noise = DeterministicNoise.getSmooth(
                getSeed(),
                (double) x / noiseScale,
                (double) z / noiseScale
        );

        // Check subtypes from highest threshold to lowest
        for (var subtype : entry.subtypes()) {
            if (noise > subtype.threshold()) {
                // Return subtype index: encode as positive offset from base
                // The BiomeSource will decode this to the actual biome
                return baseIndex | 0x80000000; // mark as subtype
            }
        }

        return baseIndex;
    }
}
