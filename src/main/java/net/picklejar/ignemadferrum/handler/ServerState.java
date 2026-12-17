package net.picklejar.ignemadferrum.handler;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class ServerState {
    private static final List<Runnable> RESETS = new CopyOnWriteArrayList<>();

    private ServerState() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> RESETS.forEach(Runnable::run));
    }

    public static void onStop(Runnable reset) {
        RESETS.add(reset);
    }

    public static <K, V> Map<K, V> perServer(Map<K, V> map) {
        onStop(map::clear);
        return map;
    }

    public static <T> Set<T> perServer(Set<T> set) {
        onStop(set::clear);
        return set;
    }
}
