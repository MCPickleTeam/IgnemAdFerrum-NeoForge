package net.picklejar.ignemadferrum.worldgen.loader;

import com.google.gson.*;
import com.google.gson.stream.JsonReader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.picklejar.ignemadferrum.common.worldgen.palette.MapConfig;
import net.picklejar.ignemadferrum.common.worldgen.palette.PaletteEntry;
import net.picklejar.ignemadferrum.common.worldgen.palette.SubtypeEntry;
import net.picklejar.ignemadferrum.common.worldgen.palette.VariantEntry;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Parses JSON map configuration files into MapConfig objects.
 *
 * <p>Reads palette JSON files from the resource manager and converts them
 * to MapConfig with validated palette entries, noise settings, and projection parameters.
 */
public class MapConfigParser {
    private static final Logger LOGGER = Logger.getLogger(MapConfigParser.class.getName());
    private static final com.google.gson.Gson GSON = new com.google.gson.Gson();

    private MapConfigParser() {
        // Utility class
    }

    /**
     * Parses a map configuration from a JSON resource.
     *
     * @param manager the resource manager
     * @param configId the resource identifier (e.g., "iaf:terral")
     * @return the parsed MapConfig
     * @throws IOException if the config cannot be loaded or parsed
     */
    public static MapConfig parse(ResourceManager manager, Identifier configId) throws IOException {
        var resourceOpt = manager.getResource(configId);
        if (resourceOpt.isEmpty()) {
            throw new IOException("Map config not found: " + configId);
        }

        try (InputStream is = resourceOpt.get().open()) {
            return parseStream(is);
        }
    }

    /**
     * Parses a MapConfig from an input stream.
     *
     * @param is the input stream with JSON content
     * @return the parsed MapConfig
     * @throws IOException if parsing fails
     */
    public static MapConfig parseStream(InputStream is) throws IOException {
        try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            return parseJsonObject(root);
        }
    }

    /**
     * Parses a MapConfig from a JsonObject.
     *
     * @param root the JSON object
     * @return the parsed MapConfig
     */
    public static MapConfig parseJsonObject(JsonObject root) {
        // Map path
        String map = root.get("map").getAsString();
        Identifier mapId = Identifier.tryParse(map);
        if (mapId == null) {
            throw new IllegalArgumentException("Invalid map identifier: " + map);
        }

        // Scale power
        int scalePower = root.get("scale_power").getAsInt();

        // Origin
        JsonObject origin = root.getAsJsonObject("origin");
        int originX = origin.get("x").getAsInt();
        int originZ = origin.get("z").getAsInt();

        // Palette
        Map<Integer, PaletteEntry> palette = parsePalette(root.getAsJsonObject("palette"));

        // River palette (optional)
        Map<Integer, PaletteEntry> riverPalette = Map.of();
        if (root.has("river_palette") && !root.get("river_palette").isJsonNull()) {
            riverPalette = parsePalette(root.getAsJsonObject("river_palette"));
        }

        // Unknown color policy
        String unknownColorPolicy = "ocean";
        if (root.has("unknown_color_policy") && !root.get("unknown_color_policy").isJsonNull()) {
            unknownColorPolicy = root.get("unknown_color_policy").getAsString();
        }

        // Noise config
        MapConfig.NoiseConfig noiseConfig = MapConfig.NoiseConfig.defaults();
        if (root.has("noise_config") && !root.get("noise_config").isJsonNull()) {
            JsonObject noiseObj = root.getAsJsonObject("noise_config");
            noiseConfig = new MapConfig.NoiseConfig(
                    noiseObj.has("subtype_layers") ? noiseObj.get("subtype_layers").getAsInt() : 3,
                    noiseObj.has("variant_coarse_scale") ? noiseObj.get("variant_coarse_scale").getAsInt() : 128,
                    noiseObj.has("variant_fine_scale") ? noiseObj.get("variant_fine_scale").getAsInt() : 16,
                    noiseObj.has("river_erosion_passes") ? noiseObj.get("river_erosion_passes").getAsInt() : 2
            );
        }

        LOGGER.info(() -> "Parsed map config: " + map + " with " + palette.size() + " palette entries");
        return new MapConfig(map, scalePower, originX, originZ, palette, riverPalette, unknownColorPolicy, noiseConfig);
    }

    /**
     * Parses a palette section from JSON.
     *
     * @param paletteObj the JSON object containing color -> entry mappings
     * @return a map from ARGB color int to PaletteEntry
     */
    private static Map<Integer, PaletteEntry> parsePalette(JsonObject paletteObj) {
        Map<Integer, PaletteEntry> palette = new LinkedHashMap<>();
        Set<Integer> seenColors = new HashSet<>();

        for (Map.Entry<String, JsonElement> entry : paletteObj.entrySet()) {
            String colorStr = entry.getKey();
            int color = parseColor(colorStr);

            if (!seenColors.add(color)) {
                throw new IllegalArgumentException("Duplicate color in palette: " + colorStr);
            }

            JsonObject entryObj = entry.getValue().getAsJsonObject();
            PaletteEntry paletteEntry = parsePaletteEntry(entryObj);
            palette.put(color, paletteEntry);
        }

        return Collections.unmodifiableMap(palette);
    }

    /**
     * Parses a color string (#RRGGBB) to an ARGB int.
     *
     * @param colorStr the color string (e.g., "#2B5A3A")
     * @return the ARGB color int
     */
    private static int parseColor(String colorStr) {
        if (colorStr.startsWith("#")) {
            colorStr = colorStr.substring(1);
        }
        int rgb = Integer.parseInt(colorStr, 16);
        // Convert RGB to ARGB (add alpha channel)
        return (255 << 24) | (rgb & 0x00FFFFFF);
    }

    /**
     * Parses a single palette entry from JSON.
     *
     * @param entryObj the JSON object for a palette entry
     * @return the parsed PaletteEntry
     */
    private static PaletteEntry parsePaletteEntry(JsonObject entryObj) {
        String biome = entryObj.get("biome").getAsString();

        // Subtypes (optional)
        List<SubtypeEntry> subtypes = new ArrayList<>();
        if (entryObj.has("subtypes") && !entryObj.get("subtypes").isJsonNull()) {
            JsonArray subtypeArray = entryObj.getAsJsonArray("subtypes");
            for (JsonElement elem : subtypeArray) {
                JsonObject subtypeObj = elem.getAsJsonObject();
                subtypes.add(new SubtypeEntry(
                        subtypeObj.get("biome").getAsString(),
                        subtypeObj.get("threshold").getAsDouble()
                ));
            }
        }

        // Variants (optional)
        List<VariantEntry> variants = new ArrayList<>();
        if (entryObj.has("variants") && !entryObj.get("variants").isJsonNull()) {
            JsonArray variantArray = entryObj.getAsJsonArray("variants");
            for (JsonElement elem : variantArray) {
                JsonObject variantObj = elem.getAsJsonObject();
                variants.add(new VariantEntry(
                        variantObj.get("id").getAsString(),
                        variantObj.get("weight").getAsInt()
                ));
            }
        }

        // Variant chance (optional)
        double variantChance = 0.0;
        if (entryObj.has("variant_chance") && !entryObj.get("variant_chance").isJsonNull()) {
            variantChance = entryObj.get("variant_chance").getAsDouble();
        }

        return new PaletteEntry(biome, subtypes, variants, variantChance);
    }

    /**
     * Validates a map configuration JSON and returns any errors.
     *
     * @param manager the resource manager
     * @param configId the config identifier
     * @return a list of validation errors, empty if valid
     */
    public static List<String> validate(ResourceManager manager, Identifier configId) {
        List<String> errors = new ArrayList<>();

        var resourceOpt = manager.getResource(configId);
        if (resourceOpt.isEmpty()) {
            errors.add("Map config not found: " + configId);
            return errors;
        }

        try (InputStream is = resourceOpt.get().open()) {
            MapConfig config = parseStream(is);

            // Validate map reference
            Identifier mapId = Identifier.tryParse(config.map());
            if (mapId != null) {
                errors.addAll(MapLoader.validate(manager, mapId));
            }

            // Validate palette biomes exist (logged as warnings, not errors)
            for (Map.Entry<Integer, PaletteEntry> entry : config.palette().entrySet()) {
                String biomeId = entry.getValue().biome();
                Identifier biomeIdentifier = Identifier.tryParse(biomeId);
                if (biomeIdentifier == null) {
                    errors.add("Invalid biome identifier: " + biomeId);
                }
            }

        } catch (IOException e) {
            errors.add("Error parsing config: " + e.getMessage());
        }

        return errors;
    }
}
