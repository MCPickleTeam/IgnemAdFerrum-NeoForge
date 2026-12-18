package net.picklejar.ignemadferrum.client;

import net.picklejar.ignemadferrum.network.TimingHooks;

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
