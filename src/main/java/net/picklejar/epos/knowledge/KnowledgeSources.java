package net.picklejar.epos.knowledge;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;

public final class KnowledgeSources {
    public interface Type {
        boolean matches(JsonObject when, ServerPlayer player, Object payload);
    }

    private record Source(String id, JsonObject when, List<String> grants, JsonObject extra) {
    }

    public static final String ADVANCEMENT = "epos:advancement";
    public static final String SKILL_LEVEL = "epos:skill_level";
    public static final String USE_ITEM = "epos:use_item";
    public static final String BLUEPRINT = "epos:blueprint";
    public static final String DISASSEMBLE = "epos:disassemble";
    public static final String CRAFT_ITEM = "epos:craft_item";

    private static final Map<String, Type> TYPES = new ConcurrentHashMap<>();
    private static volatile Map<String, List<Source>> byType = Map.of();

    private KnowledgeSources() {
    }

    static void register() {
        type(ADVANCEMENT, (when, player, payload) -> payload instanceof Identifier id
                && id.toString().equals(Identifier.parse(when.get("advancement").getAsString()).toString()));
        type(SKILL_LEVEL, (when, player, payload) -> {
            Skill skill = Skill.byId(when.get("skill").getAsString());
            return skill != null && Skills.level(player, skill) >= when.get("level").getAsInt();
        });
        type(USE_ITEM, (when, player, payload) -> payload instanceof ItemStack stack && item(when, stack));
        type(BLUEPRINT, (when, player, payload) -> payload instanceof ItemStack stack && item(when, stack));
        type(DISASSEMBLE, (when, player, payload) -> payload instanceof ItemStack stack && item(when, stack));
        type(CRAFT_ITEM, (when, player, payload) -> payload instanceof ItemStack stack && item(when, stack));
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> event.addListener(Loader.ID, new Loader()));
        NeoForge.EVENT_BUS.addListener((AdvancementEvent.AdvancementEarnEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                fire(player, ADVANCEMENT, event.getAdvancement().id());
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.ItemCraftedEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                fire(player, CRAFT_ITEM, event.getCrafting());
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                fire(player, USE_ITEM, event.getItemStack());
            }
        });
    }

    public static void type(String id, Type type) {
        TYPES.put(Identifier.parse(id).toString(), type);
    }

    public static void fire(ServerPlayer player, String type, Object payload) {
        List<Source> sources = byType.get(Identifier.parse(type).toString());
        if (sources == null) {
            return;
        }
        Type matcher = TYPES.get(Identifier.parse(type).toString());
        for (Source source : sources) {
            try {
                if (matcher.matches(source.when(), player, payload)) {
                    Knowledge.grant(player, source.grants(), source.id());
                }
            } catch (RuntimeException exception) {
                Epos.LOGGER.warn("Bad knowledge source " + source.id() + ": " + exception.getMessage());
            }
        }
    }

    public static double number(ServerPlayer player, String type, Object payload, String field, double other) {
        List<Source> sources = byType.get(Identifier.parse(type).toString());
        Type matcher = TYPES.get(Identifier.parse(type).toString());
        if (sources == null || matcher == null) {
            return other;
        }
        for (Source source : sources) {
            try {
                if (source.extra().has(field) && matcher.matches(source.when(), player, payload)) {
                    return source.extra().get(field).getAsDouble();
                }
            } catch (RuntimeException exception) {
                Epos.LOGGER.warn("Bad knowledge source " + source.id() + ": " + exception.getMessage());
            }
        }
        return other;
    }

    public static boolean item(JsonObject when, ItemStack stack) {
        if (when.has("metal")) {
            var metal = net.picklejar.epos.smithing.MailWork.metalOf(stack);
            return metal != null && metal.id.equals(when.get("metal").getAsString());
        }
        if (when.has("work")) {
            return when.get("work").getAsString().equals(net.picklejar.epos.smithing.MailWork.workOf(stack));
        }
        if (when.has("kind")) {
            String kind = net.picklejar.epos.smithing.ModularTools.headKind(stack);
            return when.get("kind").getAsString().equals(kind);
        }
        if (!when.has("item")) {
            return false;
        }
        String wanted = when.get("item").getAsString();
        return wanted.startsWith("#")
                ? stack.is(TagKey.create(Registries.ITEM, Identifier.parse(wanted.substring(1))))
                : BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(Identifier.parse(wanted));
    }

    static final class Loader extends SimplePreparableReloadListener<Map<String, List<Source>>> {
        static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "knowledge_sources");
        private static final String FOLDER = "knowledge_sources";

        @Override
        protected Map<String, List<Source>> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, List<Source>> found = new HashMap<>();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                String id = file.getKey().getNamespace() + ":" + path.substring(FOLDER.length() + 1, path.length() - 5);
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    if (json.has("enabled") && !json.get("enabled").getAsBoolean()) {
                        continue;
                    }
                    String type = Identifier.parse(json.get("type").getAsString()).toString();
                    List<String> grants = new ArrayList<>();
                    json.getAsJsonArray("grants").forEach(element -> grants.add(Identifier.parse(element.getAsString()).toString()));
                    JsonObject when = json.has("when") ? json.getAsJsonObject("when") : new JsonObject();
                    found.computeIfAbsent(type, key -> new ArrayList<>()).add(new Source(id, when, List.copyOf(grants), json));
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad knowledge source " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, List<Source>> loaded, ResourceManager resources, ProfilerFiller profiler) {
            loaded.keySet().stream().filter(type -> !TYPES.containsKey(type))
                    .forEach(type -> Epos.LOGGER.warn("Unknown knowledge source type " + type));
            Map<String, List<Source>> copy = new HashMap<>();
            loaded.forEach((type, list) -> {
                if (TYPES.containsKey(type)) {
                    copy.put(type, List.copyOf(list));
                }
            });
            byType = Map.copyOf(copy);
        }
    }
}
