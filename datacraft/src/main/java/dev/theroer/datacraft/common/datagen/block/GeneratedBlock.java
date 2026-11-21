package dev.theroer.datacraft.common.datagen.block;

import dev.theroer.datacraft.common.data.OverlayHostSpec;
import dev.theroer.datacraft.common.spec.BlockEntry;

/**
 * Represents a single generated block variant (per host).
 * For derived shapes (slab, stairs, door, etc.), shape can be overridden.
 */
public class GeneratedBlock {
    private final BlockEntry entry;
    private final String name;
    private final String texture;
    private final OverlayHostSpec host;
    private final dev.theroer.datacraft.common.spec.BlockEntry.BlockShape shape;

    public GeneratedBlock(BlockEntry entry, String name, String texture, OverlayHostSpec host) {
        this(entry, name, texture, host, null);
    }

    public GeneratedBlock(BlockEntry entry, String name, String texture, OverlayHostSpec host,
                          dev.theroer.datacraft.common.spec.BlockEntry.BlockShape overrideShape) {
        this.entry = entry;
        this.name = name;
        this.texture = texture;
        this.host = host;
        this.shape = overrideShape != null ? overrideShape : entry.shape();
    }

    public BlockEntry entry() { return entry; }
    public String name() { return name; }
    public String texture() { return texture; }
    public OverlayHostSpec host() { return host; }

    public dev.theroer.datacraft.common.spec.BlockEntry.BlockShape shape() {
        return shape;
    }

    public boolean usesOverlay() {
        return host != null;
    }
}
