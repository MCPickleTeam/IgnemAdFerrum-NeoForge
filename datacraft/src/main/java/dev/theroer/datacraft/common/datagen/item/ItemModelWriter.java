package dev.theroer.datacraft.common.datagen.item;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import dev.theroer.datacraft.common.spec.ItemEntry;

import static dev.theroer.datacraft.common.datagen.util.JsonWriters.writeJson;

public final class ItemModelWriter {
    private final Path assetsDir;
    private final Function<String, String> namespaced;

    public ItemModelWriter(Path assetsDir, Function<String, String> namespaced) {
        this.assetsDir = assetsDir;
        this.namespaced = namespaced;
    }

    public void write(List<ItemEntry> items) throws IOException {
        for (ItemEntry item : items) {
            Map<String, Object> model = new LinkedHashMap<>();
            model.put("parent", item.modelParent());
            model.put("textures", Map.of("layer0", namespaced.apply("item/" + item.texture())));
            if (item.modelScale() != 1.0f) {
                double s = item.modelScale();
                Map<String, Object> display = new LinkedHashMap<>();
                display.put("thirdperson_righthand", Map.of(
                        "rotation", List.of(0, 90, -45),
                        "translation", List.of(0, 1, -3),
                        "scale", List.of(0.55 * s, 0.55 * s, 0.55 * s)));
                display.put("thirdperson_lefthand", Map.of(
                        "rotation", List.of(0, 90, 45),
                        "translation", List.of(0, 1, -3),
                        "scale", List.of(0.55 * s, 0.55 * s, 0.55 * s)));
                display.put("firstperson_righthand", Map.of(
                        "rotation", List.of(0, -90, 25),
                        "translation", List.of(1.13, 3.2, 1.13),
                        "scale", List.of(0.68 * s, 0.68 * s, 0.68 * s)));
                display.put("firstperson_lefthand", Map.of(
                        "rotation", List.of(0, 90, -25),
                        "translation", List.of(1.13, 3.2, 1.13),
                        "scale", List.of(0.68 * s, 0.68 * s, 0.68 * s)));
                model.put("display", display);
            }
            writeJson(assetsDir.resolve("models").resolve("item").resolve(item.id() + ".json"), model);
        }
    }
}
