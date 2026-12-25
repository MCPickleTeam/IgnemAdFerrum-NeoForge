package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class FurnitureBlocks {
    private static final String[] SIDES = {"north", "east", "south", "west"};

    private enum Piece {
        TABLE(List.of("SSS", "F F", "F F")), CHAIR(List.of("F ", "SS", "FF")), STOOL(List.of("S", "F")), BENCH(List.of("SS", "FF"));

        private final List<String> pattern;

        Piece(List<String> pattern) {
            this.pattern = pattern;
        }

        private String type() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        private String id(ShelfBlocks.Wood wood) {
            return wood.id().replace("_shelf", "_" + type());
        }
    }

    private FurnitureBlocks() {
    }

    private static BlockDefinition definition(ShelfBlocks.Wood wood, Piece piece) {
        String id = piece.id(wood);
        BlockEntry entry = BlockEntry.builder(id).factory("iaf:" + piece.type()).ownModel().baseBlock("minecraft:oak_planks")
                .strength(1.5F, 3.0F).mineableWith(MineableTool.AXE).dropSelf().flammable(5, 20).creativeTab(CatalogTabs.WOOD_IAF).build();
        return new BlockDefinition() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public BlockEntry toEntry() {
                return entry;
            }
        };
    }

    public static BlockDefinition[] definitions() {
        List<BlockDefinition> blocks = new ArrayList<>();
        for (ShelfBlocks.Wood wood : ShelfBlocks.woods()) {
            for (Piece piece : Piece.values()) {
                blocks.add(definition(wood, piece));
            }
        }
        return blocks.toArray(BlockDefinition[]::new);
    }

    public static void generate(Path resources) throws IOException {
        Path assets = resources.resolve("assets/iaf");
        for (ShelfBlocks.Wood wood : ShelfBlocks.woods()) {
            for (Piece piece : Piece.values()) {
                String id = piece.id(wood);
                ShapedRecipes.write(resources, id, 1, piece.pattern, Map.of('F', "#iaf:firewood", 'S', wood.slab()));
                List<String> parts = switch (piece) {
                    case TABLE -> List.of("", "_top", "_leg");
                    case BENCH -> List.of("", "_head", "_foot");
                    default -> List.of("");
                };
                for (String part : parts) {
                    write(assets.resolve("models/block/" + id + part + ".json"), "{ \"parent\": \"iaf:block/template_" + piece.type() + part
                            + "\", \"textures\": { \"particle\": \"" + wood.planks() + "\", \"top\": \"" + wood.planks() + "\", \"leg\": \""
                            + wood.rail() + "\" } }");
                }
                write(assets.resolve("blockstates/" + id + ".json"), piece == Piece.TABLE ? table(id) : turned(id, piece == Piece.BENCH));
            }
        }
    }

    private static String table(String id) {
        List<String> parts = new ArrayList<>();
        parts.add("  { \"apply\": { \"model\": \"iaf:block/" + id + "_top\" } }");
        for (int i = 0; i < SIDES.length; i++) {
            parts.add(String.format("  { \"when\": { \"%s\": \"false\", \"%s\": \"false\" }, \"apply\": { \"model\": \"iaf:block/%s_leg\", \"y\": %d } }",
                    SIDES[i], SIDES[(i + 1) % SIDES.length], id, i * 90));
        }
        return "{ \"multipart\": [\n" + String.join(",\n", parts) + "\n] }";
    }

    private static String turned(String id, boolean pair) {
        List<String> states = new ArrayList<>();
        for (int i = 0; i < SIDES.length; i++) {
            for (String part : pair ? List.of("head", "foot") : List.of("")) {
                states.add(String.format("  \"facing=%s%s\": { \"model\": \"iaf:block/%s%s\", \"y\": %d }", SIDES[i],
                        pair ? ",part=" + part : "", id, pair ? "_" + part : "", i * 90));
            }
        }
        return "{ \"variants\": {\n" + String.join(",\n", states) + "\n} }";
    }

    private static void write(Path file, String json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
