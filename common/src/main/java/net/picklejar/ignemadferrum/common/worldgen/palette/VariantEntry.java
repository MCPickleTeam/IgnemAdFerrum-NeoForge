package net.picklejar.ignemadferrum.common.worldgen.palette;

/**
 * A variant entry defines a chunk-level attribute (not a separate biome) for a palette color.
 * Variants are selected based on noise values and weights.
 */
public record VariantEntry(
        String id,
        int weight
) {
    /**
     * Creates a variant entry.
     *
     * @param id     the variant identifier (e.g., "iaf:variant_flowers")
     * @param weight the selection weight; higher values are more likely
     */
    public VariantEntry {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Variant id must not be blank");
        }
        if (weight <= 0) {
            throw new IllegalArgumentException("Variant weight must be positive, got: " + weight);
        }
    }
}
