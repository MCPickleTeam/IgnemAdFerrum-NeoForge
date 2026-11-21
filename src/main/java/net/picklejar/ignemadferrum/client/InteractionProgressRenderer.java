package net.picklejar.ignemadferrum.client;

import java.util.Map;

/**
 * Client-side state for interaction progress.
 * Receives S2C packets and stores config + animation state.
 * No client API dependencies — safe to reference from main source set.
 */
public class InteractionProgressRenderer {

    // Config synced from server
    private static boolean enabled = true;
    private static boolean holdToUse = true;
    private static boolean skipInCreative = true;
    private static Map<String, Integer> blockDurations = Map.of();
    private static Map<String, Integer> entityDurations = Map.of();

    // Animation state
    private static boolean isActive = false;
    private static int durationTicks = 0;
    private static long startTick = 0;
    private static float currentProgress = 0.0f;

    public static void syncConfig(boolean enabled, boolean holdToUse, boolean skipInCreative,
                                   Map<String, Integer> blockDurations, Map<String, Integer> entityDurations) {
        InteractionProgressRenderer.enabled = enabled;
        InteractionProgressRenderer.holdToUse = holdToUse;
        InteractionProgressRenderer.skipInCreative = skipInCreative;
        InteractionProgressRenderer.blockDurations = blockDurations;
        InteractionProgressRenderer.entityDurations = entityDurations;
    }

    public static void confirmStart(int durationTicks) {
        isActive = true;
        InteractionProgressRenderer.durationTicks = durationTicks;
        startTick = 0; // will be set by client tick handler
        currentProgress = 0.0f;
    }

    /**
     * Set the start tick for client-side progress calculation.
     * Called from client code when ConfirmStartS2C is received.
     */
    public static void setClientStartTick(long tick) {
        startTick = tick;
    }

    public static void confirmCancel() {
        isActive = false;
        currentProgress = 0.0f;
    }

    public static void confirmComplete() {
        isActive = false;
        currentProgress = 0.0f;
    }

    public static void setStartTick(long tick) {
        startTick = tick;
    }

    public static void setProgress(float progress) {
        currentProgress = progress;
    }

    public static boolean isActive() {
        return isActive;
    }

    public static float getProgress() {
        return currentProgress;
    }

    public static int getDurationTicks() {
        return durationTicks;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean isHoldToUse() {
        return holdToUse;
    }

    public static boolean isSkipInCreative() {
        return skipInCreative;
    }

    public static Map<String, Integer> getBlockDurations() {
        return blockDurations;
    }

    /**
     * Check if a block has timing enabled (from synced config).
     * Returns true if duration > 0. Returns false if not listed, 0, or -1 (exempt).
     */
    public static boolean isTimedBlock(String blockId) {
        Integer duration = blockDurations.get(blockId);
        return duration != null && duration > 0;
    }

    /**
     * Check if a block is explicitly exempt (vanilla behavior, not processed at all).
     * Returns true if duration == -1.
     */
    public static boolean isExemptBlock(String blockId) {
        Integer duration = blockDurations.get(blockId);
        return duration != null && duration == -1;
    }

    /**
     * Get duration for a block from synced config.
     * Returns 0 if not listed, 0, or -1 (exempt).
     */
    public static int getBlockDuration(String blockId) {
        Integer raw = blockDurations.get(blockId);
        if (raw == null || raw <= 0) {
            return 0;
        }
        return raw;
    }

    public static Map<String, Integer> getEntityDurations() {
        return entityDurations;
    }

    /**
     * Check if an entity has timing enabled (from synced config).
     */
    public static boolean isTimedEntity(String entityType) {
        Integer duration = entityDurations.get(entityType);
        return duration != null && duration > 0;
    }

    /**
     * Get duration for an entity from synced config.
     * Returns 0 if not listed, 0, or -1 (exempt).
     */
    public static int getEntityDuration(String entityType) {
        Integer raw = entityDurations.get(entityType);
        if (raw == null || raw <= 0) {
            return 0;
        }
        return raw;
    }
}
