package net.picklejar.ignemadferrum.knowledge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.api.IafEvents;
import net.picklejar.ignemadferrum.network.KnowledgeS2C;
import net.picklejar.ignemadferrum.settings.Features;

public final class Knowledge {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<List<String>>> KNOWN = ATTACHMENT_TYPES.register("knowledge",
            () -> AttachmentType.<List<String>>builder(() -> List.of())
                    .serialize(Codec.STRING.listOf().fieldOf("known")).copyOnDeath().build());

    private static volatile Map<String, KnowledgeGraph.Entry> entries = Map.of();
    private static volatile Set<String> clientKnown = Set.of();
    private static volatile Map<String, String> categories = Map.of();
    private static volatile Map<String, String> clientCategories = Map.of();
    public static final String OTHER = "iaf:other";

    private Knowledge() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> event.addListener(Loader.ID, new Loader()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                sync(player, List.of());
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                sync(player, List.of());
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.OnDatapackSyncEvent event) -> event.getRelevantPlayers()
                .forEach(player -> PacketDistributor.sendToPlayer(player, net.picklejar.ignemadferrum.network.KnowledgeRulesS2C.of(ItemRules.all()))));
        NeoForge.EVENT_BUS.addListener(KnowledgeCommands::register);
        KnowledgeSources.register();
        BlueprintItem.register(modEventBus);
    }

    private static final List<Supplier<Map<String, String>>> GENERATED = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void generated(Supplier<Map<String, String>> ids) {
        GENERATED.add(ids);
    }

    private static Map<String, String> generatedIds() {
        Map<String, String> found = new HashMap<>();
        GENERATED.forEach(supplier -> found.putAll(supplier.get()));
        return found;
    }

    private static Map<String, KnowledgeGraph.Entry> graph() {
        Map<String, KnowledgeGraph.Entry> all = new HashMap<>();
        generatedIds().keySet().forEach(id -> all.put(id, new KnowledgeGraph.Entry(List.of(), List.of())));
        all.putAll(entries);
        return all;
    }

    public static Set<String> ids() {
        Set<String> all = new java.util.TreeSet<>(entries.keySet());
        all.addAll(generatedIds().keySet());
        return all;
    }

    public static net.minecraft.network.chat.Component name(String id) {
        String[] combo = id.startsWith("iaf:combo/") ? id.substring("iaf:combo/".length()).split("/") : new String[0];
        if (combo.length == 2) {
            return net.minecraft.network.chat.Component.translatable("knowledge.iaf.combo",
                    net.minecraft.network.chat.Component.translatable("item.iaf.modular_tool.head." + combo[0]),
                    net.minecraft.network.chat.Component.translatable("knowledge.iaf.handle." + combo[1]));
        }
        if (id.startsWith("iaf:forging/")) {
            return net.minecraft.network.chat.Component.translatable("knowledge.iaf.forging", net.minecraft.network.chat.Component.translatable(
                    "item.iaf.modular_tool.head." + net.picklejar.ignemadferrum.smithing.Shaping.kindOf(id.substring("iaf:forging/".length()))));
        }
        return net.minecraft.network.chat.Component.translatable("knowledge." + id.replace(':', '.').replace('/', '.'));
    }

    public static List<String> implied(String id) {
        KnowledgeGraph.Entry entry = entries.get(id);
        return entry == null ? List.of() : entry.implies();
    }

    public static Set<String> known(Player player) {
        return player.level().isClientSide() ? clientKnown : Set.copyOf(player.getData(KNOWN.get()));
    }

    public static boolean off() {
        return !Features.on(Features.Feature.KNOWLEDGE);
    }

    public static boolean knows(Player player, String id) {
        return off() || known(player).contains(id);
    }

    public static List<String> grant(ServerPlayer player, Collection<String> ids, String source) {
        List<String> had = player.getData(KNOWN.get());
        List<String> fresh = KnowledgeGraph.resolve(Set.copyOf(had), ids, graph());
        if (fresh.isEmpty()) {
            return fresh;
        }
        List<String> now = new ArrayList<>(had);
        now.addAll(fresh);
        player.setData(KNOWN.get(), List.copyOf(now));
        for (String id : fresh) {
            NeoForge.EVENT_BUS.post(new IafEvents.KnowledgeGranted(player, id, source));
        }
        sync(player, off() ? List.of() : fresh);
        return fresh;
    }

    public static boolean revoke(ServerPlayer player, String id) {
        List<String> had = player.getData(KNOWN.get());
        if (!had.contains(id)) {
            return false;
        }
        List<String> now = new ArrayList<>(had);
        now.remove(id);
        player.setData(KNOWN.get(), List.copyOf(now));
        sync(player, List.of());
        return true;
    }

    private static void sync(ServerPlayer player, List<String> fresh) {
        List<String> known = player.getData(KNOWN.get());
        PacketDistributor.sendToPlayer(player, new KnowledgeS2C(known, known.stream().map(Knowledge::category).toList(), fresh));
    }

    public static Set<String> categories() {
        Set<String> found = new java.util.TreeSet<>(categories.values());
        found.add(OTHER);
        return found;
    }

    public static List<String> revoke(ServerPlayer player, java.util.function.Predicate<String> which) {
        List<String> had = player.getData(KNOWN.get());
        List<String> gone = had.stream().filter(which).toList();
        if (gone.isEmpty()) {
            return gone;
        }
        player.setData(KNOWN.get(), had.stream().filter(which.negate()).toList());
        sync(player, List.of());
        return gone;
    }

    public static String category(String id) {
        String found = categories.get(id);
        return found != null ? found : generatedIds().getOrDefault(id, OTHER);
    }

    public static String clientCategory(String id) {
        return clientCategories.getOrDefault(id, OTHER);
    }

    public static void receive(List<String> known, List<String> kinds) {
        clientKnown = Set.copyOf(known);
        Map<String, String> found = new HashMap<>();
        for (int i = 0; i < Math.min(known.size(), kinds.size()); i++) {
            found.put(known.get(i), kinds.get(i));
        }
        clientCategories = Map.copyOf(found);
    }

    static final class Loader extends SimplePreparableReloadListener<Map<String, KnowledgeGraph.Entry>> {
        static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "knowledge");
        private static final String FOLDER = "knowledge";
        private final Map<String, String> kinds = new HashMap<>();
        private final List<ItemRules.Rule> rules = new ArrayList<>();

        @Override
        protected Map<String, KnowledgeGraph.Entry> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, KnowledgeGraph.Entry> found = new HashMap<>();
            kinds.clear();
            rules.clear();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                String id = file.getKey().getNamespace() + ":" + path.substring(FOLDER.length() + 1, path.length() - 5);
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    found.put(id, new KnowledgeGraph.Entry(list(json, "requires"), list(json, "implies")));
                    kinds.put(id, json.has("category") ? Identifier.parse(json.get("category").getAsString()).toString() : OTHER);
                    list(json, "items").forEach(item -> rules.add(new ItemRules.Rule(item, id)));
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad knowledge " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        private static List<String> list(JsonObject json, String field) {
            List<String> ids = new ArrayList<>();
            if (json.has(field)) {
                JsonArray array = json.getAsJsonArray(field);
                array.forEach(element -> ids.add(field.equals("items") ? element.getAsString() : Identifier.parse(element.getAsString()).toString()));
            }
            return List.copyOf(ids);
        }

        @Override
        protected void apply(Map<String, KnowledgeGraph.Entry> loaded, ResourceManager resources, ProfilerFiller profiler) {
            entries = Map.copyOf(loaded);
            categories = Map.copyOf(kinds);
            ItemRules.set(rules);
        }
    }
}
