package net.picklejar.ignemadferrum.common.catalog.items;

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

/**
 * Writes what the metals give the smith, from {@link MetalCatalog}: the anvil's work (an ingot forged into a pick half,
 * an axe blade, wire; wire cut cold into chains), the tool modules and each metal's qualities as a tool, into the
 * generated data pack; and the list of metals the texture scripts read (src/generated/texgen/metals.json). A data pack
 * may still add or override any of it.
 */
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

    // build time: the metals iaf ships (texgen list too)
    public static void generate(Path resources) throws IOException {
        generate(resources, metal -> !metal.addon, "metals", true);
    }

    // game start: the metals addons bring, into a runtime data pack (own names for the shared files so iaf's stay)
    public static void generateAddons(Path resources) throws IOException {
        generate(resources, metal -> metal.addon, "addon_metals", false);
    }

    private static void generate(Path resources, java.util.function.Predicate<MetalCatalog> which, String shared, boolean texgen)
            throws IOException {
        Path smithing = resources.resolve("data/iaf/smithing");
        List<String> list = new ArrayList<>();
        for (MetalCatalog metal : MetalCatalog.values()) {
            if (!which.test(metal)) {
                continue;
            }
            String plate = "iaf:" + metal.id + "_plate";
            noForging = metal.rustedFrom != null;
            if (metal.tint != null) {
                // a metal of its own making: forged in its heat, melted in a crucible, and, if an alloy, what makes it
                if (metal.kind.forge) {  // a brittle metal is only cast: no working heat
                    write(smithing.resolve("metals/" + metal.id + ".json"), String.format(Locale.ROOT,
                            "{ \"items\": [\"%s\"], \"work\": [%d, %d], \"burns\": %d, \"hardness\": %.2f }",
                            metal.ingot, metal.workLow, metal.workHigh, metal.burns, metal.hardness));
                }
                if (metal.rustedFrom == null) {
                    write(smithing.resolve("melting/" + metal.id + "_ingot.json"), String.format(
                        "{ \"input\": \"%s\", \"units\": 3, \"melts\": %d, \"result\": \"%s\" }", metal.ingot, metal.melts, metal.ingot));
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
                // the ingot hammered flat into a plate, or cut and headed into nails
                anvil(smithing, metal.id + "_ingot_to_plate", metal.ingot, "plate", plate, "1", metal.strikes);
                anvil(smithing, metal.id + "_ingot_to_nails", metal.ingot, "nails", "iaf:" + metal.id + "_nails", "6", Math.max(4, metal.strikes / 2));
                // nails as rivets that hold a blade's tang or a socket on its handle (soft ones hold less)
                write(smithing.resolve("modules/" + metal.id + "_nails.json"), String.format(
                        "{ \"item\": \"iaf:%s_nails\", \"slot\": \"binding\", \"key\": \"rivets_%s\", \"material\": \"%s\", \"holds\": \"tang\", \"durability\": %d }",
                        metal.id, metal.id, metal.id, metal.kind.armour ? 50 : 25));
                // the ingot cut into nuggets (a few lost to the chisel): for re-forging a head, and finer measures in a crucible
                anvil(smithing, metal.id + "_ingot_to_nuggets", metal.ingot, "nuggets", metal.nugget(), "6", Math.max(3, metal.strikes / 3));
                // a hot nugget headed into a nail; wire beaten back into a nugget
                anvil(smithing, metal.id + "_nugget_to_nail", metal.nugget(), "nails", "iaf:" + metal.id + "_nails", "1", 2);
                if (metal.kind.wire) {
                    anvil(smithing, metal.id + "_wire_to_nugget", "iaf:" + metal.id + "_wire", "nugget", metal.nugget(), "1", 2);
                }
                if (metal.ownNugget() && metal.tint != null) {
                    write(smithing.resolve("melting/" + metal.id + "_nugget.json"), String.format(
                            "{ \"input\": \"%s\", \"units\": 1, \"melts\": %d, \"result\": \"%s\" }", metal.nugget(), metal.melts, metal.ingot));
                }
            }
            if (metal.kind.tools) {
                write(smithing.resolve("tool_materials/" + metal.id + ".json"), String.format(Locale.ROOT,
                        "{ \"material\": \"%s\", \"tier\": \"%s\", \"speed\": %.1f, \"durability\": %d, \"damage\": %.1f }",
                        metal.id, metal.tier, metal.speed, metal.durability, metal.damage));
                // blades and heads are forged from a plate
                for (MetalCatalog.Head head : MetalCatalog.HEADS) {
                    String suffix = head.part() == null ? head.kind() + "_half" : head.part().suffix();
                    String item = "iaf:" + metal.id + "_" + suffix;
                    // a land's own make (style) has its own key, look and bonuses
                    String key = head.style().equals("common") ? head.kind() + "_" + metal.id : head.kind() + "_" + head.style() + "_" + metal.id;
                    write(smithing.resolve("modules/" + metal.id + "_" + suffix + ".json"), String.format(
                            "{ \"item\": \"%s\", \"slot\": \"head\", \"kind\": \"%s\", \"material\": \"%s\", \"sides\": %d, \"key\": \"%s\", \"style\": \"%s\"%s }",
                            item, head.kind(), metal.id, head.sides(), key, head.style(), (head.bonus().isEmpty() ? "" : ", " + head.bonus()) + becomes(metal, head.style().equals("common") ? head.kind() : "")));
                    // forged from its plate (or plates), a rod (a long blade) or the ingot (a massive head); a plate welded on as it
                    // is finished where it takes one (taken from the smith's things)
                    String from = switch (head.from()) {
                        case "ingot" -> metal.ingot;
                        case "rod" -> "iaf:" + metal.id + "_rod";
                        default -> plate;
                    };
                    if (head.from().equals("rod") && !metal.kind.armour) {
                        continue;  // no rod of this metal: no long blade
                    }
                    write(smithing.resolve("anvil/" + metal.id + "_" + head.from() + "_to_" + suffix + ".json"), String.format(
                            "{ \"input\": \"%s\", \"input_count\": %d, %s\"form\": \"%s\", \"result\": \"%s\", \"count\": 1, \"strikes\": %d }",
                            from, head.count(), head.with() == null ? "" : "\"with\": \"" + plate + "\", ", suffix, item,
                            Math.round(metal.strikes * head.work())));
                }
            }
            if (metal.kind.armour) {
                // a rod (a metal handle) from the ingot (armour plates are riveted at the bench: plate, leather, nails)
                anvil(smithing, metal.id + "_ingot_to_rod", metal.ingot, "rod", "iaf:" + metal.id + "_rod", "1", Math.max(4, metal.strikes - 2));
                // a cross guard from a rod, and the guard as a module (it lasts the blade's grip a little longer, keeps the hand)
                anvil(smithing, metal.id + "_rod_to_guard", "iaf:" + metal.id + "_rod", "guard", "iaf:" + metal.id + "_guard", "1", Math.max(4, metal.strikes / 2));
                write(smithing.resolve("modules/" + metal.id + "_guard.json"), String.format(
                        "{ \"item\": \"iaf:%s_guard\", \"slot\": \"guard\", \"key\": \"guard_%s\", \"material\": \"%s\", \"durability\": %d, \"damage\": 0.3 }",
                        metal.id, metal.id, metal.id, metal.durability / 8));
                // armour parts shaped from plates: a bowl raised from two (long, careful work), a breast and a back plate
                // dished from two each, a vambrace and a greave bent from one each
                for (String[] shaped : new String[][] {{"helmet_bowl", "2", "3.0"}, {"breastplate", "2", "2.5"}, {"backplate", "2", "2.0"},
                        {"vambrace_tube", "1", "1.5"}, {"greave_shell", "1", "1.5"}, {"gauntlet_plates", "1", "1.4"}}) {
                    write(smithing.resolve("anvil/" + metal.id + "_plate_to_" + shaped[0] + ".json"), String.format(
                            "{ \"input\": \"%s\", \"input_count\": %s, \"form\": \"%s\", \"result\": \"iaf:%s_%s\", \"count\": 1, \"strikes\": %d }",
                            plate, shaped[1], shaped[0], metal.id, shaped[0], Math.round(metal.strikes * Float.parseFloat(shaped[2]))));
                }
                write(smithing.resolve("modules/" + metal.id + "_rod.json"), String.format(
                        "{ \"item\": \"iaf:%s_rod\", \"slot\": \"handle\", \"key\": \"%s_rod\", \"durability\": %d, \"speed\": 0.95, \"damage\": 0.5 }",
                        metal.id, metal.id, metal.durability / 3));
            }
            if (metal.kind.wire && !metal.kind.mail) {
                // soft wire winds round a grip
                write(smithing.resolve("modules/" + metal.id + "_wire.json"), String.format(
                        "{ \"item\": \"iaf:%s_wire\", \"slot\": \"wrap\", \"key\": \"%s_wire\", \"durability\": 15, \"speed\": 1.04 }",
                        metal.id, metal.id));
            }
            if (metal.kind.mail) {
                write(smithing.resolve("anvil/" + metal.id + "_wire_to_chains.json"), String.format(
                        "{ \"input\": \"iaf:%s_wire\", \"result\": \"iaf:%s_chains\", \"count\": [3, 4], \"strikes\": %d, \"cold\": true }",
                        metal.id, metal.id, Math.max(4, metal.strikes / 2)));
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
        // what each metal's mail and plate protect: iron's, scaled by the metal (bronze a little less, steel more)
        Map<String, String> base = new LinkedHashMap<>();
        base.put("mail_coif", "\"stamina_cost_increase\": 0.01, \"defense\": {DEF 27 12 43}, \"protected_parts\": { \"neck\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"side_head\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"crown\": { \"protection\": 0.8, \"impact_mitigation\": 0.12 } }");
        base.put("mail_hauberk", "\"stamina_cost_increase\": 0.04, \"movement_speed_penalty\": 0.02, \"defense\": {DEF 28 15 50}, \"protected_parts\": { \"chest\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"abdomen\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"shoulder\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"arm\": { \"protection\": 0.8, \"impact_mitigation\": 0.12 }, \"thigh\": { \"protection\": 0.4, \"impact_mitigation\": 0.08 } }");
        base.put("mail_chausses", "\"stamina_cost_increase\": 0.02, \"movement_speed_penalty\": 0.02, \"defense\": {DEF 27 12 45}, \"protected_parts\": { \"thigh\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"knee\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"calf\": { \"protection\": 0.95, \"impact_mitigation\": 0.16 }, \"foot\": { \"protection\": 0.6, \"impact_mitigation\": 0.08 } }");
        base.put("helmet", "\"stamina_cost_increase\": 0.02, \"defense\": {DEF 50 36 54}, \"protected_parts\": { \"crown\": { \"protection\": 1, \"impact_mitigation\": 0.45 }, \"side_head\": { \"protection\": 1, \"impact_mitigation\": 0.42 }, \"face\": { \"protection\": 0.3, \"impact_mitigation\": 0.16 } }");
        base.put("cuirass", "\"stamina_cost_increase\": 0.05, \"attack_speed_penalty\": 0.02, \"movement_speed_penalty\": 0.03, \"defense\": {DEF 54 40 58}, \"protected_parts\": { \"chest\": { \"protection\": 1, \"impact_mitigation\": 0.5 }, \"abdomen\": { \"protection\": 1, \"impact_mitigation\": 0.42 } }");
        base.put("vambraces", "\"stamina_cost_increase\": 0.01, \"defense\": {DEF 45 34 52}, \"protected_parts\": { \"arm\": { \"protection\": 1, \"impact_mitigation\": 0.42 }, \"hand\": { \"protection\": 0.3, \"impact_mitigation\": 0.16 }, \"shoulder\": { \"protection\": 0.8, \"impact_mitigation\": 0.36 } }");
        base.put("greaves", "\"stamina_cost_increase\": 0.02, \"movement_speed_penalty\": 0.03, \"defense\": {DEF 50 36 54}, \"protected_parts\": { \"knee\": { \"protection\": 1, \"impact_mitigation\": 0.45 }, \"calf\": { \"protection\": 1, \"impact_mitigation\": 0.42 }, \"thigh\": { \"protection\": 0.5, \"impact_mitigation\": 0.33 } }");
        base.put("gauntlets", "\"stamina_cost_increase\": 0.01, \"defense\": {DEF 40 30 45}, \"protected_parts\": { \"hand\": { \"protection\": 1, \"impact_mitigation\": 0.35 }, \"arm\": { \"protection\": 0.3, \"impact_mitigation\": 0.2 } }");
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
                        Integer.parseInt(m.group(1)) * metal.mail, Integer.parseInt(m.group(2)) * metal.mail, Integer.parseInt(m.group(3)) * metal.mail);
                armour.add("    \"iaf:" + metal.itemId(part) + "\": { " + m.replaceFirst(Matcher.quoteReplacement(defense)) + " }");
            }
        }
        write(resources.resolve("data/iaf/combat/armor/" + shared + ".json"), "{\n  \"items\": {\n" + String.join(",\n", armour) + "\n  }\n}");
        // every metal's nails, as one tag (armour plates are riveted with any of them)
        List<String> nails = new ArrayList<>();
        for (MetalCatalog metal : MetalCatalog.values()) {
            if (which.test(metal) && metal.parts().contains(MetalCatalog.NAILS)) {
                nails.add("\"iaf:" + metal.id + "_nails\"");
            }
        }
        write(resources.resolve("data/iaf/tags/item/nails.json"), "{ \"replace\": false, \"values\": [" + String.join(", ", nails) + "] }");
    }
}
