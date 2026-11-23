package net.picklejar.ignemadferrum.common.worldgen.palette;

import java.util.List;

/**
 * A subtype entry defines a noise-based biome variant for a palette color.
 * When the noise value exceeds the threshold, this subtype biome is used instead of the base biome.
 */
public record SubtypeEntry(
        String biome,
        double threshold
) {
    /**
     * Creates a subtype entry.
     *
     * @param biome     the biome identifier (e.g., "iaf:forest_dense")
     * @param threshold the noise threshold; values above this use this subtype
     */
    public SubtypeEntry {
        if (biome == null || biome.isBlank()) {
            throw new IllegalArgumentException("Subtype biome must not be blank");
        }
    }
}
