package net.picklejar.ignemadferrum.common.worldgen.palette;

import java.util.List;

/**
 * A single palette entry maps a color to a base biome with optional subtypes and variants.
 * Subtypes are noise-based biome variations; variants are chunk-level attributes.
 */
public record PaletteEntry(
        String biome,
        List<SubtypeEntry> subtypes,
        List<VariantEntry> variants,
        double variantChance
) {
    /**
     * Creates a palette entry.
     *
     * @param biome         the base biome identifier (e.g., "iaf:forest")
     * @param subtypes      noise-based biome subtypes with thresholds
     * @param variants      chunk-level variant attributes with weights
     * @param variantChance the probability (0-1) that a variant is applied to a chunk
     */
    public PaletteEntry {
        if (biome == null || biome.isBlank()) {
            throw new IllegalArgumentException("Palette biome must not be blank");
        }
        if (subtypes == null) {
            subtypes = List.of();
        }
        if (variants == null) {
            variants = List.of();
        }
        if (variantChance < 0.0 || variantChance > 1.0) {
            throw new IllegalArgumentException("variantChance must be between 0 and 1, got: " + variantChance);
        }
    }

    /**
     * Creates a palette entry with no subtypes or variants.
     */
    public static PaletteEntry of(String biome) {
        return new PaletteEntry(biome, List.of(), List.of(), 0.0);
    }
}
