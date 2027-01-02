package net.picklejar.epos.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.combat.WeaponStats;

public final class HeadKinds {
    public record Kind(String id, float speed, float blow, double arm, String mines, String action, String holds, boolean blade,
            String combat, JsonObject combatSet, JsonObject combatShort, boolean throwable, String knowledge, float wear, boolean hammer, String handle, boolean edge, String item, String carry, boolean bulky) {
        public boolean shoots() {
            return !item.isEmpty();
        }

        public boolean bare() {
            return handle.equals(BARE);
        }

        public boolean weapon() {
            return mines.equals("none");
        }
    }

    public static final String BARE = "none";
    private static final Map<String, Kind> KINDS = new HashMap<>();

    private HeadKinds() {
    }

    public static java.util.Set<String> ids() {
        return java.util.Set.copyOf(KINDS.keySet());
    }

    static boolean fits(String part, String head) {
        return part.equals("any") || !part.equals("pair") && part.equals(head);
    }

    static java.util.List<Kind> all() {
        return java.util.List.copyOf(KINDS.values());
    }

    public static Kind of(String kind) {
        Kind found = KINDS.get(kind);
        return found != null ? found : new Kind(kind, 1.0F, 1.0F, 0, "none", null, "tang", false, null, null, null, false, "", 1.0F, false, "normal", false, "", "", false);
    }

    static Kind parse(String id, JsonObject json) {
        boolean blade = json.has("blade") && json.get("blade").getAsBoolean();
        return new Kind(id,
                json.has("speed") ? json.get("speed").getAsFloat() : 1.0F,
                json.has("blow") ? json.get("blow").getAsFloat() : 1.0F,
                json.has("arm") ? json.get("arm").getAsDouble() : blade ? 0.55 : 0,
                json.has("mines") ? json.get("mines").getAsString() : "none",
                json.has("action") ? json.get("action").getAsString() : null,
                json.has("holds") ? json.get("holds").getAsString() : "tang",
                blade,
                json.has("combat") ? json.get("combat").getAsString() : null,
                json.has("combat_set") ? json.getAsJsonObject("combat_set") : null,
                json.has("combat_short") ? json.getAsJsonObject("combat_short") : null,
                json.has("throws") && json.get("throws").getAsBoolean(),
                json.has("knowledge") ? Identifier.parse(json.get("knowledge").getAsString()).toString() : "",
                json.has("wear") ? json.get("wear").getAsFloat() : 1.0F,
                json.has("hammer") && json.get("hammer").getAsBoolean(),
                json.has("handle") ? json.get("handle").getAsString() : blade ? "short" : "normal",
                json.has("edge") ? json.get("edge").getAsBoolean() : blade || json.has("mines") && json.get("mines").getAsString().equals("axe"),
                json.has("item") ? Identifier.parse(json.get("item").getAsString()).toString() : "",
                json.has("carry") ? json.get("carry").getAsString() : "",
                json.has("bulky") ? json.get("bulky").getAsBoolean() : json.has("item") || json.has("carry")
                        || json.has("handle") && json.get("handle").getAsString().equals("long"));
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, Kind>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_kinds");

        @Override
        protected Map<String, Kind> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, Kind> found = new HashMap<>();
            String folder = "smithing/kinds";
            for (var file : resources.listResources(folder, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                String id = path.substring(folder.length() + 1, path.length() - 5);
                try (Reader reader = file.getValue().openAsReader()) {
                    Kind kind = parse(id, JsonParser.parseReader(reader).getAsJsonObject());
                    found.put(id, kind);
                    for (JsonObject set : new JsonObject[] {kind.combatSet(), kind.combatShort()}) {
                        String problem = WeaponStats.styleProblem(set, file.getKey().toString());
                        if (problem != null) {
                            Epos.LOGGER.warn(problem);
                        }
                    }
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad head kind " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, Kind> loaded, ResourceManager resources, ProfilerFiller profiler) {
            KINDS.clear();
            KINDS.putAll(loaded);
            CombatData.forget();
        }
    }
}
