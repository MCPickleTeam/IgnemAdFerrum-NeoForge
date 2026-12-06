package net.picklejar.ignemadferrum.client;

import net.picklejar.ignemadferrum.network.TimingHooks;

/**
 * Client-side handling of the timed-interaction packets (registered on both sides in PacketRegistration): they drive
 * InteractionProgressBarRenderer.
 */
public final class InteractionTimingClientHandler {
    private InteractionTimingClientHandler() {
    }

    public static void install() {
        TimingHooks.onConfirmStart = InteractionProgressBarRenderer::onConfirmStart;
        TimingHooks.onConfirmCancel = () -> InteractionProgressBarRenderer.cancelClient("server_cancelled");
        TimingHooks.onConfirmComplete = InteractionProgressBarRenderer::onConfirmComplete;
        TimingHooks.onSwingArm = InteractionProgressBarRenderer::onSwingArm;
    }
}
