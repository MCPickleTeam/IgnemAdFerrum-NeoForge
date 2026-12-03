package net.picklejar.ignemadferrum.map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * What is known of each biome pack of the world map (from the generated biome index): whether it is land or water,
 * its average climate and how many kinds of land it holds. Keyed by the pack's name, as the map shows it.
 */
public final class MapPackInfo {
    private static final String INDEX = "/data/iaf/maps/terrumbra_biome_index.json";

    public record Pack(String name, String color, boolean water, double temperature, double downfall, int biomes) {}

    private static Map<String, Pack> packs;

    private MapPackInfo() {
    }

    /** All packs, sorted by name. */
    public static synchronized Map<String, Pack> all() {
        if (packs == null) {
            Map<String, Pack> loaded = new TreeMap<>();
            try (InputStream input = MapPackInfo.class.getResourceAsStream(INDEX)) {
                if (input != null) {
                    JsonObject root = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                            .getAsJsonObject().getAsJsonObject("biome_packs");
                    for (String color : root.keySet()) {
                        JsonObject pack = root.getAsJsonObject(color);
                        JsonObject climate = pack.has("climate") ? pack.getAsJsonObject("climate") : new JsonObject();
                        String name = pack.get("name").getAsString();
                        loaded.put(name, new Pack(name, color, "water".equals(pack.get("terrain").getAsString()),
                                climate.has("temperature") ? climate.get("temperature").getAsDouble() : 0.5,
                                climate.has("downfall") ? climate.get("downfall").getAsDouble() : 0.5,
                                pack.getAsJsonArray("biomes").size()));
                    }
                }
            } catch (Exception ignored) {
                // no pack info: scrolls show only their name
            }
            packs = Collections.unmodifiableMap(new LinkedHashMap<>(loaded));
        }
        return packs;
    }

    public static Pack get(String name) {
        return name == null ? null : all().get(name);
    }
}
