package net.picklejar.ignemadferrum.guide;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapData;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapRuntime;

final class Travels {
    private static final TagKey<Biome> IGNORED = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "guide_ignored"));
    private static Supplier<AttachmentType<List<String>>> visited;

    private Travels() {
    }

    static void register(DeferredRegister<AttachmentType<?>> types) {
        visited = types.register("visited_places", () -> AttachmentType.<List<String>>builder(() -> List.of())
                .serialize(Codec.STRING.listOf().fieldOf("places")).copyOnDeath().build());
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0 && !player.isSpectator()) {
                check(player);
            }
        });
    }

    private static String place(ServerPlayer player) {
        if (IgnemAdFerrum.isTerrumbra(player.level().dimension())) {
            try {
                TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
                TerrumbraMapData.MapLocation location = runtime.map().locationAt(player.getBlockX(), player.getBlockZ(), runtime.seed());
                return location.hasBiomePack() && location.inBounds() ? "region:" + location.name() : null;
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        Holder<Biome> biome = player.level().getBiome(player.blockPosition());
        return biome.is(IGNORED) ? null : biome.unwrapKey().map(key -> "biome:" + key.identifier()).orElse(null);
    }

    private static void check(ServerPlayer player) {
        List<String> seen = player.getData(visited.get());
        if (seen.size() >= 2) {
            return;
        }
        String here = place(player);
        if (here == null || seen.contains(here)) {
            return;
        }
        List<String> now = new ArrayList<>(seen);
        now.add(here);
        player.setData(visited.get(), List.copyOf(now));
        if (now.size() >= 2) {
            Guide.did(player, "other_region");
        }
    }
}
