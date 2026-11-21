package dev.theroer.datacraft.common.data;

/**
 * Factory for custom overlay hosts without modifying the enum.
 */
public final class OverlayHosts {
    private OverlayHosts() {}

    public static OverlayHostSpec custom(String prefix, String baseBlockId, String baseTexture, String targetTag) {
        return new CustomOverlayHost(prefix, baseBlockId, baseTexture, targetTag);
    }

    private record CustomOverlayHost(String prefix, String baseBlockId, String baseTexture, String targetTag)
            implements OverlayHostSpec {
        CustomOverlayHost {
            if (prefix == null) prefix = "";
            if (baseBlockId == null || baseBlockId.isBlank()) {
                throw new IllegalArgumentException("baseBlockId must not be null/blank");
            }
            if (baseTexture == null || baseTexture.isBlank()) {
                throw new IllegalArgumentException("baseTexture must not be null/blank");
            }
            if (targetTag == null || targetTag.isBlank()) {
                throw new IllegalArgumentException("targetTag must not be null/blank");
            }
        }
    }
}
