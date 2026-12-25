package net.picklejar.ignemadferrum.common.catalog.blocks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

final class ShapedRecipes {
    private ShapedRecipes() {
    }

    static void write(Path resources, String id, int count, List<String> pattern, Map<Character, String> key) throws IOException {
        Path file = resources.resolve("data/iaf/recipe/" + id + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{ \"type\": \"minecraft:crafting_shaped\", \"category\": \"building\", \"pattern\": ["
                + pattern.stream().map(row -> "\"" + row + "\"").collect(Collectors.joining(", ")) + "], \"key\": { "
                + new TreeMap<>(key).entrySet().stream().map(entry -> "\"" + entry.getKey() + "\": \"" + entry.getValue() + "\"")
                .collect(Collectors.joining(", ")) + " }, \"result\": { \"id\": \"iaf:" + id + "\", \"count\": " + count + " } }\n",
                StandardCharsets.UTF_8);
    }
}
