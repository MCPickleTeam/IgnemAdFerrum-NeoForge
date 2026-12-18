package net.picklejar.ignemadferrum.guide;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.network.HintsS2C;

public final class Hints {
    private static volatile Map<Identifier, List<HintsS2C.Hint>> byAction = Map.of();
    private static volatile Map<Identifier, HintsS2C.Hint> byId = Map.of();
    private static Supplier<AttachmentType<List<Identifier>>> seen;

    private Hints() {
    }

    static void register(DeferredRegister<AttachmentType<?>> types) {
        seen = types.register("hints", () -> AttachmentType.<List<Identifier>>builder(() -> List.of())
                .serialize(Identifier.CODEC.listOf().fieldOf("seen")).copyOnDeath().build());
    }

    static void action(ServerPlayer player, Identifier action) {
        for (HintsS2C.Hint hint : byAction.getOrDefault(action, List.of())) {
            List<Identifier> before = player.getData(seen.get());
            if (before.contains(hint.id())) {
                continue;
            }
            List<Identifier> now = new ArrayList<>(before);
            now.add(hint.id());
            player.setData(seen.get(), List.copyOf(now));
            PacketDistributor.sendToPlayer(player, new HintsS2C(true, List.of(hint)));
        }
    }

    static void update(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new HintsS2C(false,
                player.getData(seen.get()).stream().filter(byId::containsKey).map(byId::get).toList()));
    }

    static void reset(ServerPlayer player) {
        player.setData(seen.get(), List.of());
        update(player);
    }

    static final class Loader extends SimplePreparableReloadListener<Map<Identifier, List<HintsS2C.Hint>>> {
        static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hints");
        private static final String FOLDER = "hints";

        @Override
        protected Map<Identifier, List<HintsS2C.Hint>> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<Identifier, List<HintsS2C.Hint>> found = new HashMap<>();
            resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                String path = file.getPath();
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    if (json.has("enabled") && !json.get("enabled").getAsBoolean()) {
                        return;
                    }
                    Identifier id = Identifier.fromNamespaceAndPath(file.getNamespace(), path.substring(FOLDER.length() + 1, path.length() - 5));
                    found.computeIfAbsent(Identifier.parse(json.get("action").getAsString()), action -> new ArrayList<>())
                            .add(new HintsS2C.Hint(id, json.has("page") ? Identifier.parse(json.get("page").getAsString()).toString() : id.toString(),
                                    json.has("paragraph") ? json.get("paragraph").getAsInt() : 0));
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad hint " + file + ": " + exception.getMessage());
                }
            });
            return found;
        }

        @Override
        protected void apply(Map<Identifier, List<HintsS2C.Hint>> loaded, ResourceManager resources, ProfilerFiller profiler) {
            Map<Identifier, HintsS2C.Hint> ids = new HashMap<>();
            loaded.values().forEach(hints -> hints.forEach(hint -> ids.put(hint.id(), hint)));
            byAction = Map.copyOf(loaded);
            byId = Map.copyOf(ids);
        }
    }
}
