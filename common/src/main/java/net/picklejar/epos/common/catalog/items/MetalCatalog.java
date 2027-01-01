package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.ItemEntry;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MetalCatalog {
    private static List<MetalCatalog> all;

    public static synchronized MetalCatalog[] values() {
        if (all == null) {
            all = load();
        }
        return all.toArray(new MetalCatalog[0]);
    }

    private static List<MetalCatalog> load() {
        List<MetalCatalog> metals = new ArrayList<>();
        java.util.Set<String> ids = new java.util.HashSet<>();
        URL own = MetalCatalog.class.getResource("/epos_metals/index.json");
        if (own == null) {
            throw new IllegalStateException("missing epos_metals/index.json");
        }
        readIndex(own, false, metals, ids);
        try {
            var found = MetalCatalog.class.getClassLoader().getResources("epos_metals/index.json");
            while (found.hasMoreElements()) {
                URL index = found.nextElement();
                if (!index.toString().equals(own.toString())) {
                    readIndex(index, true, metals, ids);
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("can't look for addon metals", e);
        }
        return List.copyOf(metals);
    }

    private static void readIndex(URL index, boolean addon, List<MetalCatalog> metals, java.util.Set<String> ids) {
        for (JsonElement id : read(index).getAsJsonArray()) {
            String name = id.getAsString();
            if (!ids.add(name)) {
                System.err.println("[epos] metal " + name + " from " + index + " is already defined, skipped");
                continue;
            }
            try {
                metals.add(fromJson(name, read(new URL(index, name + ".json")).getAsJsonObject(), addon));
            } catch (java.net.MalformedURLException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static JsonElement read(URL url) {
        try (InputStream in = url.openStream()) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("can't read " + url, e);
        }
    }

    static MetalCatalog fromJson(String id, JsonObject json, boolean addon) {
        Kind kind = Kind.valueOf(json.get("kind").getAsString().toUpperCase(Locale.ROOT));
        JsonObject names = json.getAsJsonObject("names");
        if (names == null || !names.has("en_us")) {
            throw new IllegalStateException("metal " + id + " has no English name: names.en_us is required");
        }
        JsonArray uk = names.has("uk_ua") ? names.getAsJsonArray("uk_ua") : new JsonArray();
        String[] ukrainian = new String[uk.size()];
        for (int i = 0; i < ukrainian.length; i++) {
            ukrainian[i] = uk.get(i).getAsString();
        }
        JsonObject tool = json.getAsJsonObject("tool");
        JsonObject heat = json.has("heat") ? json.getAsJsonObject("heat") : new JsonObject();
        String alloy = null;
        if (json.has("alloy")) {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, JsonElement> part : json.getAsJsonObject("alloy").entrySet()) {
                JsonArray share = part.getValue().getAsJsonArray();
                parts.add(part.getKey() + ":" + share.get(0).getAsFloat() + "-" + share.get(1).getAsFloat());
            }
            alloy = String.join(",", parts);
        }
        JsonArray work = heat.has("work") ? heat.getAsJsonArray("work") : null;
        MetalCatalog metal = new MetalCatalog(id, kind,
                json.has("ingot") ? json.get("ingot").getAsString() : "epos:" + id + "_ingot",
                json.has("ingot_texture") ? json.get("ingot_texture").getAsString() : "epos:item/" + id + "_ingot",
                names.get("en_us").getAsString(), ukrainian, tool.get("tier").getAsString(), tool.get("speed").getAsFloat(),
                tool.get("durability").getAsInt(), tool.get("damage").getAsFloat(), json.get("blows").getAsInt(),
                json.get("mail").getAsFloat(), json.has("color") ? json.get("color").getAsString() : null, alloy,
                heat.has("melts") ? heat.get("melts").getAsInt() : 0, work == null ? 0 : work.get(0).getAsInt(),
                work == null ? 0 : work.get(1).getAsInt(), heat.has("burns") ? heat.get("burns").getAsInt() : 0,
                heat.has("hardness") ? heat.get("hardness").getAsFloat() : 0, addon,
                json.has("rusted_from") ? json.get("rusted_from").getAsString() : null);
        if (json.has("density")) {
            metal.density = json.get("density").getAsDouble();
        }
        if (tool.has("becomes")) {
            metal.becomes = tool.getAsJsonObject("becomes");
        }
        return metal;
    }

    public enum Kind {
        SOFT(true, false, true, false, false),
        HARD(true, true, true, true, true),
        BRITTLE(false, false, false, false, false);

        public final boolean forge;
        public final boolean tools;
        public final boolean wire;
        public final boolean mail;
        public final boolean armour;

        Kind(boolean forge, boolean tools, boolean wire, boolean mail, boolean armour) {
            this.forge = forge;
            this.tools = tools;
            this.wire = wire;
            this.mail = mail;
            this.armour = armour;
        }
    }

    public final String id;
    public final Kind kind;
    public final String ingot;
    public final String ingotTexture;
    public final String english;
    public final String[] ukrainian;
    public final String tier;
    public final float speed;
    public final int durability;
    public final float damage;
    public final int strikes;
    public final float mail;

    public final String tint;
    public final String alloy;
    public final int melts;
    public final int workLow;
    public final int workHigh;
    public final int burns;
    public final float hardness;
    public final boolean addon;
    public final String rustedFrom;
    public double density = 7.8;
    public JsonObject becomes = new JsonObject();

    private MetalCatalog(String id, Kind kind, String ingot, String ingotTexture, String english, String[] ukrainian, String tier,
            float speed, int durability, float damage, int strikes, float mail, String tint, String alloy, int melts, int workLow,
            int workHigh, int burns, float hardness, boolean addon, String rustedFrom) {
        this.addon = addon;
        this.rustedFrom = rustedFrom;
        this.id = id;
        this.kind = kind;
        this.ingot = ingot;
        this.ingotTexture = ingotTexture;
        this.english = english;
        this.ukrainian = ukrainian;
        this.tier = tier;
        this.speed = speed;
        this.durability = durability;
        this.damage = damage;
        this.strikes = strikes;
        this.mail = mail;
        this.tint = tint;
        this.alloy = alloy;
        this.melts = melts;
        this.workLow = workLow;
        this.workHigh = workHigh;
        this.burns = burns;
        this.hardness = hardness;
    }

    public static MetalCatalog byId(String id) {
        for (MetalCatalog metal : values()) {
            if (metal.id.equals(id)) {
                return metal;
            }
        }
        return null;
    }

    public record Part(String suffix, String english, String ukrainian, int gender, boolean single, GearSpec gear, int wear) {
        Part(String suffix, String english, String ukrainian, int gender, boolean single) {
            this(suffix, english, ukrainian, gender, single, null, 0);
        }
    }

    public static final Part INGOT = new Part("ingot", "Ingot", "злиток", 0, false);
    public static final Part NUGGET = new Part("nugget", "Nugget", "самородок", 0, false);
    public static final Part PLATE = new Part("plate", "Plate", "пластина", 1, false);
    public static final Part ARMOR_PLATE = new Part("armor_plate", "Armor Plate", "бронеплита", 1, false);
    public static final Part MOREMIAN_ARMOR_PLATE = new Part("moremian_armor_plate", "Moremian Armor Plate", "моремська бронеплита", 1, false);
    public static final Part NAILS = new Part("nails", "Nails", "цвяхи", 3, false);
    public static final Part ROD = new Part("rod", "Rod", "жезл", 0, false);
    public static final Part GUARD = new Part("guard", "Guard", "гарда", 1, false);
    public static final Part CURVED_GUARD = new Part("curved_guard", "Curved Guard", "вигнута гарда", 1, false);
    public static final Part ORNATE_GUARD = new Part("ornate_guard", "Ornate Guard", "оздоблена гарда", 1, false);
    public static final Part POMMEL = new Part("pommel", "Pommel", "навершя", 2, false);
    public static final Part DISC_POMMEL = new Part("disc_pommel", "Disc Pommel", "дискове навершя", 2, false);
    public static final Part PICK_HALF = new Part("pick_half", "Pick Head", "головка кайла", 1, false);
    public static final Part AXE_HALF = new Part("axe_half", "Axe Head", "головка сокири", 1, false);
    public static final Part HATCHET_BLADE = new Part("hatchet_blade", "Hatchet Blade", "лезо топірця", 2, false);
    public static final Part BROAD_AXE_BLADE = new Part("broad_axe_blade", "Broad Axe Blade", "широке лезо сокири", 2, false);
    public static final Part HAMMER_HEAD = new Part("hammer_head", "Hammer Head", "головка молота", 1, false);
    public static final Part SHOVEL_HEAD = new Part("shovel_head", "Shovel Blade", "полотно лопати", 2, false);
    public static final Part WAR_HAMMER_HEAD = new Part("war_hammer_head", "War Hammer Head", "головка бойового молота", 1, false);
    public static final Part HOE_HEAD = new Part("hoe_head", "Hoe Head", "головка мотики", 1, false);
    public static final Part HUNTING_SWORD_BLADE = new Part("hunting_sword_blade", "Hunting Sword Blade", "лезо мисливського меча", 2, false);
    public static final Part SHORT_SWORD_BLADE = new Part("short_sword_blade", "Short Sword Blade", "лезо короткого меча", 2, false);
    public static final Part LONG_SWORD_BLADE = new Part("long_sword_blade", "Long Sword Blade", "лезо довгого меча", 2, false);
    public static final Part SPEAR_HEAD = new Part("spear_head", "Spear Head", "вістря списа", 2, false);
    public static final Part DAGGER_BLADE = new Part("dagger_blade", "Dagger Blade", "лезо кинджала", 2, false);
    public static final Part CUDGEL_HEAD = new Part("cudgel_head", "Cudgel Cap", "оголів'я кийка", 2, false);
    public static final Part MACE_HEAD = new Part("mace_head", "Mace Head", "оголів'я булави", 2, false);

    public record Head(String kind, Part part, String from, int count, String with, float work, int sides, boolean weapon,
            String style, int skill, String bonus) {
        Head(String kind, Part part, String from, int count, String with, float work, int sides, boolean weapon) {
            this(kind, part, from, count, with, work, sides, weapon, "common", 0, "");
        }
    }

    public static final Part MOREMIAN_TESAK_BLADE = new Part("moremian_tesak_blade", "Moremian Tesak Blade", "лезо моремського тесака", 2, false);
    public static final Part MOREMIAN_LONG_SWORD_BLADE = new Part("moremian_long_sword_blade", "Moremian Long Sword Blade",
            "лезо моремського довгого меча", 2, false);
    public static final Part MOREMIAN_SPEAR_HEAD = new Part("moremian_spear_head", "Moremian Spear Head", "моремське вістря списа", 2, false);
    public static final Part TERNUS_SABRE_BLADE = new Part("ternus_sabre_blade", "Ternus Sabre Blade", "лезо тернуської шаблі", 2, false);

    public static final List<Head> HEADS = List.of(
            new Head("pick", null, "plate", 1, null, 1.0F, 1, false),
            new Head("axe", null, "plate", 1, null, 1.0F, 1, false),
            new Head("hatchet", HATCHET_BLADE, "plate", 1, null, 0.8F, 1, false),
            new Head("broad_axe", BROAD_AXE_BLADE, "ingot", 3, null, 1.8F, 2, false),
            new Head("hammer", HAMMER_HEAD, "ingot", 3, null, 1.6F, 2, false),
            new Head("shovel", SHOVEL_HEAD, "plate", 1, null, 0.8F, 1, false),
            new Head("war_hammer", WAR_HAMMER_HEAD, "ingot", 2, null, 1.8F, 2, true),
            new Head("hoe", HOE_HEAD, "plate", 1, null, 0.7F, 1, false),
            new Head("hunting_sword", HUNTING_SWORD_BLADE, "plate", 2, null, 1.3F, 2, true),
            new Head("short_sword", SHORT_SWORD_BLADE, "plate", 2, null, 1.6F, 2, true),
            new Head("long_sword", LONG_SWORD_BLADE, "rod", 3, null, 2.4F, 2, true),
            new Head("spear", SPEAR_HEAD, "plate", 1, null, 1.1F, 2, true),
            new Head("dagger", DAGGER_BLADE, "plate", 1, null, 0.8F, 2, true),
            new Head("cudgel", CUDGEL_HEAD, "plate", 1, null, 0.6F, 2, true),
            new Head("mace", MACE_HEAD, "ingot", 2, null, 1.8F, 2, true),
            new Head("hunting_sword", MOREMIAN_TESAK_BLADE, "plate", 2, null, 1.8F, 2, true, "moremia", 6, "\"damage\": 1.5, \"speed\": 0.95"),
            new Head("long_sword", MOREMIAN_LONG_SWORD_BLADE, "rod", 3, null, 3.0F, 2, true, "moremia", 6, "\"damage\": 0.5, \"durability\": 60"),
            new Head("spear", MOREMIAN_SPEAR_HEAD, "plate", 1, null, 1.5F, 2, true, "moremia", 6, "\"damage\": 0.5, \"durability\": 40"),
            new Head("short_sword", TERNUS_SABRE_BLADE, "plate", 2, null, 1.9F, 2, true, "ternus", 6, "\"damage\": 0.5, \"speed\": 1.08"));
    public static final Part WIRE = new Part("wire", "Wire", "дріт", 0, false);
    public static final Part CHAINS = new Part("chains", "Chains", "ланцюги", 3, false);
    public static final Part MAIL_SHEET = new Part("mail_sheet", "Mail Sheet", "кольчужне полотно", 2, true);
    public static final Part MAIL_COIF = new Part("mail_coif", "Mail Coif", "кольчужний каптур", 0, true, new GearSpec("coif", 1, 2.5), 260);
    public static final Part MAIL_HAUBERK = new Part("mail_hauberk", "Mail Hauberk", "кольчуга", 1, true, new GearSpec("chainmail", 1, 9.0), 260);
    public static final Part MAIL_CHAUSSES = new Part("mail_chausses", "Mail Chausses", "кольчужні шосси", 3, true, new GearSpec("chausses", 1, 4.5), 260);
    public static final Part HELMET = new Part("helmet", "Helmet", "шолом", 0, true, new GearSpec("helmet", 0, 2.2), 420);
    public static final Part CUIRASS = new Part("cuirass", "Cuirass", "кіраса", 1, true, new GearSpec("cuirass", 0, 8.0), 420);
    public static final Part VAMBRACES = new Part("vambraces", "Vambraces", "наручі", 3, true, new GearSpec("vambrace", 0, 1.6), 420);
    public static final Part GREAVES = new Part("greaves", "Greaves", "наголінники", 3, true, new GearSpec("greaves", 0, 2.5), 420);
    public static final List<Part> MAIL_PIECES = List.of(MAIL_COIF, MAIL_HAUBERK, MAIL_CHAUSSES);
    public static final Part GAUNTLETS = new Part("gauntlets", "Gauntlets", "латні рукавиці", 3, true, new GearSpec("gloves", 0, 1.0), 380);
    public static final List<Part> PLATE_PIECES = List.of(HELMET, CUIRASS, VAMBRACES, GREAVES, GAUNTLETS);
    public static final Part HELMET_BOWL = new Part("helmet_bowl", "Helmet Bowl", "чаша шолома", 1, false);
    public static final Part BREASTPLATE = new Part("breastplate", "Breastplate", "нагрудник", 0, false);
    public static final Part BACKPLATE = new Part("backplate", "Backplate", "наспинник", 0, false);
    public static final Part VAMBRACE_TUBE = new Part("vambrace_tube", "Vambrace Tube", "гнута пластина наруча", 1, false);
    public static final Part GREAVE_SHELL = new Part("greave_shell", "Greave Shell", "гнута пластина наголінника", 1, false);
    public static final Part GAUNTLET_PLATES = new Part("gauntlet_plates", "Gauntlet Plates", "пластини рукавиць", 3, false);
    public static final List<Part> SHAPED = List.of(HELMET_BOWL, BREASTPLATE, BACKPLATE, VAMBRACE_TUBE, GREAVE_SHELL, GAUNTLET_PLATES);

    public List<Part> parts() {
        List<Part> parts = new ArrayList<>();
        if (tint != null) {
            parts.add(INGOT);
        }
        if (ownNugget()) {
            parts.add(NUGGET);
        }
        if (kind.forge) {
            parts.add(PLATE);
            parts.add(NAILS);
        }
        if (kind.armour) {
            parts.add(ARMOR_PLATE);
            parts.add(MOREMIAN_ARMOR_PLATE);
            parts.add(ROD);
            parts.add(GUARD);
            parts.add(CURVED_GUARD);
            parts.add(ORNATE_GUARD);
            parts.add(POMMEL);
            parts.add(DISC_POMMEL);
            parts.addAll(SHAPED);
            parts.addAll(PLATE_PIECES);
        }
        if (kind.tools) {
            parts.add(PICK_HALF);
            parts.add(AXE_HALF);
            for (Head head : HEADS) {
                if (head.part() != null) {
                    parts.add(head.part());
                }
            }
        }
        if (kind.wire) {
            if (!kind.armour) {
                parts.add(ROD);
            }
            parts.add(WIRE);
        }
        if (kind.mail) {
            parts.add(CHAINS);
            parts.add(MAIL_SHEET);
            parts.addAll(MAIL_PIECES);
        }
        return parts;
    }

    public String nugget() {
        if (rustedFrom != null) {
            return byId(rustedFrom).nugget();
        }
        return switch (id) {
            case "iron", "copper", "gold" -> "minecraft:" + id + "_nugget";
            case "tin", "silver" -> "epos:" + id + "_nugget";
            default -> "epos:" + id + "_nugget";
        };
    }

    public boolean ownNugget() {
        return kind.forge && rustedFrom == null && nugget().equals("epos:" + id + "_nugget") && !id.equals("tin") && !id.equals("silver");
    }

    public static MetalCatalog ofItem(String item) {
        if (!item.startsWith("epos:")) {
            return null;
        }
        String path = item.substring(item.indexOf(':') + 1);
        MetalCatalog found = null;
        for (MetalCatalog metal : values()) {
            if (path.startsWith(metal.id + "_") && (found == null || metal.id.length() > found.id.length())) {
                found = metal;
            }
        }
        return found;
    }

    public String itemId(Part part) {
        return id + "_" + part.suffix();
    }

    public String englishName(Part part) {
        return english + " " + part.english();
    }

    public String ukrainianName(Part part) {
        if (ukrainian.length == 0) {
            return englishName(part);
        }
        return ukrainian.length == 1
                ? Character.toUpperCase(part.ukrainian().charAt(0)) + part.ukrainian().substring(1) + " " + ukrainian[0]
                : ukrainian[part.gender()] + " " + part.ukrainian();
    }

    public static List<String> wires() {
        return java.util.Arrays.stream(values()).filter(metal -> metal.kind.wire).map(metal -> "epos:" + metal.itemId(WIRE)).toList();
    }

    public static ItemDefinition[] definitions() {
        List<ItemDefinition> definitions = new ArrayList<>();
        for (MetalCatalog metal : values()) {
            for (Part part : metal.parts()) {
                String id = metal.itemId(part);
                String ukrainian = metal.ukrainianName(part);
                String english = metal.englishName(part);
                if (part.gear() != null) {
                    int wear = Math.round(part.wear() * metal.mail);
                    definitions.add(() -> GearItems.entry(id, part.gear(), wear, false, null, english, ukrainian));
                    continue;
                }
                boolean material = part != PICK_HALF && part != AXE_HALF && HEADS.stream().noneMatch(h -> h.part() == part)
                        && part != MAIL_SHEET && !SHAPED.contains(part);
                definitions.add(() -> {
                    ItemEntry.Builder builder = ItemEntry.builder(id)
                            .kind(part.suffix())
                            .name("en_us", english)
                            .name("uk_ua", ukrainian);
                    if (part == INGOT || part == NUGGET) {
                        builder = builder.tag("c:" + part.suffix() + "s");
                    }
                    if (part.single()) {
                        builder = builder.stack(1);
                    }
                    return builder.build();
                });
            }
        }
        return definitions.toArray(ItemDefinition[]::new);
    }
}
