package net.picklejar.epos.smithing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.Epos;
import net.picklejar.epos.network.SmithingDataS2C;

public final class SmithingSync {
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private SmithingSync() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(SmithingSync::onSync);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> ModularTools.check());
    }

    static Map<Identifier, PreparableReloadListener> loaders() {
        Map<Identifier, PreparableReloadListener> loaders = new LinkedHashMap<>();
        loaders.put(Metals.Loader.ID, new Metals.Loader());
        loaders.put(Amounts.Loader.ID, new Amounts.Loader());
        loaders.put(HeadKinds.Loader.ID, new HeadKinds.Loader());
        loaders.put(AnvilWork.Loader.ID, new AnvilWork.Loader());
        loaders.put(Shaping.Loader.ID, new Shaping.Loader());
        loaders.put(Drawing.Loader.ID, new Drawing.Loader());
        loaders.put(Crushing.Loader.ID, new Crushing.Loader());
        loaders.put(Carving.Loader.ID, new Carving.Loader());
        loaders.put(BenchWork.Loader.ID, new BenchWork.Loader());
        loaders.put(BloomeryBlockEntity.Loader.ID, new BloomeryBlockEntity.Loader());
        loaders.put(Crucibles.MeltLoader.ID, new Crucibles.MeltLoader());
        loaders.put(Crucibles.CementLoader.ID, new Crucibles.CementLoader());
        loaders.put(Crucibles.AlloyLoader.ID, new Crucibles.AlloyLoader());
        loaders.put(Milling.Loader.ID, new Milling.Loader());
        loaders.put(ToolSlots.Loader.ID, new ToolSlots.Loader());
        loaders.put(ModularTools.ModuleLoader.ID, new ModularTools.ModuleLoader());
        loaders.put(ModularTools.MaterialLoader.ID, new ModularTools.MaterialLoader());
        loaders.put(Heft.DensityLoader.ID, new Heft.DensityLoader());
        loaders.put(Heft.RulesLoader.ID, new Heft.RulesLoader());
        loaders.put(Upgrades.Loader.ID, new Upgrades.Loader());
        loaders.put(ArmorRecipes.Loader.ID, new ArmorRecipes.Loader());
        loaders.put(ArmorSlots.Loader.ID, new ArmorSlots.Loader());
        return loaders;
    }

    public static void listen(Runnable listener) {
        LISTENERS.add(listener);
    }

    private static void onSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            ModularTools.check();
        }
        var remote = event.getRelevantPlayers().filter(player -> !player.connection.getConnection().isMemoryConnection()).toList();
        if (!remote.isEmpty()) {
            var packet = new SmithingDataS2C(collect(event.getPlayerList().getServer().getResourceManager()));
            remote.forEach(player -> PacketDistributor.sendToPlayer(player, packet));
        }
    }

    private static String collect(ResourceManager resources) {
        JsonObject all = new JsonObject();
        for (String folder : new String[] {"smithing", "recipe"}) {
            resources.listResources(folder, path -> path.getPath().endsWith(".json")).forEach((id, file) -> {
                try (Reader reader = file.openAsReader()) {
                    JsonElement json = JsonParser.parseReader(reader);
                    if (folder.equals("smithing") || json.isJsonObject() && json.getAsJsonObject().has("type")
                            && json.getAsJsonObject().get("type").getAsString().equals("create:milling")) {
                        all.add(id.toString(), json);
                    }
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Couldn't sync " + id + ": " + exception.getMessage());
                }
            });
        }
        return all.toString();
    }

    public static void accept(String files) {
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        JsonParser.parseString(files).getAsJsonObject().entrySet().forEach(file -> {
            byte[] text = file.getValue().toString().getBytes(StandardCharsets.UTF_8);
            resources.put(Identifier.parse(file.getKey()), new Resource(null, () -> new ByteArrayInputStream(text)));
        });
        var state = new PreparableReloadListener.SharedState(new Received(resources));
        loaders().values().forEach(loader -> loader.reload(state, Runnable::run, CompletableFuture::completedFuture, Runnable::run).join());
        LISTENERS.forEach(Runnable::run);
    }

    private record Received(Map<Identifier, Resource> files) implements ResourceManager {
        @Override
        public Set<String> getNamespaces() {
            return Set.of();
        }

        @Override
        public Optional<Resource> getResource(Identifier id) {
            return Optional.ofNullable(files.get(id));
        }

        @Override
        public List<Resource> getResourceStack(Identifier id) {
            return getResource(id).stream().toList();
        }

        @Override
        public Map<Identifier, Resource> listResources(String folder, Predicate<Identifier> filter) {
            Map<Identifier, Resource> found = new LinkedHashMap<>();
            files.forEach((id, file) -> {
                if (id.getPath().startsWith(folder + "/") && filter.test(id)) {
                    found.put(id, file);
                }
            });
            return found;
        }

        @Override
        public Map<Identifier, List<Resource>> listResourceStacks(String folder, Predicate<Identifier> filter) {
            Map<Identifier, List<Resource>> found = new LinkedHashMap<>();
            listResources(folder, filter).forEach((id, file) -> found.put(id, List.of(file)));
            return found;
        }

        @Override
        public Stream<PackResources> listPacks() {
            return Stream.empty();
        }
    }
}
