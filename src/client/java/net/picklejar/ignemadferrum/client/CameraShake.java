package net.picklejar.ignemadferrum.client;

import net.neoforged.neoforge.client.event.ViewportEvent;

/** A jolt of the view when a blow lands, is blocked or is taken: brief, sharp, fading. */
public final class CameraShake {
    private static final long LENGTH_MS = 260;
    private static float strength;
    private static long startMs;

    private CameraShake() {
    }

    /** Shakes the view by about this many degrees (the stronger of a running and a new jolt wins). */
    public static void kick(float degrees) {
        long now = System.currentTimeMillis();
        float left = current(now);
        if (degrees >= left) {
            strength = degrees;
            startMs = now;
        }
    }

    private static float current(long now) {
        long elapsed = now - startMs;
        return elapsed >= LENGTH_MS ? 0 : strength * (1 - elapsed / (float) LENGTH_MS);
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long now = System.currentTimeMillis();
        float amount = current(now);
        if (amount <= 0) {
            return;
        }
        double t = (now - startMs) / 1000.0;
        event.setRoll(event.getRoll() + (float) (Math.sin(t * 55) * amount));
        event.setPitch(event.getPitch() + (float) (Math.sin(t * 40 + 1) * amount * 0.5));
    }
}
