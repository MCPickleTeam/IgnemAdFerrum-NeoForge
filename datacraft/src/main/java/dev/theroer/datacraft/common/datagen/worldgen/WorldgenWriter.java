package dev.theroer.datacraft.common.datagen.worldgen;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.theroer.datacraft.common.datagen.block.GeneratedBlock;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.WorldgenSettings;
import dev.theroer.datacraft.common.spec.WorldgenSettings.Defaults;

import static dev.theroer.datacraft.common.datagen.util.JsonWriters.writeJson;

public final class WorldgenWriter {
    private final Path dataDir;
    private final Function<String, String> namespaced;

    public WorldgenWriter(Path dataDir, Function<String, String> namespaced) {
        this.dataDir = dataDir;
        this.namespaced = namespaced;
    }

    public void write(List<BlockEntry> entries, List<GeneratedBlock> blocks) throws IOException {
        Map<String, List<GeneratedBlock>> byBase = blocks.stream()
                .collect(Collectors.groupingBy(block -> block.entry().id()));
        List<WorldgenSettings> configs = new ArrayList<>();
        for (BlockEntry entry : entries) {
            if (entry.worldgen() == null || !entry.worldgen().enabled()) {
                continue;
            }
            List<GeneratedBlock> variants = byBase.getOrDefault(entry.id(), List.of());
            writeConfigured(entry.worldgen(), variants);
            writePlaced(entry.worldgen());
            configs.add(entry.worldgen());
        }
        writeBiomeModifier(configs);
    }

    private void writeConfigured(WorldgenSettings worldgen, List<GeneratedBlock> variants) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "minecraft:ore");
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("size", worldgen.defaults().veinSize());
        config.put("discard_chance_on_air_exposure", 0.0);
        List<Object> targets = new ArrayList<>();
        for (GeneratedBlock variant : variants) {
            if (!variant.usesOverlay()) {
                continue;
            }
            Map<String, Object> state = Map.of("Name", namespaced.apply(variant.name()));
            Map<String, Object> target = Map.of(
                    "predicate_type", "minecraft:tag_match",
                    "tag", variant.host().targetTag());
            targets.add(Map.of("state", state, "target", target));
        }
        config.put("targets", targets);
        payload.put("config", config);
        writeJson(dataDir.resolve("worldgen").resolve("configured_feature")
                .resolve(worldgen.featureName() + ".json"), payload);
    }

    private void writePlaced(WorldgenSettings worldgen) throws IOException {
        Defaults defaults = worldgen.defaults();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("feature", namespaced.apply(worldgen.featureName()));
        List<Object> placement = new ArrayList<>();
        placement.add(Map.of("type", "minecraft:count", "count", Math.max(0, defaults.veinsPerChunk())));
        placement.add(Map.of("type", "minecraft:in_square"));
        placement.add(Map.of(
                "type", "minecraft:height_range",
                "height", Map.of(
                        "type", "minecraft:uniform",
                        "min_inclusive", Map.of("absolute", defaults.minY()),
                        "max_inclusive", Map.of("absolute", defaults.maxY()))));
        placement.add(Map.of("type", "minecraft:biome"));
        payload.put("placement", placement);
        writeJson(dataDir.resolve("worldgen").resolve("placed_feature")
                .resolve(worldgen.featureName() + ".json"), payload);
    }

    private void writeBiomeModifier(List<WorldgenSettings> settings) throws IOException {
        if (settings.isEmpty()) {
            return;
        }
        List<String> features = settings.stream()
                .map(spec -> namespaced.apply(spec.featureName()))
                .toList();
        Map<String, Object> payload = Map.of(
                "type", "neoforge:add_features",
                "biomes", "#minecraft:is_overworld",
                "features", features,
                "step", "underground_ores");
        writeJson(dataDir.resolve("neoforge").resolve("biome_modifier").resolve("add_overworld_ores.json"), payload);
    }
}
