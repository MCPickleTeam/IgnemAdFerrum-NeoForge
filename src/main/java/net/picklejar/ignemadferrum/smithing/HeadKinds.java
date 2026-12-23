package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.CombatData;

public final class HeadKinds {
    public record Kind(String id, float speed, float blow, double swing, String mines, String action, String holds, boolean blade,
            String combat, JsonObject combatSet, JsonObject combatShort, boolean throwable, String knowledge, float wear) {
        public boolean weapon() {
            return mines.equals("none");
        }

        public boolean eyed() {
            return holds.equals("eye");
        }
    }

    private static final Map<String, Kind> KINDS = new HashMap<>();

    private HeadKinds() {
    }

    public static java.util.Set<String> ids() {
        return java.util.Set.copyOf(KINDS.keySet());
    }

    public static Kind of(String kind) {
        Kind found = KINDS.get(kind);
        return found != null ? found : new Kind(kind, 1.0F, 1.0F, -2.8, "none", null, "tang", false, null, null, null, false, "", 1.0F);
    }

    static Kind parse(String id, JsonObject json) {
        return new Kind(id,
                json.has("speed") ? json.get("speed").getAsFloat() : 1.0F,
                json.has("blow") ? json.get("blow").getAsFloat() : 1.0F,
                json.has("swing") ? json.get("swing").getAsDouble() : -2.8,
                json.has("mines") ? json.get("mines").getAsString() : "none",
                json.has("action") ? json.get("action").getAsString() : null,
                json.has("holds") ? json.get("holds").getAsString() : "tang",
                json.has("blade") && json.get("blade").getAsBoolean(),
                json.has("combat") ? json.get("combat").getAsString() : null,
                json.has("combat_set") ? json.getAsJsonObject("combat_set") : null,
                json.has("combat_short") ? json.getAsJsonObject("combat_short") : null,
                json.has("throws") && json.get("throws").getAsBoolean(),
                json.has("knowledge") ? Identifier.parse(json.get("knowledge").getAsString()).toString() : "",
                json.has("wear") ? json.get("wear").getAsFloat() : 1.0F);
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, Kind>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_kinds");

        @Override
        protected Map<String, Kind> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, Kind> found = new HashMap<>();
            String folder = "smithing/kinds";
            for (var file : resources.listResources(folder, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                String id = path.substring(folder.length() + 1, path.length() - 5);
                try (Reader reader = file.getValue().openAsReader()) {
                    found.put(id, parse(id, JsonParser.parseReader(reader).getAsJsonObject()));
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad head kind " + file.getKey() + ": " + exception.getMessage());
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
