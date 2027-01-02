package net.picklejar.epos.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.picklejar.epos.Epos;

public final class ToolSlots {
    public static final String HEAD = "head";
    public static final String HANDLE = "handle";
    public static final String PAIR = "pair";
    public static final String BINDING = "binding";

    public record Factors(float durability, float speed, float damage) {
        static final Factors NONE = new Factors(1, 1, 1);

        static Factors parse(JsonObject json, String name) {
            if (!json.has(name)) {
                return null;
            }
            JsonObject from = json.getAsJsonObject(name);
            return new Factors(number(from, "durability", 1), number(from, "speed", 1), number(from, "damage", 1));
        }
    }

    public record Slot(String id, int order, List<String> needs, List<String> any, List<String> unless, boolean blade, List<String> handleLengths, boolean starts,
            boolean required, float weight, int work, Identifier sound, float volume, Factors missing,
            List<Integer> place, String widenedBy, net.picklejar.epos.combat.Fittings.Guarding guarding, double arm, List<String> kinds, Map<String, Float> wears, boolean byHand) {
        float wears(String strain) {
            return wears.getOrDefault(strain, wears.isEmpty() ? 0.2F : 0F);
        }

        boolean suits(String kind) {
            return kinds.isEmpty() || (kind != null && kinds.contains(kind) || kinds.stream().allMatch(one -> one.startsWith("!"))) && !kinds.contains("!" + kind);
        }

        public String lang(String what) {
            int colon = id.indexOf(':');
            return "smithing." + (colon < 0 ? Epos.MODID : id.substring(0, colon)) + "." + what + "_" + id.substring(colon + 1);
        }
    }

    private static volatile List<Slot> sorted = List.of();
    private static volatile Map<String, Slot> byId = Map.of();

    private ToolSlots() {
    }

    public static List<Slot> all() {
        return sorted;
    }

    static java.util.Set<String> ids() {
        return byId.keySet();
    }

    public static Slot of(String id) {
        return byId.get(id);
    }

    private static float number(JsonObject json, String name, float other) {
        return json.has(name) ? json.get(name).getAsFloat() : other;
    }

    private static boolean flag(JsonObject json, String name) {
        return json.has(name) && json.get(name).getAsBoolean();
    }

    private static String text(JsonObject json, String name, String other) {
        return json.has(name) ? json.get(name).getAsString() : other;
    }

    private static net.picklejar.epos.combat.Fittings.Guarding guarding(JsonObject json) {
        if (!json.has("guarding")) {
            return net.picklejar.epos.combat.Fittings.Guarding.NONE;
        }
        JsonObject from = json.getAsJsonObject("guarding");
        return new net.picklejar.epos.combat.Fittings.Guarding(number(from, "block", 0), number(from, "cost", 0), number(from, "window", 0));
    }

    private static List<String> names(JsonObject json, String name) {
        List<String> found = new ArrayList<>();
        if (json.has(name)) {
            json.getAsJsonArray(name).forEach(one -> found.add(one.getAsString()));
        }
        return List.copyOf(found);
    }

    private static Map<String, Float> shares(JsonObject json) {
        Map<String, Float> found = new HashMap<>();
        if (json.has("wears")) {
            json.getAsJsonObject("wears").entrySet().forEach(one -> found.put(one.getKey(), one.getValue().getAsFloat()));
        }
        return Map.copyOf(found);
    }

    static Slot parse(String id, JsonObject json) {
        List<Integer> place = null;
        if (json.has("place")) {
            var at = json.getAsJsonArray("place");
            place = List.of(at.get(0).getAsInt(), at.get(1).getAsInt());
        }
        return new Slot(id, (int) number(json, "order", 100), names(json, "needs"), names(json, "any"), names(json, "unless"), flag(json, "blade"), json.has("handle_length") && json.get("handle_length").isJsonPrimitive() ? List.of(json.get("handle_length").getAsString()) : names(json, "handle_length"),
                flag(json, "starts"), flag(json, "required"), number(json, "weight", 0), Math.clamp((int) number(json, "work", 4), 1, 10),
                Identifier.parse(text(json, "sound", "minecraft:block.wood.hit")), number(json, "volume", 0.8F),
                Factors.parse(json, "missing"), place,
                json.has("widened_by") ? Identifier.parse(json.get("widened_by").getAsString()).toString() : "",
                guarding(json), json.has("arm") ? json.get("arm").getAsDouble() : 0, names(json, "kinds"), shares(json), flag(json, "by_hand"));
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, Slot>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_slots");
        private static final String FOLDER = "smithing/slots";

        @Override
        protected Map<String, Slot> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, Slot> found = new HashMap<>();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                Identifier name = file.getKey();
                String path = name.getPath().substring(FOLDER.length() + 1, name.getPath().length() - 5);
                String id = name.getNamespace().equals(Epos.MODID) ? path : name.getNamespace() + ":" + path;
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    if (!json.has("enabled") || json.get("enabled").getAsBoolean()) {
                        found.put(id, parse(id, json));
                    }
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad tool slot " + name + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, Slot> loaded, ResourceManager resources, ProfilerFiller profiler) {
            byId = Map.copyOf(loaded);
            sorted = loaded.values().stream().sorted(Comparator.comparingInt(Slot::order).thenComparing(Slot::id)).toList();
        }
    }
}
