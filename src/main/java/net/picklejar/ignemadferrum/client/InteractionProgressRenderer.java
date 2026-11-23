package net.picklejar.ignemadferrum.client;

import java.util.Map;

/**
 * Client-side state for interaction progress.
 * Receives S2C packets and stores config flags + multipliers for TimerResolver.
 * No client API dependencies — safe to reference from main source set.
 * 
 * The client uses the same TimerResolver as the server for the "intercept or not" decision.
 * Duration comes from ConfirmStartS2C, not computed locally.
 */
public class InteractionProgressRenderer {

    // Config synced from server
    private static boolean enabled = true;
    private static boolean holdToUse = true;
    private static boolean skipInCreative = true;
    private static double globalMultiplier = 1.0;
    private static Map<String, Double> classMultipliers = Map.of();
    private static Map<String, Double> targetMultipliers = Map.of();

    // Animation state
    private static boolean isActive = false;
    private static int durationTicks = 0;
    private static long startTick = 0;
    private static float currentProgress = 0.0f;

    /**
     * Sync config from server. Updates flags and multipliers for TimerResolver.
     */
    public static void syncConfig(boolean enabled, boolean holdToUse, boolean skipInCreative,
                                   double globalMultiplier,
                                   Map<String, Double> classMultipliers,
                                   Map<String, Double> targetMultipliers) {
        InteractionProgressRenderer.enabled = enabled;
        InteractionProgressRenderer.holdToUse = holdToUse;
        InteractionProgressRenderer.skipInCreative = skipInCreative;
        InteractionProgressRenderer.globalMultiplier = globalMultiplier;
        InteractionProgressRenderer.classMultipliers = classMultipliers;
        InteractionProgressRenderer.targetMultipliers = targetMultipliers;

        // Apply multipliers to the shared TimerResolver instance
        var resolver = net.picklejar.ignemadferrum.timing.model.TimerResolver.instance();
        resolver.setGlobalMultiplier(globalMultiplier);
        for (Map.Entry<String, Double> entry : classMultipliers.entrySet()) {
            resolver.setClassMultiplier(entry.getKey(), entry.getValue());
        }
        for (Map.Entry<String, Double> entry : targetMultipliers.entrySet()) {
            resolver.setTargetMultiplier(entry.getKey(), entry.getValue());
        }
    }

    public static void confirmStart(int durationTicks, long serverStartTick) {
        isActive = true;
        InteractionProgressRenderer.durationTicks = durationTicks;
        startTick = serverStartTick; // use server's start tick for accurate progress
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

    public static long getStartTick() {
        return startTick;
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

    public static double getGlobalMultiplier() {
        return globalMultiplier;
    }

    public static Map<String, Double> getClassMultipliers() {
        return classMultipliers;
    }

    public static Map<String, Double> getTargetMultipliers() {
        return targetMultipliers;
    }
}
