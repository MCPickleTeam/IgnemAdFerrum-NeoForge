package dev.theroer.datacraft.common.spec;

import java.util.Optional;

/**
 * Describes texture animation: either a folder of frames or a prepared sprite.
 */
public record AnimationSpec(String textureFolder, Optional<Integer> frameTime, boolean interpolate) {
    public static AnimationSpec folder(String folder) {
        return new AnimationSpec(folder, Optional.empty(), false);
    }

    public AnimationSpec withFrameTime(int frameTimeTicks) {
        return new AnimationSpec(textureFolder, Optional.of(frameTimeTicks), interpolate);
    }

    public AnimationSpec interpolated(boolean enabled) {
        return new AnimationSpec(textureFolder, frameTime, enabled);
    }
}
