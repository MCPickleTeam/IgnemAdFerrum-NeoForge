package net.picklejar.ignemadferrum.api;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.picklejar.ignemadferrum.knowledge.Knowledge;
import net.picklejar.ignemadferrum.knowledge.KnowledgeSources;

public final class IafKnowledge {
    private IafKnowledge() {
    }

    public static boolean knows(Player player, String id) {
        return Knowledge.knows(player, id);
    }

    public static Set<String> known(Player player) {
        return Knowledge.known(player);
    }

    public static List<String> grant(ServerPlayer player, Collection<String> ids, String source) {
        return Knowledge.grant(player, ids, source);
    }

    public static boolean revoke(ServerPlayer player, String id) {
        return Knowledge.revoke(player, id);
    }

    public static void sourceType(String type, KnowledgeSources.Type matcher) {
        KnowledgeSources.type(type, matcher);
    }

    public static void fire(ServerPlayer player, String type, Object payload) {
        KnowledgeSources.fire(player, type, payload);
    }
}
