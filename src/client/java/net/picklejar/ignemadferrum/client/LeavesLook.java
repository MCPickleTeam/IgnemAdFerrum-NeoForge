package net.picklejar.ignemadferrum.client;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum LeavesLook {
    VANILLA,
    STANDARD,
    REALISM;

    public static LeavesLook named(String name, LeavesLook fallback) {
        for (LeavesLook look : values()) {
            if (look.id().equals(name)) {
                return look;
            }
        }
        return fallback;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public LeavesLook next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public String label() {
        return Component.translatable("settings.iaf.leaves." + id()).getString();
    }
}
