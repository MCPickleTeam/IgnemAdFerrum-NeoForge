package net.picklejar.ignemadferrum.network;

import java.util.function.IntConsumer;

public final class TimingHooks {
    public static volatile IntConsumer onConfirmStart = ticks -> { };
    public static volatile Runnable onConfirmCancel = () -> { };
    public static volatile Runnable onConfirmComplete = () -> { };
    public static volatile IntConsumer onSwingArm = entityId -> { };
    private TimingHooks() {
    }
}
