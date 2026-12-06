package net.picklejar.ignemadferrum.network;

import java.util.function.IntConsumer;

/**
 * What the client does on the timed-interaction packets (set by the client; empty on a dedicated server). The packets
 * themselves are registered on both sides in {@link PacketRegistration}, so a dedicated server knows their channels.
 */
public final class TimingHooks {
    public static volatile IntConsumer onConfirmStart = ticks -> { };
    public static volatile Runnable onConfirmCancel = () -> { };
    public static volatile Runnable onConfirmComplete = () -> { };
    public static volatile IntConsumer onSwingArm = entityId -> { };

    private TimingHooks() {
    }
}
