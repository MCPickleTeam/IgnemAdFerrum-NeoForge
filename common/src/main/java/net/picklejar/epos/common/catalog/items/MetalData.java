package net.picklejar.epos.common.catalog.items;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MetalData {
    private MetalData() {
    }

    private static boolean noForging;

    private static String becomes(MetalCatalog metal, String key) {
        if (!metal.becomes.has(key)) {
            return "";
        }
        var made = metal.becomes.getAsJsonObject(key);
        return ", \"becomes\": " + made.get("item") + (made.has("made_with") ? ", \"made_with\": " + made.get("made_with") : "");
    }

    private static void write(Path file, String json) throws IOException {
        if (noForging && file.getParent().getFileName().toString().equals("anvil")) {
            return;
        }
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }

    private static void anvil(Path smithing, String name, String input, String form, String result, String count, int strikes)
            throws IOException {
        write(smithing.resolve("anvil/" + name + ".json"), String.format(
                "{ \"input\": \"%s\", \"form\": \"%s\", \"result\": \"%s\", \"count\": %s, \"strikes\": %d }", input, form, result, count, strikes));
    }

    private static void fitting(Path smithing, MetalCatalog metal, String part, String slot, String key, int volume, double covers) throws IOException {
        write(smithing.resolve("modules/" + metal.id + "_" + part + ".json"), String.format(
                "{ \"item\": \"epos:%s_%s\", \"slot\": \"%s\", \"key\": \"%s%s\", \"material\": \"%s\", \"volume\": %d%s }",
                metal.id, part, slot, key, metal.id, metal.id, volume, covers == 1 ? "" : ", \"covers\": " + covers));
    }

    private static void shooting(Path smithing, MetalCatalog metal, String part, String slot, String key, String more) throws IOException {
        write(smithing.resolve("modules/" + metal.id + "_" + part + ".json"), String.format(
                "{ \"item\": \"epos:%s_%s\", \"slot\": \"%s\", \"key\": \"%s%s\", \"material\": \"%s\", \"volume\": 3%s }",
                metal.id, part, slot, key, metal.id, metal.id, more));
    }

    /** A small part made in the plain grid while simple crafts are on. */
    private static void simple(Path resources, String name, String from, String result, int count) throws IOException {
        write(resources.resolve("data/epos/recipe/simple/" + name + ".json"), String.format(
                "{ \"type\": \"epos:simple_craft\", \"ingredients\": [\"%s\"], \"result\": { \"id\": \"%s\", \"count\": %d } }", from, result, count));
    }

    public static void generate(Path resources) throws IOException {
        generate(resources, metal -> !metal.addon, "metals", true);
    }

    public static void generateAddons(Path resources) throws IOException {
        generate(resources, metal -> metal.addon, "addon_metals", false);
    }

    private static void generate(Path resources, java.util.function.Predicate<MetalCatalog> which, String shared, boolean texgen)
            throws IOException {
        Path smithing = resources.resolve("data/epos/smithing");
        List<String> list = new ArrayList<>();
        for (MetalCatalog metal : MetalCatalog.values()) {
            if (!which.test(metal)) {
                continue;
            }
            String plate = "epos:" + metal.id + "_plate";
            noForging = metal.rustedFrom != null;
            write(smithing.resolve("density/" + metal.id + ".json"), String.format(Locale.ROOT,
                    "{ \"material\": \"%s\", \"density\": %.2f }", metal.id, metal.density));
            if (metal.tint != null) {
                if (metal.kind.forge) {
                    write(smithing.resolve("metals/" + metal.id + ".json"), String.format(Locale.ROOT,
                            "{ \"items\": [\"%s\"], \"work\": [%d, %d], \"burns\": %d, \"nugget\": \"%s\", \"hardness\": %.2f }",
                            metal.ingot, metal.workLow, metal.workHigh, metal.burns, metal.nugget(), metal.hardness));
                }
                if (metal.rustedFrom == null) {
                    write(smithing.resolve("melting/" + metal.id + "_ingot.json"), String.format(
                        "{ \"input\": \"%s\", \"melts\": %d, \"result\": \"%s\" }", metal.ingot, metal.melts, metal.ingot));
                }
                if (metal.alloy != null) {
                    List<String> parts = new ArrayList<>();
                    for (String part : metal.alloy.split(",")) {
                        int range = part.lastIndexOf(':');
                        String[] shares = part.substring(range + 1).split("-");
                        parts.add(String.format("\"%s\": [%s, %s]", part.substring(0, range), shares[0], shares[1]));
                    }
                    write(smithing.resolve("alloys/" + metal.id + ".json"), String.format(
                            "{ \"result\": \"%s\", \"melts\": %d, \"parts\": { %s } }", metal.ingot, metal.melts, String.join(", ", parts)));
                }
            }
            if (metal.kind.forge) {
                anvil(smithing, metal.id + "_ingot_to_plate", metal.ingot, "plate", plate, "1", metal.strikes);
                if (metal.kind.nails) {
                    anvil(smithing, metal.id + "_ingot_to_nails", metal.ingot, "nails", "epos:" + metal.id + "_nails", "9", Math.max(4, metal.strikes / 2));
                    write(smithing.resolve("modules/" + metal.id + "_nails.json"), String.format(
                            "{ \"item\": \"epos:%s_nails\", \"slot\": \"binding\", \"key\": \"rivets_%s\", \"material\": \"%s\", \"holds\": \"tang\", \"durability\": %d, \"knowledge\": \"epos:part/nails\" }",
                            metal.id, metal.id, metal.id, metal.kind.armour ? 50 : 25));
                    anvil(smithing, metal.id + "_nugget_to_nail", metal.nugget(), "nails", "epos:" + metal.id + "_nails", "1", 2);
                }
                anvil(smithing, metal.id + "_ingot_to_nuggets", metal.ingot, "nuggets", metal.nugget(), "9", Math.max(3, metal.strikes / 3));
                if (metal.kind.wire) {
                    anvil(smithing, metal.id + "_wire_to_nugget", "epos:" + metal.id + "_wire", "nugget", metal.nugget(), "3", 2);
                }
                if (metal.ownNugget() && metal.tint != null) {
                    write(smithing.resolve("melting/" + metal.id + "_nugget.json"), String.format(
                            "{ \"input\": \"%s\", \"melts\": %d, \"result\": \"%s\" }", metal.nugget(), metal.melts, metal.ingot));
                }
            }
            if (metal.kind.tools) {
                write(smithing.resolve("tool_materials/" + metal.id + ".json"), String.format(Locale.ROOT,
                        "{ \"material\": \"%s\", \"tier\": \"%s\", \"speed\": %.1f, \"durability\": %d, \"damage\": %.1f }",
                        metal.id, metal.tier, metal.speed, metal.durability, metal.damage));
                for (MetalCatalog.Head head : MetalCatalog.HEADS) {
                    String suffix = head.part() == null ? head.kind() + "_half" : head.part().suffix();
                    String item = "epos:" + metal.id + "_" + suffix;
                    String key = head.style().equals("common") ? head.kind() + "_" + metal.id : head.kind() + "_" + head.style() + "_" + metal.id;
                    write(smithing.resolve("modules/" + metal.id + "_" + suffix + ".json"), String.format(
                            "{ \"item\": \"%s\", \"slot\": \"head\", \"kind\": \"%s\", \"material\": \"%s\", \"sides\": %d, \"key\": \"%s\", \"style\": \"%s\"%s }",
                            item, head.kind(), metal.id, head.sides(), key, head.style(), (head.bonus().isEmpty() ? "" : ", " + head.bonus())
                                    + (head.style().equals("common") ? "" : ", \"knowledge\": \"epos:faction/" + head.style() + "/" + head.kind() + "\"") + becomes(metal, head.style().equals("common") ? head.kind() : "")));
                    String from = switch (head.from()) {
                        case "ingot" -> metal.ingot;
                        case "rod" -> "epos:" + metal.id + "_rod";
                        default -> plate;
                    };
                    if (head.from().equals("rod") && !metal.kind.armour) {
                        continue;
                    }
                    write(smithing.resolve("anvil/" + metal.id + "_" + head.from() + "_to_" + suffix + ".json"), String.format(
                            "{ \"input\": \"%s\", \"input_count\": %d, %s\"form\": \"%s\", \"result\": \"%s\", \"count\": 1, \"strikes\": %d }",
                            from, head.count(), head.with() == null ? "" : "\"with\": \"" + plate + "\", ", suffix, item,
                            Math.round(metal.strikes * head.work())));
                }
            }
            if (metal.kind.armour) {
                anvil(smithing, metal.id + "_ingot_to_rod", metal.ingot, "rod", "epos:" + metal.id + "_rod", "1", Math.max(4, metal.strikes - 2));
                if (metal.kind.tools) {
                    anvil(smithing, metal.id + "_rod_to_guard", "epos:" + metal.id + "_rod", "guard", "epos:" + metal.id + "_guard", "1", Math.max(4, metal.strikes / 2));
                    write(smithing.resolve("modules/" + metal.id + "_guard.json"), String.format(
                            "{ \"item\": \"epos:%s_guard\", \"slot\": \"guard\", \"key\": \"guard_%s\", \"material\": \"%s\", \"volume\": 5 }",
                            metal.id, metal.id, metal.id));
                    fitting(smithing, metal, "curved_guard", "guard", "guard_curved_", 6, 1.2);
                    fitting(smithing, metal, "ornate_guard", "guard", "guard_ornate_", 7, 1.2);
                    fitting(smithing, metal, "pommel", "pommel", "pommel_knob_", 3, 1);
                    fitting(smithing, metal, "disc_pommel", "pommel", "pommel_disc_", 5, 1);
                    shooting(smithing, metal, "bow_tips", "tips", "tips_", ", \"damage\": 0.04, \"speed\": 0.97");
                    anvil(smithing, metal.id + "_nugget_to_bow_tips", metal.nugget(), "bow_tips", "epos:" + metal.id + "_bow_tips", "1", Math.max(4, metal.strikes / 2));
                    shooting(smithing, metal, "crossbow_trigger", "trigger", "trigger_hook_", "");
                    shooting(smithing, metal, "crossbow_lever", "trigger", "trigger_lever_", ", \"damage\": 0.06, \"speed\": 1.05");
                    shooting(smithing, metal, "crossbow_stirrup", "stirrup", "stirrup_", ", \"speed\": 1.2");
                    anvil(smithing, metal.id + "_rod_to_crossbow_trigger", "epos:" + metal.id + "_rod", "crossbow_trigger", "epos:" + metal.id + "_crossbow_trigger", "2", Math.max(4, metal.strikes / 2));
                    anvil(smithing, metal.id + "_rod_to_crossbow_lever", "epos:" + metal.id + "_rod", "crossbow_lever", "epos:" + metal.id + "_crossbow_lever", "1", Math.max(5, metal.strikes * 2 / 3));
                    anvil(smithing, metal.id + "_rod_to_crossbow_stirrup", "epos:" + metal.id + "_rod", "crossbow_stirrup", "epos:" + metal.id + "_crossbow_stirrup", "1", Math.max(5, metal.strikes * 2 / 3));
                    anvil(smithing, metal.id + "_rod_to_curved_guard", "epos:" + metal.id + "_rod", "curved_guard", "epos:" + metal.id + "_curved_guard", "1", Math.max(6, metal.strikes * 3 / 4));
                    write(smithing.resolve("anvil/" + metal.id + "_guard_to_ornate_guard.json"), String.format(
                            "{ \"input\": \"epos:%s_curved_guard\", \"with\": \"minecraft:gold_nugget\", \"with_count\": 4, \"form\": \"ornate_guard\", \"result\": \"epos:%s_ornate_guard\", \"count\": 1, \"strikes\": %d }",
                            metal.id, metal.id, Math.max(6, metal.strikes * 3 / 4)));
                    for (String[] knob : new String[][] {{"pommel", "3"}, {"disc_pommel", "5"}}) {
                        write(smithing.resolve("anvil/" + metal.id + "_nugget_to_" + knob[0] + ".json"), String.format(
                                "{ \"input\": \"%s\", \"input_count\": %s, \"form\": \"%s\", \"result\": \"epos:%s_%s\", \"count\": 1, \"strikes\": %d }",
                                metal.nugget(), knob[1], knob[0], metal.id, knob[0], Math.max(4, metal.strikes / 2)));
                    }
                }
                for (String[] shaped : new String[][] {{"helmet_bowl", "2", "3.0"},
                        {"sallet_bowl", "3", "3.2"}, {"kettle_hat_bowl", "3", "2.6"}, {"shishak_bowl", "2", "3.4"},
                        {"barbute_bowl", "3", "3.4"}, {"great_helm_bowl", "4", "3.6"}, {"bascinet_bowl", "3", "3.8"},
                        {"breastplate", "2", "2.5"}, {"peascod_plate", "3", "3.6"}, {"mirror_plate", "1", "2.4"}, {"backplate", "2", "2.0"},
                        {"vambrace_tube", "1", "1.5"}, {"greave_shell", "1", "1.5"}, {"sabaton_shell", "1", "1.8"}, {"gauntlet_plates", "1", "1.4"}}) {
                    write(smithing.resolve("anvil/" + metal.id + "_plate_to_" + shaped[0] + ".json"), String.format(
                            "{ \"input\": \"%s\", \"input_count\": %s, \"form\": \"%s\", \"result\": \"epos:%s_%s\", \"count\": 1, \"strikes\": %d }",
                            plate, shaped[1], shaped[0], metal.id, shaped[0], Math.round(metal.strikes * Float.parseFloat(shaped[2]))));
                }
                write(smithing.resolve("anvil/" + metal.id + "_plate_to_lames.json"), String.format(
                        "{ \"input\": \"%s\", \"form\": \"lames\", \"result\": \"epos:%s_lames\", \"count\": 4, \"strikes\": %d }",
                        plate, metal.id, metal.strikes));
                for (String dyed : List.of("cuirass", "brigandine", "coat_of_plates", "lamellar", "scale_armor", "mirror_armor",
                        "splinted_vambraces", "bazubands", "greaves", "splinted_greaves", "plated_shoes")) {
                    String id = "epos:" + metal.id + "_" + dyed;
                    write(resources.resolve("data/epos/recipe/" + metal.id + "_" + dyed + "_dyed.json"), String.format(
                            "{ \"type\": \"minecraft:crafting_dye\", \"category\": \"misc\", \"dye\": \"#minecraft:dyes\", \"group\": \"dyed_epos\", \"result\": { \"id\": \"%s\" }, \"target\": \"%s\" }", id, id));
                }
                for (String shoulders : List.of("scales", "simple")) {
                    String id = "epos:" + metal.id + "_vambraces";
                    write(resources.resolve("data/epos/recipe/" + metal.id + "_vambraces_" + shoulders + "_dyed.json"), String.format(
                            "{ \"type\": \"minecraft:crafting_dye\", \"category\": \"misc\", \"dye\": \"#minecraft:dyes\", \"group\": \"dyed_epos\", \"result\": { \"id\": \"%s\" }, \"target\": { \"neoforge:ingredient_type\": \"neoforge:components\", \"items\": \"%s\", \"components\": { \"epos:shoulders\": \"%s\" } } }", id, id, shoulders));
                }
                for (String plumed : List.of("sallet", "kettle_hat", "shishak", "barbute", "great_helm", "bascinet")) {
                    String id = "epos:" + metal.id + "_" + plumed;
                    write(resources.resolve("data/epos/recipe/" + metal.id + "_" + plumed + "_dyed.json"), String.format(
                            "{ \"type\": \"minecraft:crafting_dye\", \"category\": \"misc\", \"dye\": \"#minecraft:dyes\", \"group\": \"dyed_epos\", \"result\": { \"id\": \"%s\" }, \"target\": { \"neoforge:ingredient_type\": \"neoforge:components\", \"items\": \"%s\", \"components\": { \"epos:plume\": true } } }", id, id));
                }
                if (metal.kind.tools) {
                    write(smithing.resolve("modules/" + metal.id + "_rod.json"), String.format(
                            "{ \"item\": \"epos:%s_rod\", \"slot\": \"handle\", \"key\": \"%s_rod\", \"durability\": %d, \"speed\": 0.95, \"damage\": 0.5, \"material\": \"%s\", \"knowledge\": \"epos:part/handle/rod\", \"pair\": { \"becomes\": \"epos:tongs\"%s } }",
                            metal.id, metal.id, metal.durability / 3, metal.id, metal.id.equals("iron") ? ", \"with\": \"epos:iron_spring\"" : ""));
                }
            }
            if (metal.kind.wire && !metal.kind.mail) {
                write(smithing.resolve("modules/" + metal.id + "_wire.json"), String.format(
                        "{ \"item\": \"epos:%s_wire\", \"slot\": \"wrap\", \"key\": \"%s_wire\", \"durability\": 15, \"speed\": 1.04 }",
                        metal.id, metal.id));
            }
            if (metal.kind.mail) {
                write(smithing.resolve("anvil/" + metal.id + "_plate_to_punched_rings.json"), String.format(
                        "{ \"input\": \"%s\", \"form\": \"punched_rings\", \"result\": \"epos:%s_chains\", \"count\": 6, \"scrap\": 3, \"strikes\": %d }",
                        plate, metal.id, Math.max(4, metal.strikes / 2)));
            }
            if (metal.kind.wire) {
                if (!metal.kind.armour) {
                    anvil(smithing, metal.id + "_ingot_to_rod", metal.ingot, "rod", "epos:" + metal.id + "_rod", "1", Math.max(4, metal.strikes - 2));
                }
                if (metal.kind.nails) {
                    anvil(smithing, metal.id + "_rod_to_nails", "epos:" + metal.id + "_rod", "nails", "epos:" + metal.id + "_nails", "9", Math.max(4, metal.strikes / 2));
                }
                write(smithing.resolve("drawing/" + metal.id + ".json"), String.format(
                        "{ \"input\": \"epos:%s_rod\", \"result\": \"epos:%s_wire\", \"count\": 3, \"passes\": 4, \"max\": { \"width\": 6, \"thickness\": 6 } }",
                        metal.id, metal.id));
            }
            if (metal.rustedFrom == null) {
                String id = "epos:" + metal.id;
                if (metal.kind.nails) {
                    simple(resources, metal.id + "_nail", metal.nugget(), id + "_nails", 1);
                }
                if (metal.kind.wire) {
                    simple(resources, metal.id + "_wire", id + "_rod", id + "_wire", 3);
                }
                if (metal.kind.mail) {
                    simple(resources, metal.id + "_chains", id + "_wire", id + "_chains", 3);
                }
            }
            noForging = false;
            List<String> parts = metal.parts().stream().map(part -> "\"" + part.suffix() + "\"").toList();
            list.add(String.format("  { \"id\": \"%s\", \"kind\": \"%s\", \"ingot\": \"%s\", \"tint\": %s, \"rusted_from\": %s, \"parts\": [%s] }",
                    metal.id, metal.kind.name().toLowerCase(Locale.ROOT), metal.ingotTexture,
                    metal.tint == null ? "null" : "\"" + metal.tint + "\"", metal.rustedFrom == null ? "null" : "\"" + metal.rustedFrom + "\"", String.join(", ", parts)));
        }
        if (texgen) {
            write(resources.getParent().resolve("texgen/metals.json"), "[\n" + String.join(",\n", list) + "\n]");
        }
        Map<String, String> base = new LinkedHashMap<>();
        base.put("mail_coif", "\"material\": \"mail\", \"stamina_cost_increase\": 0.01, \"defense\": {DEF 27 12 43}, \"protected_parts\": { \"neck\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"side_head\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"crown\": { \"protection\": 0.8, \"impact_mitigation\": 0.12 } }");
        base.put("mail_hauberk", "\"material\": \"mail\", \"stamina_cost_increase\": 0.04, \"movement_speed_penalty\": 0.02, \"defense\": {DEF 28 15 50}, \"protected_parts\": { \"chest\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"abdomen\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"shoulder\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"arm\": { \"protection\": 0.8, \"impact_mitigation\": 0.12 }, \"thigh\": { \"protection\": 0.4, \"impact_mitigation\": 0.08 } }");
        base.put("mail_chausses", "\"material\": \"mail\", \"stamina_cost_increase\": 0.02, \"movement_speed_penalty\": 0.02, \"defense\": {DEF 27 12 45}, \"protected_parts\": { \"thigh\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"knee\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"calf\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"foot\": { \"protection\": 0.6, \"impact_mitigation\": 0.08 } }");
        base.put("helmet", "\"material\": \"plate\", \"stamina_cost_increase\": 0.02, \"defense\": {DEF 50 36 54}, \"protected_parts\": { \"crown\": { \"protection\": 1, \"impact_mitigation\": 0.45 }, \"side_head\": { \"protection\": 1, \"impact_mitigation\": 0.42 }, \"face\": { \"protection\": 0.3, \"impact_mitigation\": 0.16 } }");
        base.put("sallet", "\"material\": \"plate\", \"stamina_cost_increase\": 0.02, \"defense\": {DEF 50 36 54}, \"protected_parts\": { \"crown\": { \"protection\": 1, \"impact_mitigation\": 0.45 }, \"side_head\": { \"protection\": 0.8, \"impact_mitigation\": 0.36 }, \"face\": { \"protection\": 0.25, \"impact_mitigation\": 0.14 }, \"neck\": { \"protection\": 0.5, \"impact_mitigation\": 0.2 } }");
        base.put("kettle_hat", "\"material\": \"plate\", \"stamina_cost_increase\": 0.015, \"defense\": {DEF 50 38 54}, \"protected_parts\": { \"crown\": { \"protection\": 1, \"impact_mitigation\": 0.5 }, \"side_head\": { \"protection\": 0.6, \"impact_mitigation\": 0.3 }, \"face\": { \"protection\": 0.35, \"impact_mitigation\": 0.16 } }");
        base.put("shishak", "\"material\": \"plate\", \"stamina_cost_increase\": 0.015, \"defense\": {DEF 50 38 56}, \"protected_parts\": { \"crown\": { \"protection\": 1, \"impact_mitigation\": 0.5 }, \"side_head\": { \"protection\": 0.5, \"impact_mitigation\": 0.25 }, \"face\": { \"protection\": 0.3, \"impact_mitigation\": 0.16 } }");
        base.put("barbute", "\"material\": \"plate\", \"stamina_cost_increase\": 0.025, \"defense\": {DEF 52 37 55}, \"protected_parts\": { \"crown\": { \"protection\": 1, \"impact_mitigation\": 0.45 }, \"side_head\": { \"protection\": 1, \"impact_mitigation\": 0.44 }, \"face\": { \"protection\": 0.65, \"impact_mitigation\": 0.3 }, \"neck\": { \"protection\": 0.3, \"impact_mitigation\": 0.16 } }");
        base.put("great_helm", "\"material\": \"plate\", \"stamina_cost_increase\": 0.04, \"defense\": {DEF 54 40 58}, \"protected_parts\": { \"crown\": { \"protection\": 1, \"impact_mitigation\": 0.46 }, \"side_head\": { \"protection\": 1, \"impact_mitigation\": 0.46 }, \"face\": { \"protection\": 1, \"impact_mitigation\": 0.4 }, \"neck\": { \"protection\": 0.4, \"impact_mitigation\": 0.2 } }");
        base.put("bascinet", "\"material\": \"plate\", \"stamina_cost_increase\": 0.02, \"defense\": {DEF 54 39 58}, \"protected_parts\": { \"crown\": { \"protection\": 1, \"impact_mitigation\": 0.48 }, \"side_head\": { \"protection\": 1, \"impact_mitigation\": 0.45 }, \"face\": { \"protection\": 0.25, \"impact_mitigation\": 0.14 } }");
        base.put("cuirass", "\"material\": \"plate\", \"stamina_cost_increase\": 0.05, \"attack_speed_penalty\": 0.02, \"movement_speed_penalty\": 0.03, \"defense\": {DEF 54 40 58}, \"protected_parts\": { \"chest\": { \"protection\": 0.75, \"impact_mitigation\": 0.45 } }");
        base.put("peascod_cuirass", "\"material\": \"plate\", \"stamina_cost_increase\": 0.055, \"attack_speed_penalty\": 0.025, \"movement_speed_penalty\": 0.035, \"defense\": {DEF 58 42 62}, \"protected_parts\": { \"chest\": { \"protection\": 1, \"impact_mitigation\": 0.54 }, \"abdomen\": { \"protection\": 1, \"impact_mitigation\": 0.48 } }");
        base.put("banded_cuirass", "\"material\": \"plate\", \"stamina_cost_increase\": 0.045, \"attack_speed_penalty\": 0.01, \"movement_speed_penalty\": 0.025, \"defense\": {DEF 52 38 58}, \"protected_parts\": { \"chest\": { \"protection\": 1, \"impact_mitigation\": 0.46 }, \"abdomen\": { \"protection\": 1, \"impact_mitigation\": 0.42 } }");
        base.put("brigandine", "\"material\": \"plate\", \"stamina_cost_increase\": 0.035, \"attack_speed_penalty\": 0.01, \"movement_speed_penalty\": 0.02, \"defense\": {DEF 46 32 52}, \"protected_parts\": { \"chest\": { \"protection\": 1, \"impact_mitigation\": 0.4 }, \"abdomen\": { \"protection\": 0.95, \"impact_mitigation\": 0.36 } }");
        base.put("coat_of_plates", "\"material\": \"plate\", \"stamina_cost_increase\": 0.04, \"attack_speed_penalty\": 0.015, \"movement_speed_penalty\": 0.025, \"defense\": {DEF 46 36 50}, \"protected_parts\": { \"chest\": { \"protection\": 0.95, \"impact_mitigation\": 0.44 }, \"abdomen\": { \"protection\": 0.9, \"impact_mitigation\": 0.38 } }");
        base.put("lamellar", "\"material\": \"plate\", \"stamina_cost_increase\": 0.04, \"attack_speed_penalty\": 0.01, \"movement_speed_penalty\": 0.025, \"defense\": {DEF 42 34 54}, \"protected_parts\": { \"chest\": { \"protection\": 1, \"impact_mitigation\": 0.38 }, \"abdomen\": { \"protection\": 1, \"impact_mitigation\": 0.36 } }");
        base.put("scale_armor", "\"material\": \"plate\", \"stamina_cost_increase\": 0.045, \"attack_speed_penalty\": 0.015, \"movement_speed_penalty\": 0.03, \"defense\": {DEF 38 34 56}, \"protected_parts\": { \"chest\": { \"protection\": 1, \"impact_mitigation\": 0.38 }, \"abdomen\": { \"protection\": 1, \"impact_mitigation\": 0.36 } }");
        base.put("bekhterets", "\"material\": \"plate\", \"stamina_cost_increase\": 0.035, \"attack_speed_penalty\": 0.01, \"movement_speed_penalty\": 0.02, \"defense\": {DEF 44 30 56}, \"protected_parts\": { \"chest\": { \"protection\": 1, \"impact_mitigation\": 0.36 }, \"abdomen\": { \"protection\": 1, \"impact_mitigation\": 0.32 } }");
        base.put("mirror_armor", "\"material\": \"plate\", \"stamina_cost_increase\": 0.02, \"attack_speed_penalty\": 0.005, \"movement_speed_penalty\": 0.01, \"defense\": {DEF 54 40 58}, \"protected_parts\": { \"chest\": { \"protection\": 0.8, \"impact_mitigation\": 0.46 } }");
        base.put("vambraces", "\"material\": \"plate\", \"stamina_cost_increase\": 0.01, \"defense\": {DEF 45 34 52}, \"protected_parts\": { \"arm\": { \"protection\": 1, \"impact_mitigation\": 0.42 }, \"hand\": { \"protection\": 0.3, \"impact_mitigation\": 0.16 } }");
        base.put("splinted_vambraces", "\"material\": \"plate\", \"stamina_cost_increase\": 0.008, \"defense\": {DEF 40 30 50}, \"protected_parts\": { \"arm\": { \"protection\": 0.9, \"impact_mitigation\": 0.34 }, \"hand\": { \"protection\": 0.2, \"impact_mitigation\": 0.12 } }");
        base.put("bazubands", "\"material\": \"plate\", \"stamina_cost_increase\": 0.01, \"defense\": {DEF 46 35 53}, \"protected_parts\": { \"arm\": { \"protection\": 0.85, \"impact_mitigation\": 0.42 }, \"hand\": { \"protection\": 0.2, \"impact_mitigation\": 0.14 } }");
        base.put("greaves", "\"material\": \"plate\", \"stamina_cost_increase\": 0.015, \"movement_speed_penalty\": 0.02, \"defense\": {DEF 50 36 54}, \"protected_parts\": { \"calf\": { \"protection\": 0.8, \"impact_mitigation\": 0.42 }, \"knee\": { \"protection\": 0.3, \"impact_mitigation\": 0.2 } }");
        base.put("closed_greaves", "\"material\": \"plate\", \"stamina_cost_increase\": 0.02, \"movement_speed_penalty\": 0.03, \"defense\": {DEF 50 37 56}, \"protected_parts\": { \"calf\": { \"protection\": 1, \"impact_mitigation\": 0.44 }, \"knee\": { \"protection\": 0.3, \"impact_mitigation\": 0.2 } }");
        base.put("splinted_greaves", "\"material\": \"plate\", \"stamina_cost_increase\": 0.015, \"movement_speed_penalty\": 0.02, \"defense\": {DEF 42 31 52}, \"protected_parts\": { \"calf\": { \"protection\": 0.9, \"impact_mitigation\": 0.34 }, \"knee\": { \"protection\": 0.3, \"impact_mitigation\": 0.18 } }");
        base.put("sabatons", "\"material\": \"plate\", \"stamina_cost_increase\": 0.01, \"movement_speed_penalty\": 0.015, \"defense\": {DEF 42 30 54}, \"protected_parts\": { \"foot\": { \"protection\": 1, \"impact_mitigation\": 0.34 } }");
        base.put("plate_sabatons", "\"material\": \"plate\", \"stamina_cost_increase\": 0.015, \"movement_speed_penalty\": 0.025, \"defense\": {DEF 50 36 56}, \"protected_parts\": { \"foot\": { \"protection\": 1, \"impact_mitigation\": 0.42 } }");
        base.put("mail_sabatons", "\"material\": \"mail\", \"stamina_cost_increase\": 0.01, \"movement_speed_penalty\": 0.01, \"defense\": {DEF 32 18 50}, \"protected_parts\": { \"foot\": { \"protection\": 0.95, \"impact_mitigation\": 0.2 } }");
        base.put("plated_shoes", "\"material\": \"plate\", \"stamina_cost_increase\": 0.005, \"movement_speed_penalty\": 0.01, \"defense\": {DEF 36 26 44}, \"protected_parts\": { \"foot\": { \"protection\": 0.7, \"impact_mitigation\": 0.28 } }");
        base.put("gauntlets", "\"material\": \"plate\", \"stamina_cost_increase\": 0.01, \"defense\": {DEF 40 30 45}, \"protected_parts\": { \"hand\": { \"protection\": 1, \"impact_mitigation\": 0.35 }, \"arm\": { \"protection\": 0.3, \"impact_mitigation\": 0.2 } }");
        List<String> armour = new ArrayList<>();
        Pattern def = Pattern.compile("\\{DEF (\\d+) (\\d+) (\\d+)\\}");
        for (MetalCatalog metal : MetalCatalog.values()) {
            if (!which.test(metal)) {
                continue;
            }
            for (MetalCatalog.Part part : metal.parts()) {
                String values = base.get(part.suffix());
                if (values == null) {
                    continue;
                }
                var m = def.matcher(values);
                m.find();
                String defense = String.format(Locale.ROOT, "{ \"thrust\": %.0f, \"strike\": %.0f, \"slash\": %.0f }",
                        Integer.parseInt(m.group(1)) * metal.against("thrust"), Integer.parseInt(m.group(2)) * metal.against("strike"),
                        Integer.parseInt(m.group(3)) * metal.against("slash"));
                armour.add("    \"epos:" + metal.itemId(part) + "\": { " + burdened(m.replaceFirst(Matcher.quoteReplacement(defense)), metal.burden) + " }");
            }
        }
        write(resources.resolve("data/epos/combat/armor/" + shared + ".json"), "{\n  \"items\": {\n" + String.join(",\n", armour) + "\n  }\n}");
        List<String> nails = new ArrayList<>();
        for (MetalCatalog metal : MetalCatalog.values()) {
            if (which.test(metal) && metal.parts().contains(MetalCatalog.NAILS)) {
                nails.add("\"epos:" + metal.id + "_nails\"");
            }
        }
        write(resources.resolve("data/epos/tags/item/nails.json"), "{ \"replace\": false, \"values\": [" + String.join(", ", nails) + "] }");
    }

    private static String burdened(String values, double times) {
        return times == 1 ? values : Pattern.compile("(\"stamina_cost_increase\": )([0-9.]+)").matcher(values)
                .replaceFirst(m -> m.group(1) + String.format(Locale.ROOT, "%.3f", Double.parseDouble(m.group(2)) * times));
    }
}
