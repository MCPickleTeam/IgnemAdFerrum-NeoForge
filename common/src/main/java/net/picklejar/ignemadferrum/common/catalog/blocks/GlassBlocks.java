package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;
import dev.theroer.datacraft.common.data.PackContributions;
import net.picklejar.ignemadferrum.common.catalog.items.MetalCatalog;

public final class GlassBlocks {
    private static final String WIRES = "iaf:wires";
    private static final int PANES = 3;
    private static final String[][] SIDES = {
            {"side", ", \"joined\": [\"north\"]", ""}, {"side", ", \"joined\": [\"east\"]", ", \"y\": 90"},
            {"side_alt", ", \"joined\": [\"south\"]", ""}, {"side_alt", ", \"joined\": [\"west\"]", ", \"y\": 90"},
            {"noside", ", \"loose\": [\"north\"]", ""}, {"noside_alt", ", \"loose\": [\"east\"]", ""},
            {"noside_alt", ", \"loose\": [\"south\"]", ", \"y\": 90"}, {"noside", ", \"loose\": [\"west\"]", ", \"y\": 270"}};
    private static final String[] PARTS = {"single", "lower", "upper"};
    private static final Map<String, Integer> TURNS = Map.of("south", 0, "west", 90, "north", 180, "east", 270);
    private static final List<String> CLOCKWISE = List.of("north", "east", "south", "west");
    private static final double OVER = 0.02;
    private static final double THICK = 3;

    private GlassBlocks() {
    }

    private static List<String> tints() {
        List<String> tints = new ArrayList<>(List.of(""));
        WoolBlocks.COLORS.forEach(color -> tints.add(color + "_"));
        return tints;
    }

    private static BlockDefinition definition(String id, String factory, String base) {
        BlockEntry entry = BlockEntry.builder(id).factory(factory).ownModel().baseBlock(base).strength(0.3F, 0.3F).dropSelf()
                .creativeTab(CatalogTabs.STONE_IAF).build();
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
        for (String tint : tints()) {
            blocks.add(definition(tint + "leaded_glass_pane", "iaf:leaded_glass_pane", "minecraft:glass_pane"));
            blocks.add(definition(tint + "leaded_glass_casement", "iaf:casement", "minecraft:glass_pane"));
        }
        return blocks.toArray(BlockDefinition[]::new);
    }

    public static ItemDefinition[] mosaics() {
        return tints().stream().map(tint -> (ItemDefinition) () -> ItemEntry.builder(tint + "glass_mosaic")
                .tab(CatalogTabs.MATERIALS_IAF).build()).toArray(ItemDefinition[]::new);
    }

    public static void contribute() {
        PackContributions.itemTag(WIRES, MetalCatalog.wires());
    }

    public static void generate(Path resources) throws IOException {
        List<String> pane = paneFrame(resources);
        for (String part : PARTS) {
            for (boolean low : new boolean[] {true, false}) {
                for (boolean open : new boolean[] {true, false}) {
                    write(resources, "models/block/casement_" + shape(part, low, open), leaf(part, low, open ? 0 : 6.5));
                }
            }
        }
        for (String tint : tints()) {
            String glass = tint + "leaded_glass";
            String sprite = "{ \"force_translucent\": true, \"sprite\": \"iaf:block/" + glass + "\" }";
            pane(resources, tint, glass, glass + "_pane", sprite, pane);
            casement(resources, glass, glass + "_casement", sprite);
        }
    }

    private static void pane(Path resources, String tint, String glass, String pane, String sprite, List<String> frame) throws IOException {
        ShapedRecipes.write(resources, pane, PANES, List.of("MMM", "MWM", "MMM"),
                Map.of('M', "iaf:" + tint + "glass_mosaic", 'W', "#" + WIRES));
        List<String> pieces = new ArrayList<>(List.of(piece(pane + "_post", "", "")));
        for (String[] side : SIDES) {
            pieces.add(piece(pane + "_" + side[0], side[2], side[1]));
        }
        for (String shape : List.of("post", "side", "side_alt", "noside", "noside_alt")) {
            write(resources, "models/block/" + pane + "_" + shape, "{ \"parent\": \"minecraft:block/template_glass_pane_" + shape
                    + "\", \"textures\": { \"pane\": " + sprite + ", \"edge\": \"iaf:block/leaded_glass_edge\" } }");
        }
        pieces.addAll(frame);
        framed(resources, pane, "leaded_glass_pane", pieces);
        flat(resources, pane, glass, "leaded_glass_rim");
    }

    private static void casement(Path resources, String glass, String casement, String sprite) throws IOException {
        ShapedRecipes.write(resources, casement, 1, List.of("PW"), Map.of('P', "iaf:" + glass + "_pane", 'W', "#" + WIRES));
        List<String> variants = new ArrayList<>();
        for (String part : PARTS) {
            for (boolean low : new boolean[] {true, false}) {
                for (boolean open : new boolean[] {true, false}) {
                    String shape = shape(part, low, open);
                    write(resources, "models/block/" + casement + "_" + shape, "{ \"parent\": \"iaf:block/casement_" + shape
                            + "\", \"textures\": { \"glass\": " + sprite + " } }");
                }
            }
            for (int facing = 0; facing < CLOCKWISE.size(); facing++) {
                for (boolean left : new boolean[] {true, false}) {
                    for (boolean open : new boolean[] {true, false}) {
                        String leaf = CLOCKWISE.get((facing + (!open ? 0 : left ? 1 : 3)) % CLOCKWISE.size());
                        variants.add("  \"facing=" + CLOCKWISE.get(facing) + ",hinge=" + (left ? "left" : "right") + ",open=" + open + ",part=" + part
                                + "\": { \"model\": \"iaf:block/" + casement + "_" + shape(part, left != open, open) + "\", \"y\": "
                                + TURNS.get(leaf) + " }");
                    }
                }
            }
        }
        write(resources, "blockstates/" + casement, "{ \"variants\": {\n" + String.join(",\n", variants) + "\n} }");
        flat(resources, casement, glass, "leaded_glass_casement_rim");
    }

    private static void framed(Path resources, String id, String kind, List<String> pieces) throws IOException {
        String kin = tints().stream().map(tint -> "\"iaf:" + tint + kind + "\"").collect(Collectors.joining(", "));
        write(resources, "blockstates/" + id, "{ \"variants\": { \"\": { \"type\": \"iaf:glazed\", \"kin\": [" + kin + "], \"pieces\": [\n"
                + String.join(",\n", pieces) + "\n] } } }");
    }

    private static String piece(String model, String turn, String rule) {
        return "  { \"model\": { \"model\": \"iaf:block/" + model + "\"" + turn + " }" + rule + " }";
    }

    private static void flat(Path resources, String id, String glass, String frame) throws IOException {
        write(resources, "models/item/" + id, "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"iaf:block/" + glass
                + "\", \"layer1\": \"iaf:block/" + frame + "\" } }");
    }

    private static List<String> paneFrame(Path resources) throws IOException {
        List<String> pieces = new ArrayList<>();
        write(resources, "models/block/leaded_glass_pane_frame_up", model(List.of(bar(6.5, 14, 0, 9.5, 16 + OVER, 8))));
        write(resources, "models/block/leaded_glass_pane_frame_down", model(List.of(bar(6.5, -OVER, 0, 9.5, 2, 8))));
        write(resources, "models/block/leaded_glass_pane_frame_end", model(List.of(bar(6.5 - OVER, -2 * OVER, -OVER, 9.5 + OVER, 16 + 2 * OVER, 2))));
        write(resources, "models/block/leaded_glass_pane_frame_free", model(List.of(bar(6.5 - OVER, -2 * OVER, 6.5, 9.5 + OVER, 16 + 2 * OVER, 8.5))));
        for (int i = 0; i < CLOCKWISE.size(); i++) {
            String way = CLOCKWISE.get(i);
            String turn = ", \"y\": " + 90 * i;
            String joined = ", \"joined\": [\"" + way + "\"], \"edge\": [\"";
            pieces.add(piece("leaded_glass_pane_frame_up", turn, joined + "up\"]"));
            pieces.add(piece("leaded_glass_pane_frame_down", turn, joined + "down\"]"));
            pieces.add(piece("leaded_glass_pane_frame_end", turn, joined + way + "\"]"));
            pieces.add(piece("leaded_glass_pane_frame_free", turn, ", \"joined\": [\"" + CLOCKWISE.get((i + 2) % 4) + "\"], \"loose\": [\""
                    + way + "\", \"" + CLOCKWISE.get((i + 1) % 4) + "\", \"" + CLOCKWISE.get((i + 3) % 4) + "\"]"));
        }
        return pieces;
    }

    private static String shape(String part, boolean low, boolean open) {
        return part + (low ? "_low" : "_high") + (open ? "_open" : "");
    }

    private static String leaf(String part, boolean low, double near) {
        double bottom = part.equals("upper") ? 0 : 2;
        double top = part.equals("lower") ? 16 : 14;
        List<String> parts = new ArrayList<>(List.of(bar(0, 0, near, 2, 16, near + THICK), bar(14, 0, near, 16, 16, near + THICK)));
        if (bottom > 0) {
            parts.add(bar(2, 0, near, 14, 2, near + THICK));
        }
        if (top < 16) {
            parts.add(bar(2, 14, near, 14, 16, near + THICK));
        }
        if (!part.equals("upper")) {
            double height = part.equals("lower") ? 13 : 7;
            double side = low ? 0.5 : 14.5;
            parts.add(bar(side, height, near - 0.8, side + 1, height + 2.5, near + THICK + 0.8));
        }
        parts.add("{ \"from\": [2, " + bottom + ", " + (near + 1.3) + "], \"to\": [14, " + top + ", " + (near + 1.7) + "], \"faces\": { \"north\": { \"texture\": \"#glass\" }, "
                + "\"south\": { \"texture\": \"#glass\" } } }");
        return model(parts);
    }

    private static String bar(double... box) {
        double wide = box[3] - box[0];
        double tall = box[4] - box[1];
        double deep = box[5] - box[2];
        return "{ \"from\": [" + box[0] + ", " + box[1] + ", " + box[2] + "], \"to\": [" + box[3] + ", " + box[4] + ", " + box[5]
                + "], \"faces\": { " + face("north", wide, tall) + ", " + face("south", wide, tall) + ", " + face("east", deep, tall) + ", "
                + face("west", deep, tall) + ", " + face("up", wide, deep) + ", " + face("down", wide, deep) + " } }";
    }

    private static String face(String way, double wide, double tall) {
        return "\"" + way + "\": { \"uv\": [0, 0, " + Math.min(16, wide) + ", " + Math.min(16, tall) + "], \"texture\": \"#frame\" }";
    }

    private static String model(List<String> elements) {
        return "{ \"parent\": \"minecraft:block/block\", \"textures\": { \"frame\": \"iaf:block/leaded_glass_frame\", \"particle\": "
                + "\"iaf:block/leaded_glass_frame\" }, \"elements\": [\n  " + String.join(",\n  ", elements) + "\n] }";
    }

    private static void write(Path resources, String path, String json) throws IOException {
        Path file = resources.resolve("assets/iaf/" + path + ".json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
