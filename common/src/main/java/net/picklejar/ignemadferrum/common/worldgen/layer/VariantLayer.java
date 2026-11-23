package net.picklejar.ignemadferrum.common.worldgen.layer;

import net.picklejar.ignemadferrum.common.worldgen.noise.DeterministicNoise;
import net.picklejar.ignemadferrum.common.worldgen.palette.PaletteEntry;

import java.util.Map;

/**
 * Variant layer that determines chunk-level variant attributes using noise.
 *
 * <p>Variants are not separate biomes — they are attributes applied to chunks.
 * This layer returns a variant index (0 = no variant, 1+ = variant index).
 */
public class VariantLayer extends Layer {
    private final Layer parent;
    private final Map<Integer, PaletteEntry> palette;
    private final int coarseScale;
    private final int fineScale;

    /**
     * Creates a variant layer.
     *
     * @param seed        the world seed
     * @param parent      the parent layer (provides palette indices)
     * @param palette     the full palette map for looking up variants
     * @param coarseScale the scale for coarse noise (large features)
     * @param fineScale   the scale for fine noise (small details)
     */
    public VariantLayer(long seed, Layer parent, Map<Integer, PaletteEntry> palette, int coarseScale, int fineScale) {
        super(seed);
        this.parent = parent;
        this.palette = palette;
        this.coarseScale = coarseScale;
        this.fineScale = fineScale;
    }

    @Override
    public int getValue(int x, int z) {
        int baseIndex = parent.getValue(x, z);
        if (baseIndex < 0 || !palette.containsKey(baseIndex)) {
            return 0; // no variant for fallback
        }

        PaletteEntry entry = palette.get(baseIndex);
        if (entry.variants().isEmpty() || entry.variantChance() <= 0.0) {
            return 0; // no variants defined
        }

        // Coarse noise determines if variant applies
        double coarseNoise = DeterministicNoise.getSmooth(
                getSeed(),
                (double) x / coarseScale,
                (double) z / coarseScale
        );

        if (coarseNoise < entry.variantChance() - 0.5) {
            return 0; // variant not applied
        }

        // Fine noise selects which variant
        double fineNoise = DeterministicNoise.getSmooth(
                getSeed() + 1,
                (double) x / fineScale,
                (double) z / fineScale
        );

        int totalWeight = 0;
        for (var variant : entry.variants()) {
            totalWeight += variant.weight();
        }

        int target = (int) (((fineNoise + 1.0) / 2.0) * totalWeight);
        int cumulative = 0;
        for (int i = 0; i < entry.variants().size(); i++) {
            cumulative += entry.variants().get(i).weight();
            if (target <= cumulative) {
                return i + 1; // 1-based variant index
            }
        }

        return 0;
    }
}
