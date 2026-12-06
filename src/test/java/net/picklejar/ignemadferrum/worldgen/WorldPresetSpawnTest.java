package net.picklejar.ignemadferrum.worldgen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldPresetSpawnTest {
    @Test
    void terrumbraPresetUsesVoidOverworldStubAndMapDrivenNoiseDimension() throws Exception {
        JsonObject preset = readJson("/data/iaf/worldgen/world_preset/terrumbra.json");

        JsonObject dimensions = preset.getAsJsonObject("dimensions");
        assertEquals(Set.of("minecraft:overworld", "iaf:terrumbra"), dimensions.keySet());

        JsonObject overworld = dimensions.getAsJsonObject("minecraft:overworld");
        assertEquals("minecraft:overworld", overworld.get("type").getAsString());
        JsonObject flatGenerator = overworld.getAsJsonObject("generator");
        assertEquals("minecraft:flat", flatGenerator.get("type").getAsString());
        JsonObject flatSettings = flatGenerator.getAsJsonObject("settings");
        assertEquals(List.of(), flatSettings.getAsJsonArray("layers").asList());
        assertEquals("minecraft:the_void", flatSettings.get("biome").getAsString());
        assertEquals(false, flatSettings.get("features").getAsBoolean());
        assertEquals(false, flatSettings.get("lakes").getAsBoolean());
        assertEquals(0, flatSettings.getAsJsonArray("structure_overrides").size());

        JsonObject terrumbra = dimensions.getAsJsonObject("iaf:terrumbra");
        assertEquals("iaf:terrumbra", terrumbra.get("type").getAsString());
        JsonObject terrumbraGenerator = terrumbra.getAsJsonObject("generator");
        assertEquals("iaf:terrumbra_surface", terrumbraGenerator.get("type").getAsString());
        assertEquals("iaf:terrumbra", terrumbraGenerator.get("settings").getAsString());
        JsonObject biomeSource = terrumbraGenerator.getAsJsonObject("biome_source");
        assertEquals("iaf:map_biome_source", biomeSource.get("type").getAsString());
        assertEquals("#iaf:terrumbra_biomes", biomeSource.get("biomes").getAsString());
    }

    @Test
    void terrumbraNoiseSettingsDoNotUseVanillaWorldgen() throws Exception {
        JsonObject settings = readJson("/data/iaf/worldgen/noise_settings/terrumbra.json");
        JsonObject router = settings.getAsJsonObject("noise_router");

        assertEquals("iaf:terrumbra/final_density", router.get("final_density").getAsString());
        assertEquals("iaf:terrumbra/final_density", router.get("initial_density_without_jaggedness").getAsString());
        assertEquals(63, settings.get("sea_level").getAsInt());
        assertEquals(false, settings.get("aquifers_enabled").getAsBoolean());
        assertEquals(false, settings.get("ore_veins_enabled").getAsBoolean());
        assertEquals(false, router.toString().contains("minecraft:overworld"));
    }

    @Test
    void terrumbraVerticalRangeCoversRequestedBoundsOnSectionBoundaries() throws Exception {
        JsonObject dimensionType = readJson("/data/iaf/dimension_type/terrumbra.json");
        JsonObject settings = readJson("/data/iaf/worldgen/noise_settings/terrumbra.json");
        JsonObject finalDensity = readJson("/data/iaf/worldgen/density_function/terrumbra/final_density.json");
        JsonObject verticalGradient = finalDensity.getAsJsonObject("argument2");

        int minY = -112;
        int height = 544;
        int maxY = minY + height;

        assertEquals(minY, dimensionType.get("min_y").getAsInt());
        assertEquals(height, dimensionType.get("height").getAsInt());
        assertEquals(height, dimensionType.get("logical_height").getAsInt());
        assertEquals(minY, settings.getAsJsonObject("noise").get("min_y").getAsInt());
        assertEquals(height, settings.getAsJsonObject("noise").get("height").getAsInt());
        assertEquals(0, Math.floorMod(minY, 16));
        assertEquals(0, height % 16);
        assertTrue(minY <= -100);
        assertTrue(maxY >= 420);
        assertEquals(minY, verticalGradient.get("from_y").getAsInt());
        assertEquals(maxY, verticalGradient.get("to_y").getAsInt());
        assertEquals(-minY, verticalGradient.get("from_value").getAsDouble());
        assertEquals(-maxY, verticalGradient.get("to_value").getAsDouble());
    }

    private JsonObject readJson(String path) throws Exception {
        try (InputStream input = getClass().getResourceAsStream(path)) {
            assertNotNull(input);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}