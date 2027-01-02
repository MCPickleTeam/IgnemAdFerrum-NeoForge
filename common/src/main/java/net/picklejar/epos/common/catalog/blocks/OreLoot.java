package net.picklejar.epos.common.catalog.blocks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class OreLoot {
    private static final String FORTUNE = "{ \"function\": \"minecraft:apply_bonus\", \"enchantment\": \"minecraft:fortune\", \"formula\": \"minecraft:ore_drops\" }, ";
    private static final String FORTUNE_MORE = "{ \"function\": \"minecraft:apply_bonus\", \"enchantment\": \"minecraft:fortune\", "
            + "\"formula\": \"minecraft:uniform_bonus_count\", \"parameters\": { \"bonusMultiplier\": 1 } }, ";
    private static final String HALF = ", \"conditions\": [{ \"condition\": \"minecraft:random_chance\", \"chance\": 0.5 }]";

    private record Drop(String ore, String item, int least, int most, boolean half, String fortune) {
    }

    private static final List<Drop> DROPS = List.of(
            new Drop("poor_coal_ore", "coal", 1, 1, true, FORTUNE),
            new Drop("poor_diamond_ore", "diamond", 1, 1, true, FORTUNE),
            new Drop("poor_emerald_ore", "emerald", 1, 1, true, FORTUNE),
            new Drop("poor_lapis_ore", "lapis_lazuli", 2, 3, false, FORTUNE),
            new Drop("poor_redstone_ore", "redstone", 1, 2, false, FORTUNE_MORE),
            new Drop("lapis_ore", "lapis_lazuli", 4, 9, false, FORTUNE),
            new Drop("redstone_ore", "redstone", 4, 5, false, FORTUNE_MORE));

    private static final String CURSED = "{ \"type\": \"minecraft:item\", \"name\": \"epos:stony_cursed_moralite_ore\", \"conditions\": [{ "
            + "\"condition\": \"minecraft:any_of\", \"terms\": [{ \"condition\": \"minecraft:location_check\", \"predicate\": { \"biomes\": "
            + "\"#epos:cursed_ground\" } }, { \"condition\": \"minecraft:random_chance\", \"chance\": 0.08 }] }] },\n";

    private OreLoot() {
    }

    public static void generate(Path resources) throws IOException {
        List<Path> tables;
        try (var files = Files.list(resources.resolve("data/epos/loot_table/blocks"))) {
            tables = files.toList();
        }
        for (Path table : tables) {
            String id = table.getFileName().toString().replace(".json", "");
            if (id.endsWith("moralite_ore")) {
                Files.writeString(table, moralite(id, id.endsWith("poor_moralite_ore")), StandardCharsets.UTF_8);
            }
            for (Drop drop : DROPS) {
                if (id.equals(drop.ore()) || id.endsWith("_" + drop.ore())) {
                    Files.writeString(table, json(id, drop), StandardCharsets.UTF_8);
                    break;
                }
            }
        }
    }

    private static String whole(String id) {
        return "{ \"type\": \"minecraft:block\", \"pools\": [{ \"rolls\": 1, \"entries\": [{ \"type\": \"minecraft:alternatives\", \"children\": [\n"
                + "  { \"type\": \"minecraft:item\", \"name\": \"epos:" + id + "\", \"conditions\": [{ \"condition\": \"minecraft:match_tool\", "
                + "\"predicate\": { \"predicates\": { \"minecraft:enchantments\": [{ \"enchantments\": \"minecraft:silk_touch\", "
                + "\"levels\": { \"min\": 1 } }] } } }] },\n";
    }

    private static String moralite(String id, boolean poor) {
        return whole(id) + "  " + CURSED + "  { \"type\": \"minecraft:item\", \"name\": \"epos:" + (poor ? "small_" : "") + "stony_moralite_ore\", "
                + "\"functions\": [ " + FORTUNE + "{ \"function\": \"minecraft:explosion_decay\" } ] }\n] }] }] }\n";
    }

    private static String json(String id, Drop drop) {
        return whole(id)
                + "  { \"type\": \"minecraft:item\", \"name\": \"minecraft:" + drop.item() + "\"" + (drop.half() ? HALF : "") + ", \"functions\": [ "
                + "{ \"function\": \"minecraft:set_count\", \"count\": { \"type\": \"minecraft:uniform\", \"min\": " + drop.least()
                + ", \"max\": " + drop.most() + " } }, " + drop.fortune() + "{ \"function\": \"minecraft:explosion_decay\" } ] }\n] }] }] }\n";
    }
}
