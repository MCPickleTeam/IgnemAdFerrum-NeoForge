package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import dev.theroer.datacraft.common.data.PackContributions;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class WoodBlocks {
    public static final String FIREWOOD = "iaf:firewood";
    private static final int PILE = 9;
    private static final int FIREWOOD_PER_LOG = 8;
    private static final int PLANKS_PER_FIREWOOD = 2;
    private static final int BEAMS = 3;
    private static final int BOUND = 3;
    private static final String[] SIDES = {"north", "east", "south", "west"};
    private static final List<String> NETHER = List.of("crimson", "warped");

    private record Wood(String id, String logs, String log, String stripped, String planks, String bark, String split, String end,
                        String boards) {
        private boolean own() {
            return log.startsWith("iaf:");
        }
    }

    private WoodBlocks() {
    }

    private static List<Wood> woods() {
        List<Wood> woods = new ArrayList<>();
        for (ShelfBlocks.Wood wood : ShelfBlocks.woods()) {
            String id = wood.id().substring(0, wood.id().length() - "_shelf".length());
            String name = wood.planks().substring(wood.planks().indexOf('/') + 1).replace("_planks", "");
            if (wood.planks().startsWith("iaf:")) {
                String texture = "iaf:block/stripped_" + name + "_log";
                woods.add(new Wood(id, null, "iaf:" + name + "_log", "iaf:stripped_" + name + "_log", "iaf:" + name + "_planks", wood.log(),
                        texture + "_side", texture + "_top", wood.planks()));
            } else {
                woods.add(vanilla(name, "log", "logs"));
            }
        }
        NETHER.forEach(name -> woods.add(vanilla(name, "stem", "stems")));
        return woods;
    }

    private static Wood vanilla(String name, String log, String logs) {
        String texture = "minecraft:block/" + name + "_" + log;
        String stripped = "minecraft:block/stripped_" + name + "_" + log;
        return new Wood(name, "#minecraft:" + name + "_" + logs, "minecraft:" + name + "_" + log, "minecraft:stripped_" + name + "_" + log,
                "minecraft:" + name + "_planks", texture, stripped, stripped + "_top", "minecraft:block/" + name + "_planks");
    }

    public static List<String> replacedRecipes() {
        return woods().stream().filter(wood -> !wood.own()).map(Wood::planks).toList();
    }

    private static BlockDefinition block(String id, BlockEntry entry) {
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

    public static BlockDefinition[] blocks() {
        List<BlockDefinition> blocks = new ArrayList<>();
        for (Wood wood : woods()) {
            String stump = wood.id() + "_chopping_block";
            blocks.add(block(stump, BlockEntry.builder(stump).factory("iaf:chopping_block").ownModel().baseBlock("minecraft:oak_log")
                    .strength(2.0F, 2.0F).mineableWith(MineableTool.AXE).dropSelf().creativeTab(CatalogTabs.WOOD_IAF).build()));
            String beam = wood.id() + "_beam";
            blocks.add(block(beam, BlockEntry.builder(beam).pillarTextures(beam, beam + "_top").baseBlock("minecraft:oak_log")
                    .strength(2.0F, 2.0F).mineableWith(MineableTool.AXE).dropSelf().flammable(5, 5).creativeTab(CatalogTabs.WOOD_IAF).build()));
            String firewood = wood.id() + "_firewood";
            blocks.add(block(firewood, BlockEntry.builder(firewood).factory("iaf:firewood").ownModel().baseBlock("minecraft:oak_log")
                    .strength(0.6F, 1.0F).mineableWith(MineableTool.AXE).dropSelf().flammable(5, 20).itemTag(FIREWOOD).blockTag("iaf:gathered").creativeTab(CatalogTabs.WOOD_IAF).build()));
        }
        return blocks.toArray(BlockDefinition[]::new);
    }

    public static ItemDefinition[] planks() {
        return woods().stream().map(wood -> (ItemDefinition) () -> ItemEntry.builder(wood.id() + "_plank").ownModel(false)
                .tab(CatalogTabs.MATERIALS_IAF).build()).toArray(ItemDefinition[]::new);
    }

    public static void contribute() {
        List<String> planks = woods().stream().map(wood -> "iaf:" + wood.id() + "_plank").toList();
        List<String> stacked = new ArrayList<>(planks);
        woods().forEach(wood -> stacked.add("iaf:" + wood.id() + "_firewood"));
        PackContributions.itemTag("iaf:planks", planks);
        PackContributions.itemTag("iaf:shelf/stacked", stacked);
    }

    private static void flat(Path resources, String id) throws IOException {
        write(resources.resolve("assets/iaf/models/item/" + id + "_icon.json"),
                "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"iaf:item/" + id + "\" } }");
        write(resources.resolve("assets/iaf/items/" + id + ".json"), "{ \"model\": { \"type\": \"minecraft:select\", \"property\": \"minecraft:display_context\", "
                + "\"cases\": [{ \"when\": \"gui\", \"model\": { \"type\": \"minecraft:model\", \"model\": \"iaf:item/" + id + "_icon\" } }], "
                + "\"fallback\": { \"type\": \"minecraft:model\", \"model\": \"iaf:item/" + id + "\" } } }");
    }

    private static String bound(String wood, String axis, String turn) {
        return String.format("  \"axis=%s\": { \"type\": \"iaf:bound\", \"every\": %d, \"base\": { \"model\": \"iaf:block/%s_beam\"%s }, "
                + "\"band\": { \"model\": \"iaf:block/beam_rope\"%s } }", axis, BOUND, wood, turn, turn);
    }

    public static void generate(Path resources) throws IOException {
        Path models = resources.resolve("assets/iaf/models");
        List<String> chops = new ArrayList<>();
        List<String> hews = new ArrayList<>();
        List<String> strips = new ArrayList<>();
        for (Wood wood : woods()) {
            String textures = "\"textures\": { \"particle\": \"" + wood.bark() + "\", \"bark\": \"" + wood.bark() + "\", \"split\": \"" + wood.split()
                    + "\", \"end\": \"" + wood.end() + "\" }";
            String stump = wood.id() + "_chopping_block";
            String firewood = wood.id() + "_firewood";
            String plank = wood.id() + "_plank";
            ShapedRecipes.write(resources, wood.id() + "_beam", BEAMS, List.of("L", "L", "L"), Map.of('L', wood.own() ? wood.log() : wood.logs()));
            write(resources.resolve("assets/iaf/blockstates/" + wood.id() + "_beam.json"), "{ \"variants\": {\n" + String.join(",\n",
                    bound(wood.id(), "x", ", \"x\": 90, \"y\": 90"), bound(wood.id(), "y", ""), bound(wood.id(), "z", ", \"x\": 90")) + "\n} }");
            write(models.resolve("block/" + stump + ".json"), "{ \"parent\": \"iaf:block/template_chopping_block\", " + textures + " }");
            write(resources.resolve("assets/iaf/blockstates/" + stump + ".json"),
                    "{ \"variants\": { \"\": { \"model\": \"iaf:block/" + stump + "\" } } }");
            write(models.resolve("item/" + firewood + ".json"), "{ \"parent\": \"iaf:item/template_firewood\", " + textures + " }");
            write(models.resolve("item/" + plank + ".json"), "{ \"parent\": \"iaf:item/template_plank\", \"textures\": { \"particle\": \""
                    + wood.boards() + "\", \"planks\": \"" + wood.boards() + "\" } }");
            flat(resources, firewood);
            flat(resources, plank);
            List<String> parts = new ArrayList<>();
            for (int piece = 1; piece <= PILE; piece++) {
                write(models.resolve("block/" + firewood + "_" + piece + ".json"),
                        "{ \"parent\": \"iaf:block/template_firewood_" + piece + "\", " + textures + " }");
                String counts = java.util.stream.IntStream.rangeClosed(piece, PILE).mapToObj(String::valueOf).collect(Collectors.joining("|"));
                for (int i = 0; i < SIDES.length; i++) {
                    parts.add(String.format("  { \"when\": { \"facing\": \"%s\", \"count\": \"%s\" }, \"apply\": { \"model\": \"iaf:block/%s_%d\", \"y\": %d } }",
                            SIDES[i], counts, firewood, piece, i * 90));
                }
            }
            write(resources.resolve("assets/iaf/blockstates/" + firewood + ".json"), "{ \"multipart\": [\n" + String.join(",\n", parts) + "\n] }");
            write(resources.resolve("data/iaf/recipe/" + wood.id() + "_planks_from_plank.json"),
                    "{ \"type\": \"minecraft:crafting_shaped\", \"category\": \"building\", \"group\": \"planks\", \"pattern\": [\"PP\", \"PP\"], "
                            + "\"key\": { \"P\": \"iaf:" + plank + "\" }, \"result\": { \"id\": \"" + wood.planks() + "\", \"count\": 1 } }");
            for (String log : wood.own() ? List.of(wood.log(), wood.stripped()) : List.of(wood.logs())) {
                chops.add(chop(log, firewood, FIREWOOD_PER_LOG, FIREWOOD_PER_LOG));
            }
            chops.add(chop("iaf:" + firewood, plank, 1, PLANKS_PER_FIREWOOD));
            hews.add("  \"" + wood.stripped() + "\": \"iaf:" + stump + "\"");
            if (wood.own()) {
                strips.add("  \"" + wood.log() + "\": { \"stripped_block\": \"" + wood.stripped() + "\" }");
            }
        }
        write(resources.resolve("data/iaf/data_maps/item/chops_into.json"), values(chops));
        write(resources.resolve("data/iaf/data_maps/block/hews_into.json"), values(hews));
        write(resources.resolve("data/neoforge/data_maps/block/strippables.json"), values(strips));
    }

    private static String chop(String from, String to, int min, int max) {
        return "  \"" + from + "\": { \"result\": \"iaf:" + to + "\", \"min\": " + min + ", \"max\": " + max + " }";
    }

    private static String values(List<String> lines) {
        return "{ \"values\": {\n" + String.join(",\n", lines) + "\n} }";
    }

    private static void write(Path file, String json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
