package net.picklejar.ignemadferrum.common.worldgen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

public final class WorldgenDataGenerator {
    public static final String INDEX_PATH = "data/iaf/maps/terrumbra_biome_index.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Set<String> BODY_KEYS = Set.of(
            "flora", "ground", "relief", "features", "fauna", "ambience", "climate", "variants");
    private static final String WILLOW = "iaf:willow";
    private static final int TREE_TO_ROAD = 4;
    private static final double WILLOW_COLDEST = 0.2;
    private static final double WILLOW_HOTTEST = 0.85;
    private static final double WILLOW_DRIEST = 0.35;
    private static final int RIVER_TREES = 22;
    private static final String VANILLA_PACK = "packs/iaf_vanilla_changes/";
    private static final Set<String> PACK_KEYS = Set.of(
            "pack", "color", "terrain", "biomes", "shore", "variant_selection_scale_blocks", "river_trees");
    private static final Set<String> BIOME_KEYS = Set.of("weight", "template", "patch");
    private static final Set<String> SPAWN_CATEGORIES = Set.of("monster", "creature", "ambient", "axolotls",
            "underground_water_creature", "water_creature", "water_ambient", "misc");
    private static final Set<String> SHORE_KEYS = Set.of("biome", "template", "within_water_distance_blocks");
    private static final Set<String> RELIEF_KEYS = Set.of("base_height", "height_multiplier", "ridge_strength", "cuesta_height", "rampart_height", "canyon_height", "fold_height", "fjord_height", "rock_town_height",
            "ridge_sharpness", "noise_scale", "noise_octaves", "noise_lacunarity", "noise_persistence", "transition");
    private static final Set<String> SURFACE_MATERIAL_KEYS = Set.of(
            "patches", "height_bands", "height_band_noise", "height_band_variation", "snow", "strata", "rock_layers");
    private static final Set<String> SURFACE_RULE_KEYS = Set.of("top", "under", "under_depth", "rock", "marsh", "underwater_top");
    private static final Set<String> MARSH_KEYS = Set.of("noise", "min_threshold", "rim_block", "rim_min_threshold");
    private static final List<String> STEPS = List.of("raw_generation", "lakes", "local_modifications",
            "underground_structures", "surface_structures", "strongholds", "underground_ores",
            "underground_decoration", "fluid_springs", "vegetal_decoration", "top_layer_modification");
    private static final String DEFAULT_TEMPLATE = "default";

    private WorldgenDataGenerator() {
    }

    public static void main(String[] args) throws IOException {
        Path source = null;
        Path map = null;
        Path output = null;
        boolean clean = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--source" -> source = Path.of(args[++i]);
                case "--map" -> map = Path.of(args[++i]);
                case "--output" -> output = Path.of(args[++i]);
                case "--clean" -> clean = true;
                default -> throw new IllegalArgumentException("Unknown argument " + args[i]);
            }
        }
        if (source == null || map == null || output == null) {
            throw new IllegalArgumentException("Usage: --source <worldgen-src> --map <terral_map.json> --output <dir> [--clean]");
        }
        Map<String, String> files = generate(source, map);
        if (clean && Files.exists(output)) {
            try (Stream<Path> paths = Files.walk(output)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
        for (Map.Entry<String, String> file : files.entrySet()) {
            Path target = output.resolve(file.getKey());
            Files.createDirectories(target.getParent());
            Files.writeString(target, file.getValue());
        }
        System.out.printf("Generated %d worldgen files into %s%n", files.size(), output);
    }

    public static Map<String, String> generate(Path source, Path mapFile) throws IOException {
        return new Run(source, mapFile).run();
    }

    private static final class Run {
        private final JsonObject templates;
        private final JsonObject variants;
        private final JsonObject species;
        private final JsonObject vanillaTrees;
        private final JsonObject fauna;
        private final JsonObject flora;
        private final Map<String, JsonArray> climateTags = new TreeMap<>();
        private final JsonObject noiseSettings;
        private final Map<String, String> colorNames = new LinkedHashMap<>();
        private final List<Path> packFiles;
        private final Map<String, String> files = new TreeMap<>();
        private final Map<String, String> speciesPlaced = new LinkedHashMap<>();
        private final Map<String, String> treeFeatureByContent = new LinkedHashMap<>();

        private Run(Path source, Path mapFile) throws IOException {
            templates = read(source.resolve("templates.json"));
            variants = read(source.resolve("variants.json"));
            species = read(source.resolve("species.json"));
            fauna = read(source.resolve("fauna.json"));
            flora = read(source.resolve("flora.json"));
            vanillaTrees = read(source.resolve("vanilla_trees.json"));
            noiseSettings = read(source.resolve("noise_settings.json"));
            JsonObject names = read(mapFile).getAsJsonObject("color_names");
            for (Map.Entry<String, JsonElement> entry : names.entrySet()) {
                colorNames.put(entry.getKey().toUpperCase(Locale.ROOT), entry.getValue().getAsString());
            }
            try (Stream<Path> paths = Files.list(source.resolve("packs"))) {
                packFiles = paths.filter(path -> path.toString().endsWith(".json")).sorted().toList();
            }
            require(templates.has(DEFAULT_TEMPLATE), "templates.json needs a 'default' template");
        }

        private Map<String, String> run() throws IOException {
            vanillaTrees();
            JsonObject defaults = BodyMerge.merge(new JsonObject(), templates.getAsJsonObject(DEFAULT_TEMPLATE));
            JsonObject indexPacks = new JsonObject();
            JsonObject indexProfiles = new JsonObject();
            JsonObject indexSurfaces = new JsonObject();
            JsonObject indexVariants = new JsonObject();
            JsonArray tag = new JsonArray();
            Map<String, List<String>> surfaceGroups = new LinkedHashMap<>();
            Map<String, JsonObject> surfaceGroupRules = new LinkedHashMap<>();

            for (Path packFile : packFiles) {
                String where = packFile.getFileName().toString();
                JsonObject pack = read(packFile);
                for (String key : pack.keySet()) {
                    require(PACK_KEYS.contains(key) || BODY_KEYS.contains(key), where + ": unknown key '" + key + "'");
                }
                String color = pack.get("color").getAsString().toUpperCase(Locale.ROOT);
                String name = pack.get("pack").getAsString();
                require(name.equals(colorNames.get(color)),
                        where + ": color " + color + " is named '" + colorNames.get(color) + "' on the map, not '" + name + "'");
                require(!indexPacks.has(color), where + ": color " + color + " already has a biome pack");
                String terrain = pack.get("terrain").getAsString();
                require(terrain.equals("land") || terrain.equals("water"), where + ": terrain must be land or water");
                JsonObject packBody = bodyOf(pack);

                JsonArray packBiomes = new JsonArray();
                List<BiomeEntry> entries = new ArrayList<>();
                for (Map.Entry<String, JsonElement> biome : pack.getAsJsonObject("biomes").entrySet()) {
                    JsonObject entry = biome.getValue().getAsJsonObject();
                    for (String key : entry.keySet()) {
                        require(BIOME_KEYS.contains(key) || BODY_KEYS.contains(key),
                                where + "/" + biome.getKey() + ": unknown key '" + key + "'");
                    }
                    int weight = entry.get("weight").getAsInt();
                    require(weight > 0, where + "/" + biome.getKey() + ": weight must be positive");
                    entries.add(new BiomeEntry(biome.getKey(), entry, false));
                    JsonObject choice = new JsonObject();
                    choice.addProperty("biome", "iaf:" + biome.getKey());
                    choice.addProperty("weight", weight);
                    packBiomes.add(choice);
                }
                require(!entries.isEmpty(), where + ": a biome pack needs at least one biome");
                if (pack.has("shore")) {
                    JsonObject shore = pack.getAsJsonObject("shore");
                    for (String key : shore.keySet()) {
                        require(SHORE_KEYS.contains(key), where + "/shore: unknown key '" + key + "'");
                    }
                    entries.add(new BiomeEntry(shore.get("biome").getAsString(), shore, true));
                }

                JsonObject riverTrees = riverTrees(where, pack, packBody, entries);
                double climateWeight = 0;
                double climateTemperature = 0;
                double climateDownfall = 0;
                for (BiomeEntry entry : entries) {
                    String biomeId = "iaf:" + entry.name();
                    String label = where + "/" + entry.name();
                    String templateName = entry.json().get("template").getAsString();
                    require(templates.has(templateName) && !templateName.equals(DEFAULT_TEMPLATE),
                            label + ": unknown template '" + templateName + "'");
                    JsonObject templateBody = BodyMerge.merge(defaults, templates.getAsJsonObject(templateName));
                    JsonObject body = BodyMerge.merge(BodyMerge.merge(templateBody, packBody), bodyOf(entry.json()));
                    validateVariants(label, body);
                    body = climateFauna(body, terrain);
                    climateTags(fauna, entry.name(), templateName, body);
                    climateTags(flora, entry.name(), templateName, body);
                    if (!entry.shore() && body.has("climate")) {
                        JsonObject biomeClimate = body.getAsJsonObject("climate");
                        double share = entry.json().has("weight") ? entry.json().get("weight").getAsDouble() : 1.0;
                        climateWeight += share;
                        climateTemperature += share * biomeClimate.get("temperature").getAsDouble();
                        climateDownfall += share * biomeClimate.get("downfall").getAsDouble();
                    }
                    if (entry.json().has("patch")) {
                        validatePatch(label, entry.json().getAsJsonObject("patch"));
                    }

                    String trees = treeFeature(label, body, templateBody, templateName, entry.name());
                    List<String> treeFeatures = new ArrayList<>(oldTreeFeatures(label, body, trees));
                    if (trees != null) {
                        treeFeatures.add(trees);
                    }
                    treeFeatures.addAll(zoneTreeFeatures(label, body, entry.name()));
                    if (terrain.equals("land") && grows(body)) {
                        treeFeatures.add(riverTreeFeature(where, riverTrees));
                    }
                    files.put("data/iaf/worldgen/biome/" + entry.name() + ".json", json(biomeJson(label, body, treeFeatures)));
                    tag.add(biomeId);

                    JsonObject ground = body.getAsJsonObject("ground");
                    JsonObject ruleKeys = subset(ground, SURFACE_RULE_KEYS);
                    if (!ruleKeys.isEmpty()) {
                        String signature = ruleKeys.toString();
                        surfaceGroups.computeIfAbsent(signature, ignored -> new ArrayList<>()).add(biomeId);
                        surfaceGroupRules.putIfAbsent(signature, ruleKeys);
                    }
                    JsonObject relief = body.getAsJsonObject("relief");
                    for (String key : relief.keySet()) {
                        require(RELIEF_KEYS.contains(key), label + ": unknown relief key '" + key + "'");
                    }
                    if (!relief.isEmpty()) {
                        indexProfiles.add(biomeId, relief);
                    }
                    JsonObject surface = subset(ground, SURFACE_MATERIAL_KEYS);
                    if (entry.json().has("patch")) {
                        surface.add("patches", withSlopePatch(entry.json().getAsJsonObject("patch"),
                                surface.has("patches") ? surface.getAsJsonArray("patches") : new JsonArray()));
                    }
                    indexSurfaces.add(biomeId, surface);
                    JsonObject runtime = new JsonObject();
                    runtime.add("variants", body.getAsJsonObject("variants"));
                    indexVariants.add(biomeId, runtime);
                }

                JsonObject indexPack = new JsonObject();
                indexPack.addProperty("name", name);
                indexPack.addProperty("terrain", terrain);
                indexPack.add("biomes", packBiomes);
                if (climateWeight > 0) {
                    JsonObject packClimate = new JsonObject();
                    packClimate.addProperty("temperature", Math.round(climateTemperature / climateWeight * 100) / 100.0);
                    packClimate.addProperty("downfall", Math.round(climateDownfall / climateWeight * 100) / 100.0);
                    indexPack.add("climate", packClimate);
                }
                if (pack.has("shore")) {
                    JsonObject shore = pack.getAsJsonObject("shore");
                    JsonObject indexShore = new JsonObject();
                    indexShore.addProperty("biome", "iaf:" + shore.get("biome").getAsString());
                    indexShore.addProperty("within_water_distance_blocks",
                            shore.has("within_water_distance_blocks") ? shore.get("within_water_distance_blocks").getAsInt() : 128);
                    indexPack.add("shore", indexShore);
                }
                if (pack.has("variant_selection_scale_blocks")) {
                    indexPack.add("variant_selection_scale_blocks", pack.get("variant_selection_scale_blocks"));
                }
                indexPacks.add(color, indexPack);
            }

            for (Map.Entry<String, String> color : colorNames.entrySet()) {
                require(indexPacks.has(color.getKey()),
                        "Map color " + color.getKey() + " (" + color.getValue() + ") has no biome pack in worldgen-src/packs");
            }

            JsonObject surfaceMaterials = new JsonObject();
            surfaceMaterials.add("defaults", subset(defaults.getAsJsonObject("ground"), SURFACE_MATERIAL_KEYS));
            surfaceMaterials.add("biomes", indexSurfaces);
            JsonObject index = new JsonObject();
            index.add("biome_packs", indexPacks);
            index.add("biome_terrain_profiles", indexProfiles);
            index.add("surface_materials", surfaceMaterials);
            index.add("biome_runtime", indexVariants);
            index.add("variant_definitions", variantDefinitions());
            files.put(INDEX_PATH, json(index));

            JsonObject tagJson = new JsonObject();
            tagJson.addProperty("replace", false);
            tagJson.add("values", tag);
            files.put("data/iaf/tags/worldgen/biome/terrumbra_biomes.json", json(tagJson));
            for (Map.Entry<String, JsonArray> climateTag : climateTags.entrySet()) {
                String[] id = climateTag.getKey().split(":", 2);
                JsonObject json = new JsonObject();
                json.addProperty("replace", false);
                json.add("values", climateTag.getValue());
                files.put("data/" + id[0] + "/tags/worldgen/biome/" + id[1] + ".json", json(json));
            }

            JsonObject settings = noiseSettings.deepCopy();
            int seaLevel = settings.get("sea_level").getAsInt();
            JsonArray sequence = settings.getAsJsonObject("surface_rule").getAsJsonArray("sequence");
            for (Map.Entry<String, List<String>> group : surfaceGroups.entrySet()) {
                sequence.add(surfaceRule(group.getValue(), surfaceGroupRules.get(group.getKey()), seaLevel));
            }
            files.put("data/iaf/worldgen/noise_settings/terrumbra.json", json(settings));
            return files;
        }

        private JsonObject biomeJson(String label, JsonObject body, List<String> trees) {
            JsonObject climate = body.getAsJsonObject("climate");
            JsonObject biome = new JsonObject();
            biome.add("has_precipitation", climate.get("has_precipitation"));
            biome.add("temperature", climate.get("temperature"));
            biome.add("downfall", climate.get("downfall"));
            JsonObject effects = new JsonObject();
            JsonObject ambience = body.getAsJsonObject("ambience");
            for (String key : ambience.keySet()) {
                if (key.equals("attributes")) {
                    continue;
                }
                require(Set.of("water_color", "grass_color", "foliage_color", "dry_foliage_color", "grass_color_modifier")
                        .contains(key), label + ": unknown ambience key '" + key + "'");
                effects.add(key, ambience.get(key));
            }
            biome.add("effects", effects);
            if (ambience.has("attributes")) {
                biome.add("attributes", ambience.get("attributes").deepCopy());
            }
            biome.add("carvers", new JsonArray());

            List<TreeSet<String>> steps = new ArrayList<>();
            for (int i = 0; i < STEPS.size(); i++) {
                steps.add(new TreeSet<>());
            }
            steps.get(STEPS.indexOf("vegetal_decoration")).addAll(trees);
            for (Map.Entry<String, JsonElement> feature : body.getAsJsonObject("features").entrySet()) {
                String id;
                String step = "vegetal_decoration";
                if (feature.getValue().isJsonObject()) {
                    id = feature.getValue().getAsJsonObject().get("feature").getAsString();
                    step = feature.getValue().getAsJsonObject().get("step").getAsString();
                } else {
                    id = feature.getValue().getAsString();
                }
                require(STEPS.contains(step), label + ": unknown feature step '" + step + "'");
                steps.get(STEPS.indexOf(step)).add(id);
            }
            JsonObject biomeVariants = body.getAsJsonObject("variants");
            if (biomeVariants != null && biomeVariants.has("chance") && biomeVariants.get("chance").getAsDouble() > 0.0) {
                for (String scale : new String[]{"large", "small"}) {
                    JsonArray list = biomeVariants.getAsJsonArray(scale);
                    if (list == null) {
                        continue;
                    }
                    for (JsonElement element : list) {
                        String variant = element.getAsJsonArray().get(0).getAsString();
                        JsonObject variantFeatures = variants.getAsJsonObject(variant).getAsJsonObject("features");
                        if (variantFeatures == null) {
                            continue;
                        }
                        for (Map.Entry<String, JsonElement> feature : variantFeatures.entrySet()) {
                            steps.get(STEPS.indexOf("vegetal_decoration"))
                                    .add(variantFeature(variant, feature.getKey(), feature.getValue()));
                        }
                    }
                }
            }
            JsonArray features = new JsonArray();
            for (TreeSet<String> step : steps) {
                JsonArray ids = new JsonArray();
                step.forEach(ids::add);
                features.add(ids);
            }
            biome.add("features", features);
            biome.add("spawners", spawners(label, body));
            biome.add("spawn_costs", new JsonObject());
            return biome;
        }

        private JsonObject spawners(String label, JsonObject body) {
            JsonObject spawners = new JsonObject();
            if (!body.has("fauna")) {
                return spawners;
            }
            for (Map.Entry<String, JsonElement> category : body.getAsJsonObject("fauna").entrySet()) {
                require(SPAWN_CATEGORIES.contains(category.getKey()), label + ": unknown spawn category '" + category.getKey() + "'");
                JsonArray list = new JsonArray();
                for (Map.Entry<String, JsonElement> mob : category.getValue().getAsJsonObject().entrySet()) {
                    JsonArray numbers = mob.getValue().getAsJsonArray();
                    require(numbers.size() == 3, label + ": " + mob.getKey() + " needs [weight, min, max]");
                    String type = mob.getKey().contains(":") ? mob.getKey() : "minecraft:" + mob.getKey();
                    require(!category.getKey().equals("monster") || !type.startsWith("minecraft:"),
                            label + ": vanilla monster " + type + " - terrumbra has none");
                    JsonObject entry = new JsonObject();
                    entry.addProperty("type", type);
                    entry.addProperty("weight", numbers.get(0).getAsInt());
                    entry.addProperty("minCount", numbers.get(1).getAsInt());
                    entry.addProperty("maxCount", numbers.get(2).getAsInt());
                    list.add(entry);
                }
                spawners.add(category.getKey(), list);
            }
            return spawners;
        }

        private JsonObject climateFauna(JsonObject body, String terrain) {
            double temperature = body.getAsJsonObject("climate").get("temperature").getAsDouble();
            for (Map.Entry<String, JsonElement> overlay : fauna.getAsJsonObject("climate").entrySet()) {
                JsonObject rule = overlay.getValue().getAsJsonObject();
                if (rule.has("terrain") && !rule.get("terrain").getAsString().equals(terrain)) {
                    continue;
                }
                if (!inTemperature(rule, temperature)) {
                    continue;
                }
                JsonObject over = new JsonObject();
                over.add("fauna", rule.getAsJsonObject("fauna"));
                body = BodyMerge.merge(body, over);
            }
            return body;
        }

        private void climateTags(JsonObject rules, String biome, String template, JsonObject body) {
            double temperature = body.getAsJsonObject("climate").get("temperature").getAsDouble();
            double downfall = body.getAsJsonObject("climate").get("downfall").getAsDouble();
            for (Map.Entry<String, JsonElement> tagRule : rules.getAsJsonObject("tags").entrySet()) {
                JsonObject rule = tagRule.getValue().getAsJsonObject();
                boolean match = inTemperature(rule, temperature)
                        && (!rule.has("min_downfall") || downfall >= rule.get("min_downfall").getAsDouble())
                        && (!rule.has("max_downfall") || downfall <= rule.get("max_downfall").getAsDouble())
                        && (!rule.has("templates") || contains(rule.getAsJsonArray("templates"), template))
                        && (!rule.has("biomes") || contains(rule.getAsJsonArray("biomes"), biome));
                if (match || rule.has("or_templates") && contains(rule.getAsJsonArray("or_templates"), template)) {
                    climateTags.computeIfAbsent(tagRule.getKey(), k -> new JsonArray()).add("iaf:" + biome);
                }
            }
        }

        private static boolean inTemperature(JsonObject rule, double temperature) {
            return (!rule.has("min_temperature") || temperature >= rule.get("min_temperature").getAsDouble())
                    && (!rule.has("max_temperature") || temperature <= rule.get("max_temperature").getAsDouble());
        }

        private static boolean contains(JsonArray array, String value) {
            for (JsonElement element : array) {
                if (element.getAsString().equals(value)) {
                    return true;
                }
            }
            return false;
        }

        private String treeFeature(String label, JsonObject body, JsonObject templateBody, String templateName,
                                   String biomeName) {
            JsonObject flora = body.getAsJsonObject("flora");
            JsonElement densityElement = flora.get("density");
            require(densityElement != null && densityElement.getAsJsonPrimitive().isNumber(),
                    label + ": flora.density must be a number after merging (multipliers belong to variants)");
            double density = densityElement.getAsDouble();
            JsonObject trees = flora.getAsJsonObject("trees");
            if (density <= 0.0 || trees == null || trees.isEmpty()) {
                return null;
            }

            JsonObject selector = treeSelector(label, trees);
            JsonArray placement = treePlacement(density, null);

            String content = selector + "|" + placement;
            String existing = treeFeatureByContent.get(content);
            if (existing != null) {
                return existing;
            }
            boolean templateTrees = flora.equals(templateBody.getAsJsonObject("flora"));
            String name = "trees/" + (templateTrees ? templateName : biomeName);
            String id = "iaf:" + name;
            JsonObject placedFeature = new JsonObject();
            placedFeature.addProperty("feature", id);
            placedFeature.add("placement", placement);
            files.put("data/iaf/worldgen/configured_feature/" + name + ".json", json(selector));
            files.put("data/iaf/worldgen/placed_feature/" + name + ".json", json(placedFeature));
            treeFeatureByContent.put(content, id);
            return id;
        }

        private List<String> oldTreeFeatures(String label, JsonObject body, String baseTrees) {
            List<String> ids = new ArrayList<>();
            JsonObject biomeVariants = body.getAsJsonObject("variants");
            if (baseTrees == null || biomeVariants == null || !biomeVariants.has("chance")
                    || biomeVariants.get("chance").getAsDouble() <= 0.0) {
                return ids;
            }
            double density = body.getAsJsonObject("flora").get("density").getAsDouble();
            for (String scale : new String[]{"large", "small"}) {
                JsonArray list = biomeVariants.getAsJsonArray(scale);
                if (list == null) {
                    continue;
                }
                for (JsonElement element : list) {
                    String variant = element.getAsJsonArray().get(0).getAsString();
                    JsonObject flora = variants.getAsJsonObject(variant).getAsJsonObject("flora");
                    if (flora == null || !flora.has("old_trees")) {
                        continue;
                    }
                    String name = baseTrees.substring("iaf:".length()) + "/" + variant;
                    JsonObject placedFeature = new JsonObject();
                    placedFeature.addProperty("feature", "iaf:" + name);
                    placedFeature.add("placement", treePlacement(density, variant));
                    files.put("data/iaf/worldgen/configured_feature/" + name + ".json",
                            json(treeSelector(label, flora.getAsJsonObject("old_trees").getAsJsonObject("trees"))));
                    files.put("data/iaf/worldgen/placed_feature/" + name + ".json", json(placedFeature));
                    ids.add("iaf:" + name);
                }
            }
            return ids;
        }

        private static boolean grows(JsonObject body) {
            JsonObject flora = body.getAsJsonObject("flora");
            return flora != null && flora.has("trees") && !flora.getAsJsonObject("trees").isEmpty();
        }

        private JsonObject riverTrees(String where, JsonObject pack, JsonObject packBody, List<BiomeEntry> entries) {
            if (pack.has("river_trees")) {
                return pack.getAsJsonObject("river_trees");
            }
            Map<String, Double> weights = new TreeMap<>();
            boolean mild = false;
            for (BiomeEntry entry : entries) {
                JsonObject template = templates.getAsJsonObject(entry.json().get("template").getAsString());
                JsonObject body = BodyMerge.merge(BodyMerge.merge(
                        BodyMerge.merge(templates.getAsJsonObject(DEFAULT_TEMPLATE), template), packBody), bodyOf(entry.json()));
                if (!grows(body)) {
                    continue;
                }
                JsonObject climate = body.getAsJsonObject("climate");
                double temperature = climate.get("temperature").getAsDouble();
                mild |= temperature >= WILLOW_COLDEST && temperature <= WILLOW_HOTTEST
                        && climate.get("downfall").getAsDouble() >= WILLOW_DRIEST;
                for (JsonElement tree : body.getAsJsonObject("flora").getAsJsonObject("trees").asMap().values()) {
                    weights.merge(tree.getAsJsonObject().get("species").getAsString(),
                            tree.getAsJsonObject().get("weight").getAsDouble(), Double::sum);
                }
            }
            if (mild) {
                double others = weights.entrySet().stream().filter(entry -> !entry.getKey().equals(WILLOW))
                        .mapToDouble(Map.Entry::getValue).sum();
                weights.put(WILLOW, others == 0.0 ? 1.0 : others * 0.5);
            }
            JsonObject trees = new JsonObject();
            weights.forEach((species, weight) -> {
                JsonObject tree = new JsonObject();
                tree.addProperty("species", species);
                tree.addProperty("weight", weight);
                trees.add(species, tree);
            });
            return trees;
        }

        private String riverTreeFeature(String where, JsonObject trees) {
            String name = "trees/river/" + where.substring(0, where.length() - ".json".length());
            String id = "iaf:" + name;
            JsonArray placement = new JsonArray();
            JsonObject count = type("minecraft:count");
            count.addProperty("count", RIVER_TREES);
            placement.add(count);
            placement.add(type("minecraft:in_square"));
            JsonObject shore = type("iaf:river_shore");
            shore.addProperty("min", 2);
            shore.addProperty("max", 26);
            JsonObject stretch = new JsonObject();
            stretch.addProperty("kind", 1);
            stretch.addProperty("from", 0.36);
            shore.add("stretch", stretch);
            placement.add(shore);
            JsonObject heightmap = type("minecraft:heightmap");
            heightmap.addProperty("heightmap", "OCEAN_FLOOR");
            placement.add(heightmap);
            placement.add(type("minecraft:biome"));
            placement.add(offRoad());
            JsonObject placedFeature = new JsonObject();
            placedFeature.addProperty("feature", id);
            placedFeature.add("placement", placement);
            files.put("data/iaf/worldgen/configured_feature/" + name + ".json", json(treeSelector(where, trees)));
            files.put("data/iaf/worldgen/placed_feature/" + name + ".json", json(placedFeature));
            return id;
        }

        private JsonObject treeSelector(String label, JsonObject trees) {
            List<String> placed = new ArrayList<>();
            List<Double> weights = new ArrayList<>();
            for (Map.Entry<String, JsonElement> tree : trees.entrySet()) {
                JsonObject treeJson = tree.getValue().getAsJsonObject();
                require(treeJson.has("species") && treeJson.has("weight"),
                        label + ": tree '" + tree.getKey() + "' needs species and weight");
                placed.add(speciesFeature(label, treeJson.get("species").getAsString()));
                weights.add(treeJson.get("weight").getAsDouble());
            }
            JsonArray choices = new JsonArray();
            for (int i = 0; i < placed.size() - 1; i++) {
                double remaining = weights.subList(i, weights.size()).stream().mapToDouble(Double::doubleValue).sum();
                JsonObject choice = new JsonObject();
                choice.addProperty("feature", placed.get(i));
                choice.addProperty("chance", Math.round(weights.get(i) / remaining * 10_000.0) / 10_000.0);
                choices.add(choice);
            }
            JsonObject selectorConfig = new JsonObject();
            selectorConfig.add("features", choices);
            selectorConfig.addProperty("default", placed.get(placed.size() - 1));
            JsonObject selector = new JsonObject();
            selector.addProperty("type", "minecraft:random_selector");
            selector.add("config", selectorConfig);
            return selector;
        }

        private List<String> zoneTreeFeatures(String label, JsonObject body, String biomeName) {
            List<String> ids = new ArrayList<>();
            JsonObject flora = body.getAsJsonObject("flora");
            if (flora == null || !flora.has("zones")) {
                return ids;
            }
            JsonArray zones = flora.getAsJsonArray("zones");
            for (int i = 0; i < zones.size(); i++) {
                JsonObject zone = zones.get(i).getAsJsonObject();
                for (String key : zone.keySet()) {
                    require(Set.of("min_y", "max_y", "density", "trees").contains(key),
                            label + ": flora.zones[" + i + "]: unknown key '" + key + "'");
                }
                require(zone.has("min_y") && zone.has("max_y") && zone.has("density") && zone.has("trees"),
                        label + ": flora.zones[" + i + "] needs min_y, max_y, density and trees");
                JsonObject trees = zone.getAsJsonObject("trees");
                double density = zone.get("density").getAsDouble();
                if (density <= 0.0 || trees.isEmpty()) {
                    continue;
                }
                JsonArray placement = treePlacement(density, null);
                JsonObject range = type("iaf:y_range");
                range.addProperty("min", zone.get("min_y").getAsInt());
                range.addProperty("max", zone.get("max_y").getAsInt());
                placement.add(range);
                String name = "trees/" + biomeName + "_zone" + i;
                JsonObject placedFeature = new JsonObject();
                placedFeature.addProperty("feature", "iaf:" + name);
                placedFeature.add("placement", placement);
                files.put("data/iaf/worldgen/configured_feature/" + name + ".json", json(treeSelector(label, trees)));
                files.put("data/iaf/worldgen/placed_feature/" + name + ".json", json(placedFeature));
                ids.add("iaf:" + name);
            }
            return ids;
        }

        private JsonArray treePlacement(double density, String variant) {
            JsonArray placement = new JsonArray();
            JsonObject count = type("iaf:tree_count");
            count.addProperty("density", density);
            if (variant != null) {
                count.addProperty("variant", variant);
            }
            placement.add(count);
            JsonObject water = type("minecraft:surface_water_depth_filter");
            water.addProperty("max_water_depth", 0);
            placement.add(water);
            JsonObject heightmap = type("minecraft:heightmap");
            heightmap.addProperty("heightmap", "OCEAN_FLOOR");
            placement.add(heightmap);
            placement.add(type("minecraft:biome"));
            placement.add(offRoad());
            return placement;
        }

        private static JsonObject offRoad() {
            JsonObject filter = type("iaf:off_road");
            filter.addProperty("reach", TREE_TO_ROAD);
            return filter;
        }

        private String speciesFeature(String label, String speciesId) {
            String cached = speciesPlaced.get(speciesId);
            if (cached != null) {
                return cached;
            }
            require(species.has(speciesId), label + ": unknown species '" + speciesId + "'");
            JsonObject spec = species.getAsJsonObject(speciesId);
            String result;
            if (spec.has("placed")) {
                result = spec.get("placed").getAsString();
            } else {
                require(speciesId.startsWith("iaf:"), "Species " + speciesId + " must be iaf: or name a placed feature");
                String name = speciesId.substring("iaf:".length());
                JsonObject configured;
                if (spec.has("feature")) {
                    configured = spec.getAsJsonObject("feature").deepCopy();
                } else {
                    require(spec.has("tree"), "Species " + speciesId + " needs a tree or a feature");
                    configured = grown(spec);
                }
                JsonArray placement = new JsonArray();
                if (spec.has("sapling")) {
                    JsonObject state = new JsonObject();
                    state.addProperty("Name", spec.get("sapling").getAsString());
                    JsonObject predicate = type("minecraft:would_survive");
                    predicate.add("state", state);
                    JsonObject filter = type("minecraft:block_predicate_filter");
                    filter.add("predicate", predicate);
                    placement.add(filter);
                }
                JsonObject placedFeature = new JsonObject();
                placedFeature.addProperty("feature", speciesId);
                placedFeature.add("placement", placement);
                files.put("data/iaf/worldgen/configured_feature/" + name + ".json", json(configured));
                files.put("data/iaf/worldgen/placed_feature/" + name + "_checked.json", json(placedFeature));
                result = "iaf:" + name + "_checked";
            }
            speciesPlaced.put(speciesId, result);
            return result;
        }

        private static JsonObject grown(JsonObject spec) {
            JsonObject config = spec.getAsJsonObject("tree").deepCopy();
            for (String part : new String[]{"log", "leaves", "blossom"}) {
                if (spec.has(part)) {
                    config.add(part, spec.get(part).deepCopy());
                }
            }
            JsonObject configured = type("iaf:grown_tree");
            configured.add("config", config);
            return configured;
        }

        private void vanillaTrees() {
            for (Map.Entry<String, JsonElement> entry : vanillaTrees.entrySet()) {
                JsonObject replacement = entry.getValue().getAsJsonObject();
                String name = replacement.get("species").getAsString();
                require(species.has(name) && species.getAsJsonObject(name).has("tree"), entry.getKey() + ": unknown species " + name);
                JsonObject configured = grown(species.getAsJsonObject(name));
                if (replacement.has("nest")) {
                    configured.getAsJsonObject("config").add("nest", replacement.get("nest"));
                }
                files.put(VANILLA_PACK + "data/minecraft/worldgen/configured_feature/"
                        + entry.getKey().substring("minecraft:".length()) + ".json", json(configured));
            }
        }

        private String variantFeature(String variant, String key, JsonElement spec) {
            String configured = spec.isJsonObject() ? spec.getAsJsonObject().get("feature").getAsString() : spec.getAsString();
            int count = spec.isJsonObject() && spec.getAsJsonObject().has("count") ? spec.getAsJsonObject().get("count").getAsInt() : 1;
            String name = "variant/" + variant + "/" + key;
            JsonArray placement = new JsonArray();
            JsonObject countJson = type("minecraft:count");
            countJson.addProperty("count", count);
            placement.add(countJson);
            placement.add(type("minecraft:in_square"));
            JsonObject heightmap = type("minecraft:heightmap");
            heightmap.addProperty("heightmap", "MOTION_BLOCKING");
            placement.add(heightmap);
            placement.add(type("minecraft:biome"));
            JsonObject filter = type("iaf:in_variant");
            filter.addProperty("variant", variant);
            placement.add(filter);
            JsonObject placed = new JsonObject();
            placed.addProperty("feature", configured);
            placed.add("placement", placement);
            files.put("data/iaf/worldgen/placed_feature/" + name + ".json", json(placed));
            return "iaf:" + name;
        }

        private JsonObject variantDefinitions() {
            JsonObject definitions = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : variants.entrySet()) {
                JsonObject variant = entry.getValue().getAsJsonObject();
                JsonObject definition = new JsonObject();
                JsonObject relief = variant.has("relief") ? variant.getAsJsonObject("relief") : new JsonObject();
                definition.addProperty("height_boost", relief.has("height_boost") ? relief.get("height_boost").getAsDouble() : 0.0);
                definition.addProperty("hill_factor", relief.has("hill_factor") ? relief.get("hill_factor").getAsDouble() : 1.0);
                double treeFactor = 1.0;
                JsonObject flora = variant.getAsJsonObject("flora");
                if (flora != null && flora.has("density")) {
                    String density = flora.get("density").getAsString();
                    require(density.startsWith("x"), "variant " + entry.getKey() + ": flora.density must be a multiplier like x2.5");
                    treeFactor = Double.parseDouble(density.substring(1));
                }
                definition.addProperty("tree_factor", treeFactor);
                definition.addProperty("old_tree_chance", flora != null && flora.has("old_trees")
                        ? flora.getAsJsonObject("old_trees").get("chance").getAsDouble() : 0.0);
                definitions.add(entry.getKey(), definition);
            }
            return definitions;
        }

        private void validateVariants(String label, JsonObject body) {
            JsonObject biomeVariants = body.getAsJsonObject("variants");
            if (biomeVariants == null) {
                return;
            }
            for (String scale : new String[]{"large", "small"}) {
                JsonArray list = biomeVariants.getAsJsonArray(scale);
                if (list == null) {
                    continue;
                }
                for (JsonElement element : list) {
                    String variant = element.getAsJsonArray().get(0).getAsString();
                    require(variants.has(variant), label + ": unknown variant '" + variant + "'");
                    String variantScale = variants.getAsJsonObject(variant).get("scale").getAsString();
                    require(variantScale.equals("all") || variantScale.equals(scale),
                            label + ": variant '" + variant + "' is " + variantScale + ", not " + scale);
                }
            }
        }

        private void validatePatch(String label, JsonObject patch) {
            require(patch.has("when") && patch.getAsJsonObject("when").keySet().equals(Set.of("slope_min")),
                    label + ": a patch needs when: { slope_min }");
            require(patch.keySet().equals(Set.of("when", "ground"))
                            && patch.getAsJsonObject("ground").keySet().equals(Set.of("top")),
                    label + ": a patch can only set ground.top");
        }
    }

    private static JsonArray withSlopePatch(JsonObject patch, JsonArray patches) {
        double slope = patch.getAsJsonObject("when").get("slope_min").getAsDouble();
        JsonObject steep = new JsonObject();
        steep.addProperty("block", patch.getAsJsonObject("ground").get("top").getAsString());
        steep.addProperty("noise", "iaf:terrumbra_surface_grain");
        steep.addProperty("min_threshold", -1.0);
        steep.addProperty("max_threshold", 1.0);
        steep.addProperty("min_neighbor_height_difference", Math.max(3, (int) Math.ceil(slope * 5)));
        JsonArray result = new JsonArray();
        result.add(steep);
        result.addAll(patches);
        return result;
    }

    private static JsonObject surfaceRule(List<String> biomes, JsonObject ground, int seaLevel) {
        JsonArray sequence = new JsonArray();
        if (ground.has("marsh")) {
            sequence.add(marshRule(ground.getAsJsonObject("marsh"), seaLevel));
        }
        if (ground.has("underwater_top")) {
            sequence.add(underwaterRule(ground.getAsJsonArray("underwater_top")));
            if (ground.has("marsh")) {
                sequence.add(marshFloorRule(ground.getAsJsonObject("marsh"), ground.getAsJsonArray("underwater_top"), seaLevel));
            }
        }
        if (ground.has("top")) {
            if (ground.get("top").isJsonArray()) {
                JsonObject top = type("minecraft:stone_depth");
                top.addProperty("offset", 0);
                top.addProperty("add_surface_depth", false);
                top.addProperty("secondary_depth_range", 0);
                top.addProperty("surface_type", "floor");
                sequence.add(condition(top, underwaterBlocks(ground.getAsJsonArray("top"))));
            } else {
                sequence.add(depthRule(0, "floor", ground.get("top").getAsString()));
            }
        }
        if (ground.has("under") && ground.has("under_depth") && ground.get("under_depth").getAsInt() > 0) {
            sequence.add(depthRule(ground.get("under_depth").getAsInt(), "floor", ground.get("under").getAsString()));
        }
        if (ground.has("rock")) {
            sequence.add(depthRule(384, "floor", ground.get("rock").getAsString()));
            sequence.add(depthRule(384, "ceiling", ground.get("rock").getAsString()));
        }
        JsonObject biomeCondition = type("minecraft:biome");
        JsonArray biomeIs = new JsonArray();
        biomes.forEach(biomeIs::add);
        biomeCondition.add("biome_is", biomeIs);
        JsonObject then = type("minecraft:sequence");
        then.add("sequence", sequence);
        JsonObject rule = type("minecraft:condition");
        rule.add("if_true", biomeCondition);
        rule.add("then_run", then);
        return rule;
    }

    private static JsonObject marshRule(JsonObject marsh, int seaLevel) {
        for (String key : marsh.keySet()) {
            require(MARSH_KEYS.contains(key), "ground.marsh: unknown key '" + key + "'");
        }
        require(marsh.has("noise") && marsh.has("min_threshold"), "ground.marsh needs noise and min_threshold");
        require(marsh.has("rim_block") == marsh.has("rim_min_threshold"), "ground.marsh: rim_block and rim_min_threshold go together");
        JsonObject noise = type("minecraft:noise_threshold");
        noise.add("noise", marsh.get("noise"));
        noise.add("min_threshold", marsh.get("min_threshold"));
        noise.addProperty("max_threshold", Double.MAX_VALUE);
        JsonObject water = new JsonObject();
        water.addProperty("Name", "minecraft:water");
        JsonObject properties = new JsonObject();
        properties.addProperty("level", "0");
        water.add("Properties", properties);
        JsonObject block = type("minecraft:block");
        block.add("result_state", water);

        JsonObject belowSea = type("minecraft:not");
        belowSea.add("invert", yAbove(seaLevel));
        JsonObject rule = condition(noise, block);
        if (marsh.has("rim_block")) {
            JsonObject rimNoise = type("minecraft:noise_threshold");
            rimNoise.add("noise", marsh.get("noise"));
            rimNoise.add("min_threshold", marsh.get("rim_min_threshold"));
            rimNoise.addProperty("max_threshold", Double.MAX_VALUE);
            JsonObject rimState = new JsonObject();
            rimState.addProperty("Name", marsh.get("rim_block").getAsString());
            JsonObject rim = type("minecraft:block");
            rim.add("result_state", rimState);
            JsonArray both = new JsonArray();
            both.add(rule);
            both.add(condition(rimNoise, rim));
            rule = type("minecraft:sequence");
            rule.add("sequence", both);
        }
        rule = condition(belowSea, rule);
        rule = condition(yAbove(seaLevel - 1), rule);
        JsonObject top = type("minecraft:stone_depth");
        top.addProperty("offset", 0);
        top.addProperty("add_surface_depth", false);
        top.addProperty("secondary_depth_range", 0);
        top.addProperty("surface_type", "floor");
        return condition(top, rule);
    }

    private static JsonObject underwaterRule(JsonArray entries) {
        JsonObject sequence = underwaterBlocks(entries);
        JsonObject aboveWater = type("minecraft:water");
        aboveWater.addProperty("offset", -1);
        aboveWater.addProperty("surface_depth_multiplier", 0);
        aboveWater.addProperty("add_stone_depth", false);
        JsonObject underWater = type("minecraft:not");
        underWater.add("invert", aboveWater);
        JsonObject top = type("minecraft:stone_depth");
        top.addProperty("offset", 0);
        top.addProperty("add_surface_depth", false);
        top.addProperty("secondary_depth_range", 0);
        top.addProperty("surface_type", "floor");
        return condition(top, condition(underWater, sequence));
    }

    private static JsonObject marshFloorRule(JsonObject marsh, JsonArray entries, int seaLevel) {
        JsonObject noise = type("minecraft:noise_threshold");
        noise.add("noise", marsh.get("noise"));
        noise.add("min_threshold", marsh.get("min_threshold"));
        noise.addProperty("max_threshold", Double.MAX_VALUE);
        JsonObject belowTop = type("minecraft:not");
        belowTop.add("invert", yAbove(seaLevel - 1));
        JsonObject second = type("minecraft:stone_depth");
        second.addProperty("offset", 1);
        second.addProperty("add_surface_depth", false);
        second.addProperty("secondary_depth_range", 0);
        second.addProperty("surface_type", "floor");
        return condition(second, condition(yAbove(seaLevel - 2), condition(belowTop, condition(noise, underwaterBlocks(entries)))));
    }

    private static JsonObject underwaterBlocks(JsonArray entries) {
        JsonArray choices = new JsonArray();
        for (JsonElement element : entries) {
            JsonObject entry = element.getAsJsonObject();
            JsonObject state = new JsonObject();
            state.addProperty("Name", entry.get("block").getAsString());
            JsonObject block = type("minecraft:block");
            block.add("result_state", state);
            if (entry.has("noise")) {
                JsonObject noise = type("minecraft:noise_threshold");
                noise.add("noise", entry.get("noise"));
                noise.add("min_threshold", entry.get("min_threshold"));
                noise.addProperty("max_threshold", Double.MAX_VALUE);
                choices.add(condition(noise, block));
            } else {
                choices.add(block);
            }
        }
        JsonObject sequence = type("minecraft:sequence");
        sequence.add("sequence", choices);
        return sequence;
    }

    private static JsonObject yAbove(int y) {
        JsonObject anchor = new JsonObject();
        anchor.addProperty("absolute", y);
        JsonObject yAbove = type("minecraft:y_above");
        yAbove.add("anchor", anchor);
        yAbove.addProperty("surface_depth_multiplier", 0);
        yAbove.addProperty("add_stone_depth", false);
        return yAbove;
    }

    private static JsonObject condition(JsonObject test, JsonObject then) {
        JsonObject rule = type("minecraft:condition");
        rule.add("if_true", test);
        rule.add("then_run", then);
        return rule;
    }

    private static JsonObject depthRule(int offset, String surface, String block) {
        JsonObject depth = type("minecraft:stone_depth");
        depth.addProperty("offset", offset);
        depth.addProperty("add_surface_depth", false);
        depth.addProperty("secondary_depth_range", 0);
        depth.addProperty("surface_type", surface);
        JsonObject state = new JsonObject();
        state.addProperty("Name", block);
        JsonObject result = type("minecraft:block");
        result.add("result_state", state);
        JsonObject rule = type("minecraft:condition");
        rule.add("if_true", depth);
        rule.add("then_run", result);
        return rule;
    }

    private static JsonObject bodyOf(JsonObject json) {
        JsonObject body = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (BODY_KEYS.contains(entry.getKey())) {
                body.add(entry.getKey(), entry.getValue().deepCopy());
            }
        }
        return body;
    }

    private static JsonObject subset(JsonObject json, Set<String> keys) {
        JsonObject result = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (keys.contains(entry.getKey())) {
                result.add(entry.getKey(), entry.getValue().deepCopy());
            }
        }
        return result;
    }

    private static JsonObject type(String type) {
        JsonObject json = new JsonObject();
        json.addProperty("type", type);
        return json;
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static String json(JsonElement element) {
        return GSON.toJson(element) + "\n";
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private record BiomeEntry(String name, JsonObject json, boolean shore) {
    }
}
