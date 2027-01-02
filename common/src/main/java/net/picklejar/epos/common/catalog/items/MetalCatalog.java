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
        if (json.has("knowledge")) {
            metal.knowledge = json.get("knowledge").getAsString();
        }
        if (json.has("against")) {
            metal.against = json.getAsJsonObject("against");
        }
        metal.lasts = json.has("lasts") ? json.get("lasts").getAsDouble() : metal.mail;
        metal.burden = json.has("burden") ? json.get("burden").getAsDouble() : 1;
        if (tool.has("becomes")) {
            metal.becomes = tool.getAsJsonObject("becomes");
        }
        return metal;
    }

    public enum Kind {
        SOFT(true, false, true, false, false),
        HARD(true, true, true, true, true),
        ARMOUR(true, false, true, true, true),
        BRITTLE(false, false, false, false, false);

        public final boolean forge;
        public final boolean tools;
        public final boolean wire;
        public final boolean mail;
        public final boolean armour;
        public final boolean nails;

        Kind(boolean forge, boolean tools, boolean wire, boolean mail, boolean armour) {
            this.forge = forge;
            this.tools = tools;
            this.wire = wire;
            this.mail = mail;
            this.armour = armour;
            this.nails = forge && (tools || !armour);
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
    public String knowledge = "";
    private JsonObject against = new JsonObject();
    public double lasts;
    public double burden = 1;

    public double against(String blow) {
        return mail * (against.has(blow) ? against.get(blow).getAsDouble() : 1);
    }

    public double heft() {
        return density / 7.85;
    }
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
    public static final Part KAMERLAN_LONG_SWORD_BLADE = new Part("kamerlan_long_sword_blade", "Kamerlan Long Sword Blade",
            "лезо камерланського довгого меча", 2, false);
    public static final Part OTTORLAN_SPEAR_HEAD = new Part("ottorlan_spear_head", "Ottorlan Spear Head", "отторланське вістря списа", 2, false);
    public static final Part TERNUS_SABRE_BLADE = new Part("ternus_sabre_blade", "Ternus Sabre Blade", "лезо тернуської шаблі", 2, false);

    public static final Part ROVENOLTH_BROAD_AXE_BLADE = new Part("rovenolth_broad_axe_blade", "Rovenolth Battle Axe Blade",
            "лезо ровенолтської бойової сокири", 2, false);
    public static final Part ROVENOLTH_HALBERD_HEAD = new Part("rovenolth_halberd_head", "Rovenolth Halberd Head",
            "лезо ровенолтської алебарди", 2, false);
    public static final Part DAREOLANT_GREAT_SWORD_BLADE = new Part("dareolant_great_sword_blade", "Dareolant Zweihander Blade",
            "лезо дареолантського цвайгендера", 2, false);

    public static final Part CROSSBOW_PROD = new Part("crossbow_prod", "Crossbow Prod", "плечі арбалета", 3, false);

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
            new Head("long_sword", KAMERLAN_LONG_SWORD_BLADE, "rod", 3, null, 3.0F, 2, true, "kamerlan", 6, "\"damage\": 0.5, \"durability\": 60"),
            new Head("spear", OTTORLAN_SPEAR_HEAD, "plate", 1, null, 1.5F, 2, true, "ottorlan", 6, "\"damage\": 0.5, \"durability\": 40"),
            new Head("short_sword", TERNUS_SABRE_BLADE, "plate", 2, null, 1.9F, 2, true, "ternus", 6, "\"damage\": 0.5, \"speed\": 1.08"),
            new Head("great_sword", DAREOLANT_GREAT_SWORD_BLADE, "rod", 5, null, 3.6F, 2, true, "dareolant", 6, ""),
            new Head("broad_axe", ROVENOLTH_BROAD_AXE_BLADE, "ingot", 4, null, 2.4F, 1, true, "rovenolth", 6, "\"damage\": 1.5, \"durability\": 40"),
            new Head("halberd", ROVENOLTH_HALBERD_HEAD, "ingot", 3, null, 3.0F, 1, true, "rovenolth", 6, ""),
            new Head("crossbow", CROSSBOW_PROD, "rod", 2, null, 2.0F, 1, true));
    public static final Part CROSSBOW_TRIGGER = new Part("crossbow_trigger", "Crossbow Trigger", "спуск арбалета", 0, false);
    public static final Part BOW_TIPS = new Part("bow_tips", "Bow Tips", "кінчики лука", 3, false);
    public static final Part CROSSBOW_LEVER = new Part("crossbow_lever", "Crossbow Lever", "довгий спуск арбалета", 0, false);
    public static final Part CROSSBOW_STIRRUP = new Part("crossbow_stirrup", "Crossbow Stirrup", "стремено арбалета", 2, false);
    public static final Part WIRE = new Part("wire", "Wire", "дріт", 0, false);
    public static final Part CHAINS = new Part("chains", "Chains", "ланцюги", 3, false);
    public static final Part MAIL_SHEET = new Part("mail_sheet", "Mail Sheet", "кольчужне полотно", 2, true);
    public static final Part MAIL_COIF = new Part("mail_coif", "Mail Coif", "кольчужний каптур", 0, true, new GearSpec("coif", 1, 2.5), 260);
    public static final Part MAIL_HAUBERK = new Part("mail_hauberk", "Mail Hauberk", "кольчуга", 1, true, new GearSpec("chainmail", 1, 9.0), 260);
    public static final Part MAIL_CHAUSSES = new Part("mail_chausses", "Mail Chausses", "кольчужні шосси", 3, true, new GearSpec("chausses", 1, 4.5), 260);
    public static final Part HELMET = new Part("helmet", "Helmet", "шолом", 0, true, new GearSpec("helmet", 0, 2.2), 420);
    public static final Part SALLET = new Part("sallet", "Sallet", "салад", 0, true, new GearSpec("helmet", 0, 2.4), 420);
    public static final Part KETTLE_HAT = new Part("kettle_hat", "Kettle Hat", "капалін", 0, true, new GearSpec("helmet", 0, 2.0), 420);
    public static final Part SHISHAK = new Part("shishak", "Shishak", "шишак", 0, true, new GearSpec("helmet", 0, 2.0), 420);
    public static final Part BARBUTE = new Part("barbute", "Barbute", "барбют", 0, true, new GearSpec("helmet", 0, 2.7), 420);
    public static final Part GREAT_HELM = new Part("great_helm", "Great Helm", "глухий шолом", 0, true, new GearSpec("helmet", 0, 3.3), 420);
    public static final Part BASCINET = new Part("bascinet", "Bascinet", "бацинет", 0, true, new GearSpec("helmet", 0, 3.0), 420);
    public static final List<Part> HELMETS = List.of(HELMET, SALLET, KETTLE_HAT, SHISHAK, BARBUTE, GREAT_HELM, BASCINET);
    public static final Part CUIRASS = chest("cuirass", "Cuirass", "кіраса", 1, 4.0);
    public static final Part PEASCOD_CUIRASS = chest("peascod_cuirass", "Peascod Cuirass", "гусячі груди", 3, 8.5);
    public static final Part BANDED_CUIRASS = chest("banded_cuirass", "Banded Cuirass", "кіраса зі смуг", 1, 7.5);
    public static final Part BRIGANDINE = chest("brigandine", "Brigandine", "бригантина", 1, 6.0);
    public static final Part COAT_OF_PLATES = chest("coat_of_plates", "Coat of Plates", "панцир із пластин", 0, 6.5);
    public static final Part LAMELLAR = chest("lamellar", "Lamellar", "ламеляр", 0, 6.5);
    public static final Part SCALE_ARMOR = chest("scale_armor", "Scale Armor", "панцир із луски", 0, 7.0);
    public static final Part BEKHTERETS = chest("bekhterets", "Bekhterets", "бехтерець", 0, 6.0);
    public static final Part MIRROR_ARMOR = chest("mirror_armor", "Mirror Armor", "дзеркало", 2, 3.5);
    public static final List<Part> CHESTS = List.of(CUIRASS, PEASCOD_CUIRASS, BANDED_CUIRASS, BRIGANDINE, COAT_OF_PLATES, LAMELLAR, SCALE_ARMOR, BEKHTERETS, MIRROR_ARMOR);
    public static final Part VAMBRACES = new Part("vambraces", "Vambraces", "наручі", 3, true, new GearSpec("vambrace", 0, 1.6), 420);
    public static final Part SPLINTED_VAMBRACES = new Part("splinted_vambraces", "Splinted Vambraces", "наручі з шин", 3, true, new GearSpec("vambrace", 0, 1.3), 420);
    public static final Part BAZUBANDS = new Part("bazubands", "Bazubands", "базубанди", 3, true, new GearSpec("vambrace", 0, 1.5), 420);
    public static final List<Part> ARMS = List.of(VAMBRACES, SPLINTED_VAMBRACES, BAZUBANDS);
    public static final Part GREAVES = new Part("greaves", "Greaves", "наголінники", 3, true, new GearSpec("greaves", 0, 1.9), 420);
    public static final Part CLOSED_GREAVES = new Part("closed_greaves", "Closed Greaves", "закриті наголінники", 3, true, new GearSpec("greaves", 0, 2.7), 420);
    public static final Part SPLINTED_GREAVES = new Part("splinted_greaves", "Splinted Greaves", "наголінники з шин", 3, true, new GearSpec("greaves", 0, 1.9), 420);
    public static final List<Part> LEGS = List.of(GREAVES, CLOSED_GREAVES, SPLINTED_GREAVES);
    public static final Part SABATONS = new Part("sabatons", "Sabatons", "латне взуття зі смуг", 2, true, new GearSpec("boots", 0, 1.5), 420);
    public static final Part PLATE_SABATONS = new Part("plate_sabatons", "Plate Sabatons", "суцільне латне взуття", 2, true, new GearSpec("boots", 0, 1.9), 420);
    public static final Part MAIL_SABATONS = new Part("mail_sabatons", "Mail Sabatons", "кольчужне взуття з носаком", 2, true, new GearSpec("boots", 0, 1.3), 420);
    public static final Part PLATED_SHOES = new Part("plated_shoes", "Plated Shoes", "черевики з накладками", 3, true, new GearSpec("boots", 0, 1.1), 420);
    public static final List<Part> FEET = List.of(SABATONS, PLATE_SABATONS, MAIL_SABATONS, PLATED_SHOES);
    public static final List<Part> LIMBS = all(all(ARMS, LEGS.toArray(new Part[0])), FEET.toArray(new Part[0]));
    public static final List<Part> MAIL_PIECES = List.of(MAIL_COIF, MAIL_HAUBERK, MAIL_CHAUSSES);
    public static final Part GAUNTLETS = new Part("gauntlets", "Gauntlets", "латні рукавиці", 3, true, new GearSpec("gloves", 0, 1.0), 380);
    public static final List<Part> PLATE_PIECES = all(all(HELMETS, CHESTS.toArray(new Part[0])), all(LIMBS, GAUNTLETS).toArray(new Part[0]));
    public static final Part HELMET_BOWL = new Part("helmet_bowl", "Helmet Bowl", "чаша шолома", 1, false);
    public static final Part SALLET_BOWL = new Part("sallet_bowl", "Sallet Bowl", "чаша салада", 1, false);
    public static final Part KETTLE_HAT_BOWL = new Part("kettle_hat_bowl", "Kettle Hat Bowl", "чаша капаліна", 1, false);
    public static final Part SHISHAK_BOWL = new Part("shishak_bowl", "Shishak Bowl", "чаша шишака", 1, false);
    public static final Part BARBUTE_BOWL = new Part("barbute_bowl", "Barbute Bowl", "чаша барбюта", 1, false);
    public static final Part GREAT_HELM_BOWL = new Part("great_helm_bowl", "Great Helm Bowl", "чаша глухого шолома", 1, false);
    public static final Part BASCINET_BOWL = new Part("bascinet_bowl", "Bascinet Bowl", "чаша бацинета", 1, false);
    public static final List<Part> BOWLS = List.of(HELMET_BOWL, SALLET_BOWL, KETTLE_HAT_BOWL, SHISHAK_BOWL, BARBUTE_BOWL, GREAT_HELM_BOWL, BASCINET_BOWL);
    public static final Part BREASTPLATE = new Part("breastplate", "Breastplate Blank", "заготовка нагрудника", 1, false);
    public static final Part PEASCOD_PLATE = new Part("peascod_plate", "Peascod Blank", "заготовка гусячих грудей", 1, false);
    public static final Part MIRROR_PLATE = new Part("mirror_plate", "Mirror Plate", "дзеркальна пластина", 1, false);
    public static final Part LAMES = new Part("lames", "Small Plates", "дрібні пластинки", 3, false);
    public static final Part BACKPLATE = new Part("backplate", "Backplate", "наспинник", 0, false);
    public static final Part VAMBRACE_TUBE = new Part("vambrace_tube", "Vambrace Tube", "гнута пластина наруча", 1, false);
    public static final Part GREAVE_SHELL = new Part("greave_shell", "Greave Shell", "гнута пластина наголінника", 1, false);
    public static final Part SABATON_SHELL = new Part("sabaton_shell", "Sabaton Shell", "гнута пластина взуття", 1, false);
    public static final Part GAUNTLET_PLATES = new Part("gauntlet_plates", "Gauntlet Plates", "пластини рукавиць", 3, false);
    public static final List<Part> SHAPED = all(BOWLS, BREASTPLATE, PEASCOD_PLATE, MIRROR_PLATE, LAMES, BACKPLATE, VAMBRACE_TUBE, GREAVE_SHELL, SABATON_SHELL, GAUNTLET_PLATES);

    private static Part chest(String suffix, String english, String ukrainian, int gender, double weight) {
        return new Part(suffix, english, ukrainian, gender, true, new GearSpec("cuirass", 0, weight), 420);
    }

    private static List<Part> all(List<Part> first, Part... rest) {
        List<Part> all = new ArrayList<>(first);
        all.addAll(List.of(rest));
        return List.copyOf(all);
    }

    public static boolean isChest(String suffix) {
        return CHESTS.stream().anyMatch(part -> part.suffix().equals(suffix));
    }

    public static boolean isArms(String suffix) {
        return ARMS.stream().anyMatch(part -> part.suffix().equals(suffix));
    }

    public static boolean isLegs(String suffix) {
        return LEGS.stream().anyMatch(part -> part.suffix().equals(suffix));
    }

    public static boolean isFeet(String suffix) {
        return FEET.stream().anyMatch(part -> part.suffix().equals(suffix));
    }

    public static boolean isHelmet(String suffix) {
        return HELMETS.stream().anyMatch(part -> part.suffix().equals(suffix));
    }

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
        }
        if (kind.nails) {
            parts.add(NAILS);
        }
        if (kind.armour) {
            parts.add(ARMOR_PLATE);
            parts.add(ROD);
            if (kind.tools) {
                parts.addAll(List.of(GUARD, CURVED_GUARD, ORNATE_GUARD, POMMEL, DISC_POMMEL, BOW_TIPS, CROSSBOW_TRIGGER, CROSSBOW_LEVER, CROSSBOW_STIRRUP));
            }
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
                    int wear = (int) Math.round(part.wear() * metal.lasts);
                    definitions.add(() -> GearItems.entry(id, new GearSpec(part.gear().slot(), part.gear().warmth(), Math.round(part.gear().weight() * metal.heft() * 10) / 10.0), wear, false, null, english, ukrainian));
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
