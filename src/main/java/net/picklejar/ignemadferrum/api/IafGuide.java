package net.picklejar.ignemadferrum.api;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.picklejar.ignemadferrum.guide.Guide;

public final class IafGuide {
    private IafGuide() {
    }

    public static void action(ServerPlayer player, Identifier action) {
        Guide.action(player, action);
    }
}
