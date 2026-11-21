package dev.theroer.datacraft.common.data;

/**
 * Describes a host block for ore overlays (base block, texture, target tag).
 */
public interface OverlayHostSpec {
    String prefix();

    String baseBlockId();

    String baseTexture();

    String targetTag();

    default String applyToName(String baseName) {
        return prefix().isEmpty() ? baseName : prefix() + baseName;
    }
}
