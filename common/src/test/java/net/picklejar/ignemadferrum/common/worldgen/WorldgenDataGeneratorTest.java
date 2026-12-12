package net.picklejar.ignemadferrum.common.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldgenDataGeneratorTest {
    private static Map<String, String> files;

    @BeforeAll
    static void generate() throws IOException {
        files = WorldgenDataGenerator.generate(source(), map());
    }

    @Test
    void everyMapColorHasExactlyOnePackAndEveryPackBiomeIsGenerated() throws IOException {
        JsonObject colorNames = read(map()).getAsJsonObject("color_names");
        JsonObject packs = generated(WorldgenDataGenerator.INDEX_PATH).getAsJsonObject("biome_packs");
        assertEquals(colorNames.size(), packs.size());
        Set<String> tagged = new HashSet<>();
        generated("data/iaf/tags/worldgen/biome/terrumbra_biomes.json").getAsJsonArray("values")
                .forEach(value -> tagged.add(value.getAsString()));
        for (String color : colorNames.keySet()) {
            JsonObject pack = packs.getAsJsonObject(color.toUpperCase());
            assertEquals(colorNames.get(color).getAsString(), pack.get("name").getAsString());
            for (JsonElement choice : pack.getAsJsonArray("biomes")) {
                String biome = choice.getAsJsonObject().get("biome").getAsString();
                assertTrue(tagged.contains(biome), biome);
                assertTrue(files.containsKey(biomePath(biome)), biome);
            }
        }
        for (String biome : tagged) {
            assertTrue(files.containsKey(biomePath(biome)), biome);
        }
    }

    @Test
    void biomesHaveNoOverworldCarversSpawnMobsAndOnlyResolvableFeatures() throws IOException {
        for (Map.Entry<String, String> file : files.entrySet()) {
            if (!file.getKey().startsWith("data/iaf/worldgen/biome/")) {
                continue;
            }
            JsonObject biome = JsonParser.parseString(file.getValue()).getAsJsonObject();
            assertEquals(0, biome.getAsJsonArray("carvers").size(), file.getKey());
            // vanilla animals spawn (fauna in templates.json), no vanilla monsters; sane entries
            JsonObject spawners = biome.getAsJsonObject("spawners");
            if (spawners.has("monster")) {
                for (JsonElement entry : spawners.getAsJsonArray("monster")) {
                    assertTrue(!entry.getAsJsonObject().get("type").getAsString().startsWith("minecraft:"), file.getKey());
                }
            }
            for (String category : spawners.keySet()) {
                for (JsonElement entry : spawners.getAsJsonArray(category)) {
                    JsonObject mob = entry.getAsJsonObject();
                    assertTrue(mob.get("type").getAsString().contains(":"), file.getKey());
                    assertTrue(mob.get("weight").getAsInt() > 0, file.getKey() + " " + mob);
                    assertTrue(mob.get("minCount").getAsInt() <= mob.get("maxCount").getAsInt(), file.getKey() + " " + mob);
                }
            }
            JsonArray steps = biome.getAsJsonArray("features");
            assertEquals(11, steps.size(), file.getKey());
            for (JsonElement step : steps) {
                String previous = "";
                for (JsonElement feature : step.getAsJsonArray()) {
                    assertPlacedFeatureExists(feature.getAsString(), file.getKey());
                    // One global order per step, otherwise Minecraft fails with "Feature order cycle found".
                    assertTrue(previous.compareTo(feature.getAsString()) < 0, file.getKey() + " order at " + feature);
                    previous = feature.getAsString();
                }
            }
        }
    }

    @Test
    void generatedPlacedFeaturesPointAtExistingConfiguredFeatures() throws IOException {
        for (Map.Entry<String, String> file : files.entrySet()) {
            if (!file.getKey().startsWith("data/iaf/worldgen/placed_feature/")) {
                continue;
            }
            String configured = JsonParser.parseString(file.getValue()).getAsJsonObject().get("feature").getAsString();
            assertTrue(exists(configured, "configured_feature"), file.getKey() + " -> " + configured);
        }
        try (Stream<Path> placed = Files.list(resources().resolve("data/iaf/worldgen/placed_feature"))) {
            for (Path path : placed.toList()) {
                String configured = read(path).get("feature").getAsString();
                assertTrue(exists(configured, "configured_feature"), path + " -> " + configured);
            }
        }
    }

    @Test
    void larchSpeciesBecomesAVanillaTreeFeatureOnLarchBlocks() throws IOException {
        JsonObject larch = generated("data/iaf/worldgen/configured_feature/larch.json");
        assertEquals("minecraft:tree", larch.get("type").getAsString());
        JsonObject config = larch.getAsJsonObject("config");
        assertEquals("iaf:larch_log", config.getAsJsonObject("trunk_provider").getAsJsonObject("state")
                .get("Name").getAsString());
        assertEquals("iaf:larch_leaves", config.getAsJsonObject("foliage_provider").getAsJsonObject("state")
                .get("Name").getAsString());
        assertEquals("minecraft:spruce_foliage_placer", config.getAsJsonObject("foliage_placer")
                .get("type").getAsString());
    }

    @Test
    void biomesSharingATemplateShareTheirTreeFeature() throws IOException {
        JsonObject rovenolth = generated("data/iaf/worldgen/biome/rovenolth_larch_forest.json");
        JsonObject vilh = generated("data/iaf/worldgen/biome/vilh_wilds_larch_forest.json");
        JsonArray rovenolthVegetal = rovenolth.getAsJsonArray("features").get(9).getAsJsonArray();
        JsonArray vilhVegetal = vilh.getAsJsonArray("features").get(9).getAsJsonArray();
        assertTrue(rovenolthVegetal.contains(new com.google.gson.JsonPrimitive("iaf:trees/larch_forest")));
        assertTrue(vilhVegetal.contains(new com.google.gson.JsonPrimitive("iaf:trees/larch_forest")));
        // Rovenolth's larch forest has variants (mossy boulders); Vil'h's has them switched off
        assertTrue(rovenolthVegetal.contains(new com.google.gson.JsonPrimitive("iaf:variant/mossy_boulders/boulders")));
        assertFalse(vilhVegetal.contains(new com.google.gson.JsonPrimitive("iaf:variant/mossy_boulders/boulders")));
        assertTrue(rovenolth.get("temperature").getAsDouble() > vilh.get("temperature").getAsDouble());
    }

    @Test
    void surfaceRuleCoversEveryLandBiome() throws IOException {
        String rule = generated("data/iaf/worldgen/noise_settings/terrumbra.json").getAsJsonObject("surface_rule")
                .toString();
        for (String path : files.keySet()) {
            if (path.startsWith("data/iaf/worldgen/biome/")) {
                String id = "iaf:" + path.substring("data/iaf/worldgen/biome/".length(), path.length() - 5);
                assertTrue(rule.contains("\"" + id + "\""), id);
            }
        }
    }

    @Test
    void generationIsDeterministicAndCheckedInOutputIsNotHandEdited() throws IOException {
        assertEquals(files, WorldgenDataGenerator.generate(source(), map()));
        Path output = Path.of(System.getProperty("iaf.worldgen.generated"));
        if (!Files.isDirectory(output)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(output)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                String relative = output.relativize(path).toString().replace('\\', '/');
                assertTrue(files.containsKey(relative), "Stale generated file " + relative);
                assertEquals(files.get(relative), Files.readString(path), "Hand-edited generated file " + relative);
            }
        }
    }

    @Test
    void mergeReplacesScalarsMergesMapsAndNullRemoves() {
        JsonObject base = JsonParser.parseString(
                "{\"flora\":{\"trees\":{\"oak\":{\"weight\":1},\"birch\":{\"weight\":2}},\"density\":3},\"relief\":{\"a\":1}}")
                .getAsJsonObject();
        JsonObject over = JsonParser.parseString(
                "{\"flora\":{\"trees\":{\"birch\":null,\"larch\":{\"weight\":5}},\"density\":6},\"relief\":null,\"x\":{\"y\":null,\"z\":1}}")
                .getAsJsonObject();
        JsonObject merged = BodyMerge.merge(base, over);
        assertEquals(JsonParser.parseString(
                "{\"flora\":{\"trees\":{\"oak\":{\"weight\":1},\"larch\":{\"weight\":5}},\"density\":6},\"x\":{\"z\":1}}"),
                merged);
        assertFalse(base.getAsJsonObject("flora").getAsJsonObject("trees").has("larch"));
    }

    private static void assertPlacedFeatureExists(String id, String where) throws IOException {
        if (id.startsWith("minecraft:")) {
            return;
        }
        assertTrue(exists(id, "placed_feature"), where + " -> " + id);
    }

    private static boolean exists(String id, String kind) {
        if (id.startsWith("minecraft:")) {
            return true;
        }
        String path = "data/iaf/worldgen/" + kind + "/" + id.substring("iaf:".length()) + ".json";
        return files.containsKey(path) || Files.isRegularFile(resources().resolve(path));
    }

    private static String biomePath(String biome) {
        return "data/iaf/worldgen/biome/" + biome.substring("iaf:".length()) + ".json";
    }

    private static JsonObject generated(String path) {
        assertTrue(files.containsKey(path), path);
        return JsonParser.parseString(files.get(path)).getAsJsonObject();
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static Path source() {
        return Path.of(System.getProperty("iaf.worldgen.source"));
    }

    private static Path map() {
        return Path.of(System.getProperty("iaf.worldgen.map"));
    }

    private static Path resources() {
        return Path.of(System.getProperty("iaf.resources"));
    }
}
