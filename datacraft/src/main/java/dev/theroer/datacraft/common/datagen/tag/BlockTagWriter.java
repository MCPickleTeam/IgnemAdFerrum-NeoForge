package dev.theroer.datacraft.common.datagen.tag;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import dev.theroer.datacraft.common.datagen.block.GeneratedBlock;
import dev.theroer.datacraft.common.spec.BlockEntry;

import static dev.theroer.datacraft.common.datagen.util.JsonWriters.writeJson;

public final class BlockTagWriter {
    private final Path dataRoot;
    private final Function<String, String> namespaced;

    public BlockTagWriter(Path dataRoot, Function<String, String> namespaced) {
        this.dataRoot = dataRoot;
        this.namespaced = namespaced;
    }

    public void write(List<BlockEntry> entries, List<GeneratedBlock> variants) throws IOException {
        Map<String, List<String>> tags = new HashMap<>();
        for (BlockEntry entry : entries) {
            for (String tag : entry.blockTags()) {
                tags.computeIfAbsent(tag, key -> new ArrayList<>());
            }
        }
        if (tags.isEmpty()) {
            return;
        }
        for (GeneratedBlock variant : variants) {
            for (String tag : variant.entry().blockTags()) {
                tags.computeIfAbsent(tag, key -> new ArrayList<>()).add(namespaced.apply(variant.name()));
            }
        }
        for (Map.Entry<String, List<String>> entry : tags.entrySet()) {
            if (entry.getValue().isEmpty()) {
                continue;
            }
            Map<String, Object> payload = Map.of(
                    "replace", false,
                    "values", entry.getValue());
            Path path = resolveTagPath(entry.getKey());
            writeJson(path, payload);
        }
    }

    private Path resolveTagPath(String tag) {
        String namespace = "minecraft";
        String path = tag;
        if (tag.contains(":")) {
            String[] parts = tag.split(":", 2);
            namespace = parts[0];
            path = parts[1];
        }
        Path base = dataRoot.resolve(namespace).resolve("tags").resolve("block");
        String[] segments = path.split("/");
        for (int i = 0; i < segments.length - 1; i++) {
            base = base.resolve(segments[i]);
        }
        return base.resolve(segments[segments.length - 1] + ".json");
    }
}
