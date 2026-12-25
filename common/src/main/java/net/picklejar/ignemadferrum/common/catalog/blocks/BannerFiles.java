package net.picklejar.ignemadferrum.common.catalog.blocks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;

public final class BannerFiles {
    private BannerFiles() {
    }

    public static void generate(Path resources) throws IOException {
        for (String color : WoolBlocks.COLORS) {
            String id = color + "_long_banner";
            write(resources, "assets/iaf/blockstates/" + id, "{ \"variants\": { \"\": { \"model\": \"minecraft:block/banner\" } } }");
            write(resources, "assets/iaf/items/" + id, "{ \"model\": { \"type\": \"minecraft:special\", \"base\": \"iaf:item/held_banner\", "
                    + "\"model\": { \"type\": \"iaf:banner\", \"color\": \"" + color + "\", \"long\": true }, \"transformation\": { "
                    + "\"left_rotation\": [0.0, 0.0, 0.0, 1.0], \"right_rotation\": [0.0, 0.0, 0.0, 1.0], "
                    + "\"scale\": [0.6666667, -0.6666667, -0.6666667], \"translation\": [0.5, 0.0, 0.5] } } }");
            write(resources, "data/iaf/recipe/" + id, "{ \"type\": \"minecraft:crafting_transmute\", \"category\": \"misc\", \"group\": \"long_banner\", "
                    + "\"input\": \"minecraft:" + color + "_banner\", \"material\": \"minecraft:stick\", \"result\": { \"id\": \"iaf:" + id + "\" } }");
            write(resources, "data/iaf/loot_table/blocks/" + id, "{ \"type\": \"minecraft:block\", \"pools\": [{ \"rolls\": 1, "
                    + "\"conditions\": [{ \"condition\": \"minecraft:survives_explosion\" }], \"entries\": [{ \"type\": \"minecraft:item\", "
                    + "\"name\": \"iaf:" + id + "\", \"functions\": [{ \"function\": \"minecraft:copy_components\", \"source\": \"block_entity\", "
                    + "\"include\": [\"minecraft:custom_name\", \"minecraft:item_name\", \"minecraft:tooltip_display\", "
                    + "\"minecraft:banner_patterns\", \"minecraft:rarity\"] }] }] }] }");
        }
        write(resources, "data/minecraft/tags/block/banners", "{ \"values\": [" + WoolBlocks.COLORS.stream()
                .map(color -> "\"iaf:" + color + "_long_banner\"").collect(Collectors.joining(", ")) + "] }");
    }

    private static void write(Path resources, String path, String json) throws IOException {
        Path file = resources.resolve(path + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
