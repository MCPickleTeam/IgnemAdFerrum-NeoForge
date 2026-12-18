package net.picklejar.ignemadferrum.guide;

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

final class Travels {
    private static final TagKey<Biome> IGNORED = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "guide_ignored"));
    private static final int REMEMBER = 32;
    private static Supplier<AttachmentType<List<Identifier>>> visited;

    private Travels() {
    }

    static void register(DeferredRegister<AttachmentType<?>> types) {
        visited = types.register("visited_biomes", () -> AttachmentType.<List<Identifier>>builder(() -> List.of())
                .serialize(Identifier.CODEC.listOf().fieldOf("biomes")).copyOnDeath().build());
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0 && !player.isSpectator()) {
                check(player);
            }
        });
    }

    private static void check(ServerPlayer player) {
        Holder<Biome> biome = player.level().getBiome(player.blockPosition());
        if (biome.is(IGNORED)) {
            return;
        }
        Identifier id = biome.unwrapKey().map(key -> key.identifier()).orElse(null);
        List<Identifier> seen = player.getData(visited.get());
        if (id == null || seen.contains(id) || seen.size() >= REMEMBER) {
            return;
        }
        List<Identifier> now = new ArrayList<>(seen);
        now.add(id);
        player.setData(visited.get(), List.copyOf(now));
        Guide.did(player, "biomes_" + now.size());
    }
}
