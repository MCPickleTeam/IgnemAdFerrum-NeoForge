package dev.theroer.datacraft.common.datagen.item;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static dev.theroer.datacraft.common.datagen.util.JsonWriters.writeJson;

public final class ItemDescriptorWriter {
    private final Path assetsDir;
    private final Function<String, String> namespaced;

    public ItemDescriptorWriter(Path assetsDir, Function<String, String> namespaced) {
        this.assetsDir = assetsDir;
        this.namespaced = namespaced;
    }

    public void write(Set<String> itemNames) throws IOException {
        for (String name : itemNames) {
            Map<String, Object> payload = Map.of(
                    "model", Map.of(
                            "type", "minecraft:model",
                            "model", namespaced.apply("item/" + name)));
            writeJson(assetsDir.resolve("items").resolve(name + ".json"), payload);
        }
    }
}
