package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.data.PackContributions;
import dev.theroer.datacraft.common.spec.ItemEntry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class Rocks {
    private static final int PER_BLOCK = 4;
    private static final String READY = "alabaster_rock";

    private record Stone(String block, String rock, String built) {
        private boolean cobbled() {
            return !built.equals(block);
        }
    }

    private Rocks() {
    }

    private static List<Stone> stones() {
        List<Stone> stones = new ArrayList<>(List.of(
                new Stone("minecraft:stone", "stone_rock", "minecraft:cobblestone"),
                new Stone("minecraft:deepslate", "deepslate_rock", "minecraft:cobbled_deepslate")));
        for (String plain : List.of("granite", "diorite", "andesite")) {
            stones.add(new Stone("minecraft:" + plain, plain + "_rock", "minecraft:" + plain));
        }
        List<String> own = Arrays.stream(BuildingBlocks.Entry.values()).map(BuildingBlocks.Entry::id).toList();
        for (BuildingBlocks.Entry entry : BuildingBlocks.Entry.values()) {
            if (entry.isOreHost()) {
                String name = entry.id().replace("_block", "");
                String cobbled = name + "_cobbled";
                stones.add(new Stone("iaf:" + entry.id(), name + "_rock", "iaf:" + (own.contains(cobbled) ? cobbled : entry.id())));
            }
        }
        return stones;
    }

    public static ItemDefinition[] items() {
        return stones().stream().map(Stone::rock).filter(rock -> !rock.equals(READY))
                .map(rock -> (ItemDefinition) () -> ItemEntry.builder(rock).tab(CatalogTabs.MATERIALS_IAF).build())
                .toArray(ItemDefinition[]::new);
    }

    public static void contribute() {
        PackContributions.itemTag("iaf:rocks", stones().stream().map(stone -> "iaf:" + stone.rock()).toList());
    }

    public static void generate(Path resources) throws IOException {
        for (Stone stone : stones()) {
            write(resources.resolve("data/iaf/recipe/" + stone.rock() + "_to_block.json"),
                    "{ \"type\": \"minecraft:crafting_shaped\", \"category\": \"building\", \"pattern\": [\"RR\", \"RR\"], \"key\": { \"R\": \"iaf:"
                            + stone.rock() + "\" }, \"result\": { \"id\": \"" + stone.built() + "\", \"count\": 1 } }");
            if (stone.cobbled() && stone.built().startsWith("iaf:")) {
                write(resources.resolve("data/iaf/recipe/" + stone.block().substring("iaf:".length()) + "_from_smelting.json"),
                        "{ \"type\": \"minecraft:smelting\", \"category\": \"blocks\", \"ingredient\": \"" + stone.built()
                                + "\", \"result\": { \"id\": \"" + stone.block() + "\" }, \"experience\": 0.1, \"cookingtime\": 200 }");
            }
        }
        write(resources.resolve("data/iaf/data_maps/block/rocks.json"), "{ \"values\": {\n" + stones().stream()
                .map(stone -> "  \"" + stone.block() + "\": { \"rock\": \"iaf:" + stone.rock() + "\", \"count\": " + PER_BLOCK + " }")
                .collect(Collectors.joining(",\n")) + "\n} }");
    }

    private static void write(Path file, String json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
