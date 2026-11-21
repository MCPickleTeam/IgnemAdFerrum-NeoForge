package dev.theroer.datacraft.common.datagen.block;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.LootSpec;

import static dev.theroer.datacraft.common.datagen.util.JsonWriters.writeJson;

public final class BlockResourceWriter {
    private final Path assetsDir;
    private final Path dataDir;
    private final Function<String, String> namespaced;

    public BlockResourceWriter(Path assetsDir, Path dataDir, Function<String, String> namespaced) {
        this.assetsDir = assetsDir;
        this.dataDir = dataDir;
        this.namespaced = namespaced;
    }

    public void write(List<GeneratedBlock> blocks) throws IOException {
        for (GeneratedBlock block : blocks) {
            new BlockResourceBuilder(block)
                    .blockstate(blockstatePayload(block))
                    .blockModels(blockModelPayloads(block))
                    .itemModel(itemModelPayload(block))
                    .lootTable(lootPayload(block))
                    .write();
        }
    }

    private Map<String, Object> blockstatePayload(GeneratedBlock block) {
        return switch (block.shape()) {
            case PILLAR -> pillarBlockstate(block);
            case SLAB -> slabBlockstate(block);
            case STAIRS -> stairsBlockstate(block);
            case WALL -> wallBlockstate(block);
            case FENCE -> fenceBlockstate(block);
            case FENCE_GATE -> fenceGateBlockstate(block);
            case DOOR -> doorBlockstate(block);
            case TRAPDOOR -> trapdoorBlockstate(block);
            case BUTTON -> buttonBlockstate(block);
            case PRESSURE_PLATE -> pressurePlateBlockstate(block);
            case CUBE -> cubeBlockstate(block);
        };
    }

    private Map<String, Map<String, Object>> blockModelPayloads(GeneratedBlock block) {
        return switch (block.shape()) {
            case PILLAR -> Map.of(block.name(), pillarModel(block));
            case SLAB -> slabModels(block);
            case STAIRS -> stairModels(block);
            case WALL -> wallModels(block);
            case FENCE -> fenceModels(block);
            case FENCE_GATE -> fenceGateModels(block);
            case DOOR -> doorModels(block);
            case TRAPDOOR -> trapdoorModels(block);
            case BUTTON -> buttonModels(block);
            case PRESSURE_PLATE -> pressurePlateModels(block);
            case CUBE -> Map.of(block.name(), cubeModel(block));
        };
    }

    private Map<String, Object> itemModelPayload(GeneratedBlock block) {
        return switch (block.shape()) {
            case WALL -> Map.of("parent", namespaced.apply("block/" + block.name() + "_inventory"));
            case FENCE -> Map.of("parent", namespaced.apply("block/" + block.name() + "_inventory"));
            case DOOR -> Map.of(
                    "parent", "minecraft:item/generated",
                    "textures", Map.of("layer0", namespaced.apply("block/" + block.texture() + "_bottom")));
            case TRAPDOOR -> Map.of("parent", namespaced.apply("block/" + block.name() + "_bottom"));
            case PRESSURE_PLATE -> Map.of(
                    "parent", "minecraft:item/generated",
                    "textures", Map.of("layer0", namespaced.apply("block/" + block.texture())));
            default -> Map.of("parent", namespaced.apply("block/" + block.name()));
        };
    }

    private Map<String, Object> lootPayload(GeneratedBlock block) {
        return switch (block.shape()) {
            case SLAB -> slabLoot(block);
            case DOOR -> doorLoot(block);
            default -> defaultLoot(block);
        };
    }

    private Map<String, Object> defaultLoot(GeneratedBlock block) {
        Map<String, Object> pool = new LinkedHashMap<>();
        pool.put("rolls", 1.0);
        pool.put("bonus_rolls", 0.0);
        pool.put("entries", List.of(lootEntry(block.entry(), block.name())));
        return Map.of("type", "minecraft:block", "pools", List.of(pool));
    }

    private Map<String, Object> lootEntry(BlockEntry entry, String blockName) {
        LootSpec loot = entry.loot();
        return switch (loot.type()) {
            case SELF -> dropSelfEntry(blockName, loot);
            case ORE -> oreEntry(blockName, loot);
        };
    }

    private Map<String, Object> dropSelfEntry(String blockName, LootSpec loot) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("type", "minecraft:item");
        entry.put("name", namespaced.apply(blockName));
        if (loot.explosionDecay()) {
            entry.put("functions", List.of(Map.of("function", "minecraft:explosion_decay")));
        }
        return entry;
    }

    private Map<String, Object> oreEntry(String blockName, LootSpec loot) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "minecraft:alternatives");
        payload.put("children", List.of(silkTouchEntry(blockName), oreDropEntry(loot)));
        return payload;
    }

    private Map<String, Object> silkTouchEntry(String blockName) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("name", namespaced.apply(blockName));
        entry.put("type", "minecraft:item");
        Map<String, Object> condition = Map.of(
                "condition", "minecraft:match_tool",
                "predicate", Map.of(
                        "predicates", Map.of(
                                "minecraft:enchantments", List.of(Map.of(
                                        "enchantments", "minecraft:silk_touch",
                                        "levels", Map.of("min", 1))))));
        entry.put("conditions", List.of(condition));
        return entry;
    }

    private Map<String, Object> oreDropEntry(LootSpec loot) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("type", "minecraft:item");
        entry.put("name", namespaced.apply(loot.drop()));
        List<Map<String, Object>> functions = new ArrayList<>();
        if (loot.fortune()) {
            Map<String, Object> apply = new LinkedHashMap<>();
            apply.put("function", "minecraft:apply_bonus");
            apply.put("enchantment", "minecraft:fortune");
            apply.put("formula", "minecraft:ore_drops");
            functions.add(apply);
        }
        if (loot.explosionDecay()) {
            functions.add(Map.of("function", "minecraft:explosion_decay"));
        }
        if (!functions.isEmpty()) {
            entry.put("functions", functions);
        }
        return entry;
    }

    private Map<String, Object> cubeBlockstate(GeneratedBlock block) {
        Map<String, Object> variant = new LinkedHashMap<>();
        variant.put("model", namespaced.apply("block/" + block.name()));
        if (block.usesOverlay()) {
            variant.put("render_type", "minecraft:cutout");
        }
        return Map.of("variants", Map.of("", variant));
    }

    private Map<String, Object> pillarBlockstate(GeneratedBlock block) {
        Map<String, Object> variants = new LinkedHashMap<>();
        variants.put("axis=x", Map.of("model", namespaced.apply("block/" + block.name()), "x", 90, "y", 90));
        variants.put("axis=y", Map.of("model", namespaced.apply("block/" + block.name())));
        variants.put("axis=z", Map.of("model", namespaced.apply("block/" + block.name()), "x", 90));
        return Map.of("variants", variants);
    }

    private Map<String, Object> slabBlockstate(GeneratedBlock block) {
        Map<String, Object> variants = new LinkedHashMap<>();
        variants.put("type=bottom", Map.of("model", namespaced.apply("block/" + block.name())));
        variants.put("type=top", Map.of("model", namespaced.apply("block/" + block.name() + "_top")));
        variants.put("type=double", Map.of("model", namespaced.apply("block/" + block.texture())));
        return Map.of("variants", variants);
    }

    private Map<String, Object> stairsBlockstate(GeneratedBlock block) {
        Map<String, Object> variants = new LinkedHashMap<>();
        Map<String, Map<String, Object>> template = vanillaStairTemplate(block.name());
        for (Map.Entry<String, Map<String, Object>> entry : template.entrySet()) {
            Map<String, Object> value = new LinkedHashMap<>(entry.getValue());
            variants.put(entry.getKey(), value);
        }
        return Map.of("variants", variants);
    }

    private Map<String, Object> wallBlockstate(GeneratedBlock block) {
        List<Object> multipart = new ArrayList<>();
        multipart.add(Map.of(
                "when", Map.of("up", "true"),
                "apply", Map.of("model", namespaced.apply("block/" + block.name() + "_post"))));
        for (String dir : List.of("north", "east", "south", "west")) {
            String rot = switch (dir) {
                case "east" -> "y=90";
                case "south" -> "y=180";
                case "west" -> "y=270";
                default -> null;
            };
            multipart.add(Map.of(
                    "when", Map.of(dir, "low"),
                    "apply", rot == null
                            ? Map.of("model", namespaced.apply("block/" + block.name() + "_side"), "uvlock", true)
                            : Map.of("model", namespaced.apply("block/" + block.name() + "_side"), "uvlock", true,
                                    "y", Integer.parseInt(rot.substring(2)))));
            multipart.add(Map.of(
                    "when", Map.of(dir, "tall"),
                "apply", rot == null
                        ? Map.of("model", namespaced.apply("block/" + block.name() + "_side_tall"), "uvlock", true)
                        : Map.of("model", namespaced.apply("block/" + block.name() + "_side_tall"),
                                "uvlock", true,
                                "y", Integer.parseInt(rot.substring(2)))));
        }
        return Map.of("multipart", multipart);
    }

    private Map<String, Object> fenceBlockstate(GeneratedBlock block) {
        List<Object> multipart = new ArrayList<>();
        multipart.add(Map.of("apply", Map.of("model", namespaced.apply("block/" + block.name() + "_post"))));
        for (String dir : List.of("north", "east", "south", "west")) {
            int rot = switch (dir) {
                case "east" -> 90;
                case "south" -> 180;
                case "west" -> 270;
                default -> 0;
            };
            multipart.add(Map.of(
                    "when", Map.of(dir, "true"),
                    "apply", Map.of(
                            "model", namespaced.apply("block/" + block.name() + "_side"),
                            "uvlock", true,
                            "y", rot)));
        }
        return Map.of("multipart", multipart);
    }

    private Map<String, Object> fenceGateBlockstate(GeneratedBlock block) {
        Map<String, Object> variants = new LinkedHashMap<>();
        for (String facing : List.of("north", "south", "west", "east")) {
            int y = switch (facing) {
                case "east" -> 90;
                case "south" -> 180;
                case "west" -> 270;
                default -> 0;
            };
            for (String inWall : List.of("false", "true")) {
                for (String open : List.of("false", "true")) {
                    String key = "facing=" + facing + ",in_wall=" + inWall + ",open=" + open;
                    String suffix = inWall.equals("true") ? "_wall" : "";
                    if (open.equals("true")) {
                        suffix += "_open";
                    }
                    variants.put(key, Map.of(
                            "model", namespaced.apply("block/" + block.name() + suffix),
                            "uvlock", true,
                            "y", y));
                }
            }
        }
        return Map.of("variants", variants);
    }

    private Map<String, Object> doorBlockstate(GeneratedBlock block) {
        Map<String, Object> variants = new LinkedHashMap<>();
        // Vanilla Minecraft door blockstate uses hinge-dependent y-rotation.
        // Each facing+hinge+open combination has its own y value.
        // Format: facing=D,half=H,hinge=H2,open=O -> {model, y?}
        // Values taken from vanilla iron_door.json blockstate
        for (String facing : List.of("north", "south", "west", "east")) {
            for (String half : List.of("lower", "upper")) {
                String modelHalf = half.equals("lower") ? "bottom" : "top";
                for (String hinge : List.of("left", "right")) {
                    for (String open : List.of("false", "true")) {
                        String key = "facing=" + facing + ",half=" + half + ",hinge=" + hinge + ",open=" + open;
                        String suffix = "_" + modelHalf + "_" + hinge;
                        if ("true".equals(open)) {
                            suffix += "_open";
                        }
                        Map<String, Object> value = new LinkedHashMap<>();
                        value.put("model", namespaced.apply("block/" + block.name() + suffix));
                        Integer y = vanillaDoorY(facing, hinge, open);
                        if (y != null) {
                            value.put("y", y);
                        }
                        variants.put(key, value);
                    }
                }
            }
        }
        return Map.of("variants", variants);
    }

    /** Returns y-rotation for a door variant, matching vanilla Minecraft warped_door.json exactly. */
    private Integer vanillaDoorY(String facing, String hinge, String open) {
        boolean isOpen = "true".equals(open);
        boolean isRight = "right".equals(hinge);

        // Values taken directly from vanilla warped_door.json blockstate (1.21.8):
        // facing=east:  left-closed=null, left-open=90, right-closed=null, right-open=270
        // facing=north: left-closed=270, left-open=null, right-closed=270, right-open=180
        // facing=south: left-closed=90,  left-open=180, right-closed=90,  right-open=null
        // facing=west:  left-closed=180, left-open=270, right-closed=180, right-open=90
        return switch (facing) {
            case "east" -> {
                if (!isRight && isOpen) yield 90;
                if (isRight && isOpen) yield 270;
                yield null;
            }
            case "north" -> {
                if (!isRight && !isOpen) yield 270;
                if (isRight && !isOpen) yield 270;
                if (isRight && isOpen) yield 180;
                yield null;
            }
            case "south" -> {
                if (!isRight && !isOpen) yield 90;
                if (!isRight && isOpen) yield 180;
                if (isRight && !isOpen) yield 90;
                yield null;
            }
            case "west" -> {
                if (!isRight && !isOpen) yield 180;
                if (!isRight && isOpen) yield 270;
                if (isRight && !isOpen) yield 180;
                if (isRight && isOpen) yield 90;
                yield null;
            }
            default -> null;
        };
    }

    private Map<String, Object> trapdoorBlockstate(GeneratedBlock block) {
        Map<String, Object> variants = new LinkedHashMap<>();
        // Vanilla Minecraft trapdoor blockstate format:
        // - closed bottom: just model (no rotation)
        // - closed top: just model (no rotation, no x=180)
        // - open: model with y rotation depending on facing
        for (String facing : List.of("north", "south", "west", "east")) {
            int y = switch (facing) {
                case "east" -> 90;
                case "south" -> 180;
                case "west" -> 270;
                default -> 0;
            };
            for (String half : List.of("bottom", "top")) {
                for (String open : List.of("false", "true")) {
                    String key = "facing=" + facing + ",half=" + half + ",open=" + open;
                    String model;
                    if ("true".equals(open)) {
                        model = namespaced.apply("block/" + block.name() + "_open");
                    } else if ("top".equals(half)) {
                        model = namespaced.apply("block/" + block.name() + "_top");
                    } else {
                        model = namespaced.apply("block/" + block.name() + "_bottom");
                    }
                    Map<String, Object> value = new LinkedHashMap<>();
                    value.put("model", model);
                    if ("true".equals(open)) {
                        value.put("y", y);
                    }
                    // Note: vanilla iron_trapdoor.json does NOT use x=180 for top+closed
                    // The template_trapdoor_top model already handles the geometry
                    variants.put(key, value);
                }
            }
        }
        return Map.of("variants", variants);
    }

    private Map<String, Object> buttonBlockstate(GeneratedBlock block) {
        Map<String, Object> variants = new LinkedHashMap<>();
        List<String> faces = List.of("ceiling", "floor", "wall");
        List<String> facings = List.of("east", "west", "south", "north");
        for (String face : faces) {
            for (String facing : facings) {
                for (String powered : List.of("false", "true")) {
                    String key = "face=" + face + ",facing=" + facing + ",powered=" + powered;
                    Map<String, Object> value = new LinkedHashMap<>();
                    value.put("model", namespaced.apply("block/" + block.name() + (powered.equals("true") ? "_pressed" : "")));
                    value.putAll(buttonRotation(face, facing));
                    variants.put(key, value);
                }
            }
        }
        return Map.of("variants", variants);
    }

    private Map<String, Object> buttonRotation(String face, String facing) {
        Map<String, Object> rot = new LinkedHashMap<>();
        int y = switch (facing) {
            case "east" -> 90;
            case "south" -> 180;
            case "west" -> 270;
            default -> 0;
        };
        if ("wall".equals(face)) {
            rot.put("x", 90);
            rot.put("y", y);
            rot.put("uvlock", true);
            return rot;
        }
        if ("ceiling".equals(face)) {
            rot.put("x", 180);
            rot.put("y", y);
            return rot;
        }
        rot.put("y", y);
        return rot;
    }

    private Map<String, Object> pressurePlateBlockstate(GeneratedBlock block) {
        Map<String, Object> variants = new LinkedHashMap<>();
        variants.put("powered=false", Map.of("model", namespaced.apply("block/" + block.name())));
        variants.put("powered=true", Map.of("model", namespaced.apply("block/" + block.name() + "_down")));
        return Map.of("variants", variants);
    }

    private Map<String, Map<String, Object>> vanillaStairTemplate(String baseName) {
        Map<String, Map<String, Object>> mapping = new LinkedHashMap<>();
        // bottom
        mapping.put("facing=east,half=bottom,shape=inner_left", stairVariant(baseName, "_inner", true, null, 270));
        mapping.put("facing=east,half=bottom,shape=inner_right", stairVariant(baseName, "_inner", false, null, null));
        mapping.put("facing=east,half=bottom,shape=outer_left", stairVariant(baseName, "_outer", true, null, 270));
        mapping.put("facing=east,half=bottom,shape=outer_right", stairVariant(baseName, "_outer", false, null, null));
        mapping.put("facing=east,half=bottom,shape=straight", stairVariant(baseName, "", false, null, null));

        mapping.put("facing=north,half=bottom,shape=inner_left", stairVariant(baseName, "_inner", true, null, 180));
        mapping.put("facing=north,half=bottom,shape=inner_right", stairVariant(baseName, "_inner", true, null, 270));
        mapping.put("facing=north,half=bottom,shape=outer_left", stairVariant(baseName, "_outer", true, null, 180));
        mapping.put("facing=north,half=bottom,shape=outer_right", stairVariant(baseName, "_outer", true, null, 270));
        mapping.put("facing=north,half=bottom,shape=straight", stairVariant(baseName, "", true, null, 270));

        mapping.put("facing=south,half=bottom,shape=inner_left", stairVariant(baseName, "_inner", false, null, null));
        mapping.put("facing=south,half=bottom,shape=inner_right", stairVariant(baseName, "_inner", true, null, 90));
        mapping.put("facing=south,half=bottom,shape=outer_left", stairVariant(baseName, "_outer", false, null, null));
        mapping.put("facing=south,half=bottom,shape=outer_right", stairVariant(baseName, "_outer", true, null, 90));
        mapping.put("facing=south,half=bottom,shape=straight", stairVariant(baseName, "", true, null, 90));

        mapping.put("facing=west,half=bottom,shape=inner_left", stairVariant(baseName, "_inner", true, null, 90));
        mapping.put("facing=west,half=bottom,shape=inner_right", stairVariant(baseName, "_inner", true, null, 180));
        mapping.put("facing=west,half=bottom,shape=outer_left", stairVariant(baseName, "_outer", true, null, 90));
        mapping.put("facing=west,half=bottom,shape=outer_right", stairVariant(baseName, "_outer", true, null, 180));
        mapping.put("facing=west,half=bottom,shape=straight", stairVariant(baseName, "", true, null, 180));

        // top
        mapping.put("facing=east,half=top,shape=inner_left", stairVariant(baseName, "_inner", true, 180, null));
        mapping.put("facing=east,half=top,shape=inner_right", stairVariant(baseName, "_inner", true, 180, 90));
        mapping.put("facing=east,half=top,shape=outer_left", stairVariant(baseName, "_outer", true, 180, null));
        mapping.put("facing=east,half=top,shape=outer_right", stairVariant(baseName, "_outer", true, 180, 90));
        mapping.put("facing=east,half=top,shape=straight", stairVariant(baseName, "", true, 180, null));

        mapping.put("facing=north,half=top,shape=inner_left", stairVariant(baseName, "_inner", true, 180, 270));
        mapping.put("facing=north,half=top,shape=inner_right", stairVariant(baseName, "_inner", true, 180, null));
        mapping.put("facing=north,half=top,shape=outer_left", stairVariant(baseName, "_outer", true, 180, 270));
        mapping.put("facing=north,half=top,shape=outer_right", stairVariant(baseName, "_outer", true, 180, null));
        mapping.put("facing=north,half=top,shape=straight", stairVariant(baseName, "", true, 180, 270));

        mapping.put("facing=south,half=top,shape=inner_left", stairVariant(baseName, "_inner", true, 180, 90));
        mapping.put("facing=south,half=top,shape=inner_right", stairVariant(baseName, "_inner", true, 180, 180));
        mapping.put("facing=south,half=top,shape=outer_left", stairVariant(baseName, "_outer", true, 180, 90));
        mapping.put("facing=south,half=top,shape=outer_right", stairVariant(baseName, "_outer", true, 180, 180));
        mapping.put("facing=south,half=top,shape=straight", stairVariant(baseName, "", true, 180, 90));

        mapping.put("facing=west,half=top,shape=inner_left", stairVariant(baseName, "_inner", true, 180, 180));
        mapping.put("facing=west,half=top,shape=inner_right", stairVariant(baseName, "_inner", true, 180, 270));
        mapping.put("facing=west,half=top,shape=outer_left", stairVariant(baseName, "_outer", true, 180, 180));
        mapping.put("facing=west,half=top,shape=outer_right", stairVariant(baseName, "_outer", true, 180, 270));
        mapping.put("facing=west,half=top,shape=straight", stairVariant(baseName, "", true, 180, 180));
        return mapping;
    }

    private Map<String, Object> stairVariant(String baseName, String suffix, boolean uvlock, Integer x, Integer y) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("model", namespaced.apply("block/" + baseName + suffix));
        if (Boolean.TRUE.equals(uvlock)) {
            map.put("uvlock", true);
        }
        if (x != null) {
            map.put("x", x);
        }
        if (y != null) {
            map.put("y", y);
        }
        return map;
    }

    private Map<String, Object> pillarModel(GeneratedBlock block) {
        var pillarTextures = block.entry().pillarTextures();
        String side = namespaced.apply("block/" + pillarTextures.sideTexture());
        String end = namespaced.apply("block/" + pillarTextures.endTexture());
        return Map.of(
                "parent", "minecraft:block/cube_column",
                "textures", Map.of(
                        "end", end,
                        "side", side));
    }

    private Map<String, Object> cubeModel(GeneratedBlock block) {
        if (block.usesOverlay()) {
            return Map.of(
                    "parent", namespaced.apply("block/ore_overlay"),
                    "render_type", "minecraft:cutout",
                    "textures", Map.of(
                            "all", block.host().baseTexture(),
                            "layer0", namespaced.apply("block/" + block.texture())));
        }
        return Map.of(
                "parent", "minecraft:block/cube_all",
                "textures", Map.of("all", namespaced.apply("block/" + block.texture())));
    }

    private Map<String, Map<String, Object>> slabModels(GeneratedBlock block) {
        String tex = namespaced.apply("block/" + block.texture());
        Map<String, Object> base = Map.of(
                "parent", "minecraft:block/slab",
                "textures", Map.of("bottom", tex, "top", tex, "side", tex));
        Map<String, Object> top = Map.of(
                "parent", "minecraft:block/slab_top",
                "textures", Map.of("bottom", tex, "top", tex, "side", tex));
        return Map.of(
                block.name(), base,
                block.name() + "_top", top);
    }

    private Map<String, Map<String, Object>> stairModels(GeneratedBlock block) {
        String tex = namespaced.apply("block/" + block.texture());
        Map<String, Object> base = Map.of(
                "parent", "minecraft:block/stairs",
                "textures", Map.of("bottom", tex, "top", tex, "side", tex));
        Map<String, Object> inner = Map.of(
                "parent", "minecraft:block/inner_stairs",
                "textures", Map.of("bottom", tex, "top", tex, "side", tex));
        Map<String, Object> outer = Map.of(
                "parent", "minecraft:block/outer_stairs",
                "textures", Map.of("bottom", tex, "top", tex, "side", tex));
        return Map.of(
                block.name(), base,
                block.name() + "_inner", inner,
                block.name() + "_outer", outer);
    }

    private Map<String, Map<String, Object>> wallModels(GeneratedBlock block) {
        String tex = namespaced.apply("block/" + block.texture());
        Map<String, Object> post = Map.of(
                "parent", "minecraft:block/template_wall_post",
                "textures", Map.of("wall", tex));
        Map<String, Object> side = Map.of(
                "parent", "minecraft:block/template_wall_side",
                "textures", Map.of("wall", tex));
        Map<String, Object> sideTall = Map.of(
                "parent", "minecraft:block/template_wall_side_tall",
                "textures", Map.of("wall", tex));
        Map<String, Object> inv = Map.of(
                "parent", "minecraft:block/wall_inventory",
                "textures", Map.of("wall", tex));
        return Map.of(
                block.name() + "_post", post,
                block.name() + "_side", side,
                block.name() + "_side_tall", sideTall,
                block.name() + "_inventory", inv);
    }

    private Map<String, Map<String, Object>> fenceModels(GeneratedBlock block) {
        String tex = namespaced.apply("block/" + block.texture());
        Map<String, Object> post = Map.of(
                "parent", "minecraft:block/fence_post",
                "textures", Map.of("texture", tex));
        Map<String, Object> side = Map.of(
                "parent", "minecraft:block/fence_side",
                "textures", Map.of("texture", tex));
        return Map.of(
                block.name() + "_post", post,
                block.name() + "_side", side,
                block.name() + "_inventory", Map.of(
                        "parent", "minecraft:block/fence_inventory",
                        "textures", Map.of("texture", tex)));
    }

    private Map<String, Map<String, Object>> fenceGateModels(GeneratedBlock block) {
        String tex = namespaced.apply("block/" + block.texture());
        Map<String, Object> base = Map.of(
                "parent", "minecraft:block/template_fence_gate",
                "textures", Map.of("texture", tex));
        Map<String, Object> open = Map.of(
                "parent", "minecraft:block/template_fence_gate_open",
                "textures", Map.of("texture", tex));
        Map<String, Object> wall = Map.of(
                "parent", "minecraft:block/template_fence_gate_wall",
                "textures", Map.of("texture", tex));
        Map<String, Object> wallOpen = Map.of(
                "parent", "minecraft:block/template_fence_gate_wall_open",
                "textures", Map.of("texture", tex));
        return Map.of(
                block.name(), base,
                block.name() + "_open", open,
                block.name() + "_wall", wall,
                block.name() + "_wall_open", wallOpen);
    }

    private Map<String, Map<String, Object>> doorModels(GeneratedBlock block) {
        // Vanilla Minecraft door parent models (door_bottom_left etc.) expect
        // "bottom" and "top" texture keys. Each key maps to the corresponding
        // half texture: bottom → _bottom.png, top → _top.png.
        String bottom = namespaced.apply("block/" + block.texture() + "_bottom");
        String top = namespaced.apply("block/" + block.texture() + "_top");
        Map<String, Object> bottomLeft = Map.of(
                "parent", "minecraft:block/door_bottom_left",
                "textures", Map.of("bottom", bottom, "top", top));
        Map<String, Object> bottomRight = Map.of(
                "parent", "minecraft:block/door_bottom_right",
                "textures", Map.of("bottom", bottom, "top", top));
        Map<String, Object> bottomLeftOpen = Map.of(
                "parent", "minecraft:block/door_bottom_left_open",
                "textures", Map.of("bottom", bottom, "top", top));
        Map<String, Object> bottomRightOpen = Map.of(
                "parent", "minecraft:block/door_bottom_right_open",
                "textures", Map.of("bottom", bottom, "top", top));
        Map<String, Object> topLeft = Map.of(
                "parent", "minecraft:block/door_top_left",
                "textures", Map.of("bottom", bottom, "top", top));
        Map<String, Object> topRight = Map.of(
                "parent", "minecraft:block/door_top_right",
                "textures", Map.of("bottom", bottom, "top", top));
        Map<String, Object> topLeftOpen = Map.of(
                "parent", "minecraft:block/door_top_left_open",
                "textures", Map.of("bottom", bottom, "top", top));
        Map<String, Object> topRightOpen = Map.of(
                "parent", "minecraft:block/door_top_right_open",
                "textures", Map.of("bottom", bottom, "top", top));
        return Map.of(
                block.name() + "_bottom_left", bottomLeft,
                block.name() + "_bottom_right", bottomRight,
                block.name() + "_bottom_left_open", bottomLeftOpen,
                block.name() + "_bottom_right_open", bottomRightOpen,
                block.name() + "_top_left", topLeft,
                block.name() + "_top_right", topRight,
                block.name() + "_top_left_open", topLeftOpen,
                block.name() + "_top_right_open", topRightOpen);
    }

    private Map<String, Map<String, Object>> trapdoorModels(GeneratedBlock block) {
        String tex = namespaced.apply("block/" + block.texture());
        Map<String, Object> bottom = Map.of(
                "parent", "minecraft:block/template_trapdoor_bottom",
                "textures", Map.of("texture", tex));
        Map<String, Object> top = Map.of(
                "parent", "minecraft:block/template_trapdoor_top",
                "textures", Map.of("texture", tex));
        Map<String, Object> open = Map.of(
                "parent", "minecraft:block/template_trapdoor_open",
                "textures", Map.of("texture", tex));
        return Map.of(
                block.name() + "_bottom", bottom,
                block.name() + "_top", top,
                block.name() + "_open", open);
    }

    private Map<String, Map<String, Object>> buttonModels(GeneratedBlock block) {
        String tex = namespaced.apply("block/" + block.texture());
        Map<String, Object> base = Map.of(
                "parent", "minecraft:block/button",
                "textures", Map.of("texture", tex));
        Map<String, Object> pressed = Map.of(
                "parent", "minecraft:block/button_pressed",
                "textures", Map.of("texture", tex));
        return Map.of(
                block.name(), base,
                block.name() + "_pressed", pressed);
    }

    private Map<String, Map<String, Object>> pressurePlateModels(GeneratedBlock block) {
        String tex = namespaced.apply("block/" + block.texture());
        Map<String, Object> base = Map.of(
                "parent", "minecraft:block/pressure_plate",
                "textures", Map.of("texture", tex));
        Map<String, Object> down = Map.of(
                "parent", "minecraft:block/pressure_plate_down",
                "textures", Map.of("texture", tex));
        return Map.of(
                block.name(), base,
                block.name() + "_down", down);
    }

    private Map<String, Object> slabLoot(GeneratedBlock block) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("type", "minecraft:item");
        entry.put("name", namespaced.apply(block.name()));
        List<Map<String, Object>> functions = new ArrayList<>();
        functions.add(Map.of(
                "function", "minecraft:set_count",
                "conditions", List.of(Map.of(
                        "condition", "minecraft:block_state_property",
                        "block", namespaced.apply(block.name()),
                        "properties", Map.of("type", "double"))),
                "count", 2));
        functions.add(Map.of("function", "minecraft:explosion_decay"));
        entry.put("functions", functions);
        Map<String, Object> pool = new LinkedHashMap<>();
        pool.put("rolls", 1.0);
        pool.put("bonus_rolls", 0.0);
        pool.put("entries", List.of(entry));
        return Map.of("type", "minecraft:block", "pools", List.of(pool));
    }

    private Map<String, Object> doorLoot(GeneratedBlock block) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("type", "minecraft:item");
        entry.put("name", namespaced.apply(block.name()));
        entry.put("conditions", List.of(Map.of(
                "condition", "minecraft:block_state_property",
                "block", namespaced.apply(block.name()),
                "properties", Map.of("half", "lower"))));
        entry.put("functions", List.of(Map.of("function", "minecraft:explosion_decay")));
        Map<String, Object> pool = new LinkedHashMap<>();
        pool.put("rolls", 1.0);
        pool.put("bonus_rolls", 0.0);
        pool.put("entries", List.of(entry));
        return Map.of("type", "minecraft:block", "pools", List.of(pool));
    }

    private final class BlockResourceBuilder {
        private final GeneratedBlock block;
        private Map<String, Object> blockstatePayload;
        private Map<String, Map<String, Object>> blockModelPayloads;
        private Map<String, Object> itemModelPayload;
        private Map<String, Object> lootPayload;

        private BlockResourceBuilder(GeneratedBlock block) {
            this.block = block;
        }

        private BlockResourceBuilder blockstate(Map<String, Object> payload) {
            this.blockstatePayload = payload;
            return this;
        }

        private BlockResourceBuilder blockModels(Map<String, Map<String, Object>> payloads) {
            this.blockModelPayloads = payloads;
            return this;
        }

        private BlockResourceBuilder itemModel(Map<String, Object> payload) {
            this.itemModelPayload = payload;
            return this;
        }

        private BlockResourceBuilder lootTable(Map<String, Object> payload) {
            this.lootPayload = payload;
            return this;
        }

        private void write() throws IOException {
            if (blockstatePayload != null) {
                Path target = assetsDir.resolve("blockstates").resolve(block.name() + ".json");
                writeJson(target, blockstatePayload);
            }
            if (blockModelPayloads != null && !blockModelPayloads.isEmpty()) {
                for (Map.Entry<String, Map<String, Object>> entry : blockModelPayloads.entrySet()) {
                    Path target = assetsDir.resolve("models").resolve("block").resolve(entry.getKey() + ".json");
                    writeJson(target, entry.getValue());
                }
            }
            if (itemModelPayload != null) {
                Path target = assetsDir.resolve("models").resolve("item").resolve(block.name() + ".json");
                writeJson(target, itemModelPayload);
            }
            if (lootPayload != null) {
                Path target = dataDir.resolve("loot_table").resolve("blocks").resolve(block.name() + ".json");
                writeJson(target, lootPayload);
            }
        }
    }
}
