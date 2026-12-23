package net.picklejar.ignemadferrum.worldgen;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.handler.ServerState;

import java.io.IOException;

public final class TerrumbraMapRuntime {
    private static volatile RuntimeData cached;

    private static volatile boolean warned;

    static {
        ServerState.onStop(() -> warned = false);
    }

    private TerrumbraMapRuntime() {
    }

    public static TerrumbraMapData.MapLocation under(ServerPlayer player) {
        try {
            RuntimeData runtime = current();
            return runtime.map().locationAt(player.getBlockX(), player.getBlockZ(), runtime.seed());
        } catch (RuntimeException exception) {
            if (!warned) {
                warned = true;
                IgnemAdFerrum.LOGGER.warn("Couldnt read the map under a player: " + exception);
            }
            return null;
        }
    }

    public static RuntimeData current() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            throw new IllegalStateException("Terrumbra map data requested before the server is available");
        }

        ResourceManager resources = server.getResourceManager();
        long seed = server.getWorldGenSettings().options().seed();
        RuntimeData current = cached;
        if (current != null && current.resources() == resources && current.seed() == seed) {
            return current;
        }

        synchronized (TerrumbraMapRuntime.class) {
            current = cached;
            if (current == null || current.resources() != resources || current.seed() != seed) {
                try {
                    current = new RuntimeData(resources, seed, TerrumbraMapData.load(resources));
                    cached = current;
                } catch (IOException exception) {
                    throw new IllegalStateException("Unable to load Terrumbra map data", exception);
                }
            }
        }
        return current;
    }

    public record RuntimeData(ResourceManager resources, long seed, TerrumbraMapData map) {
    }
}