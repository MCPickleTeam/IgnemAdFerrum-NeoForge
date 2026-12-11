package net.picklejar.ignemadferrum.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.ItemEntry;
import java.util.ArrayList;
import java.util.List;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * The metals the smith works, one line each, and what each kind of metal can be made into. From a line come the
 * metal's forged parts as items (tool halves, wire, chains, mail sheets, as its kind allows), their names, the anvil's
 * work and the tool modules for them ({@link MetalData}), and the list the texture scripts colour the parts by, in
 * the tones of the metal's ingot (tools/texgen/modules.ps1, mail.ps1).
 * <ul>
 *   <li>{@link Kind#SOFT} (copper, gold, silver, tin): plates, nails, wire (a grip's wrap); too soft for tools, weapons, mail, armour;</li>
 *   <li>{@link Kind#HARD} (iron, steel): everything: armour plates, rods (metal handles), chains and mail too;</li>
 *   <li>{@link Kind#BRITTLE} (cast iron): only cast, never forged: no tools, no wire, no armour.</li>
 * </ul>
 */
public enum MetalCatalog {
    IRON("iron", Kind.HARD, "minecraft:iron_ingot", "minecraft:item/iron_ingot", "Iron",
            new String[] {"Залізний", "Залізна", "Залізне", "Залізні"}, "iron", 6.0F, 250, 2.0F, 10, 1.0F),
    STEEL("steel", Kind.HARD, "iaf:steel_ingot", "iaf:item/steel_ingot", "Steel",
            new String[] {"Сталевий", "Сталева", "Сталеве", "Сталеві"}, "diamond", 7.0F, 600, 3.0F, 14, 1.2F),
    COPPER("copper", Kind.SOFT, "minecraft:copper_ingot", "minecraft:item/copper_ingot", "Copper",
            new String[] {"Мідний", "Мідна", "Мідне", "Мідні"}, "copper", 5.0F, 190, 1.0F, 8, 0.8F),
    GOLD("gold", Kind.SOFT, "minecraft:gold_ingot", "minecraft:item/gold_ingot", "Gold",
            new String[] {"Золотий", "Золота", "Золоте", "Золоті"}, "gold", 12.0F, 32, 0.0F, 6, 0.5F),
    SILVER("silver", Kind.SOFT, "iaf:silver_ingot", "iaf:item/silver_ingot", "Silver",
            new String[] {"Срібний", "Срібна", "Срібне", "Срібні"}, "copper", 7.0F, 120, 1.0F, 6, 0.6F),
    TIN("tin", Kind.SOFT, "iaf:tin_ingot", "iaf:item/tin_ingot", "Tin",
            new String[] {"Олов'яний", "Олов'яна", "Олов'яне", "Олов'яні"}, "stone", 4.0F, 90, 0.5F, 5, 0.4F),
    // zinc, and the alloys: each its own ingot (coloured from its tint), poured from a crucible of its metals in their
    // shares (an alloy: "ingot:least-most" each), forged in its working heat
    ZINC("zinc", Kind.SOFT, "Zinc", new String[] {"Цинковий", "Цинкова", "Цинкове", "Цинкові"}, "stone", 3.5F, 70, 0.5F, 5, 0.4F,
            "#86929A", null, 420, 150, 350, 500, 0.4F),
    BRONZE("bronze", Kind.HARD, "Bronze", new String[] {"Бронзовий", "Бронзова", "Бронзове", "Бронзові"}, "iron", 6.0F, 220, 2.0F, 9, 0.9F,
            "#8A5426", "minecraft:copper_ingot:0.85-0.92,iaf:tin_ingot:0.08-0.15", 950, 600, 900, 1000, 0.9F),
    BRASS("brass", Kind.SOFT, "Brass", new String[] {"Латунний", "Латунна", "Латунне", "Латунні"}, "copper", 6.0F, 180, 1.0F, 7, 0.7F,
            "#B08A2A", "minecraft:copper_ingot:0.6-0.7,iaf:zinc_ingot:0.3-0.4", 930, 500, 850, 960, 0.75F),
    STERLING_SILVER("sterling_silver", Kind.SOFT, "Sterling Silver", new String[] {"Стерлінговий", "Стерлінгова", "Стерлінгове", "Стерлінгові"},
            "copper", 7.5F, 140, 1.0F, 6, 0.6F, "#B4B9C0", "iaf:silver_ingot:0.88-0.95,minecraft:copper_ingot:0.05-0.12", 893, 400, 780, 920, 0.6F),
    // bell (gun) bronze: more tin, hard and brittle: cast into bells and guns, never forged
    BELL_BRONZE("bell_bronze", Kind.BRITTLE, "Bell Bronze", new String[] {"дзвонової бронзи"}, "stone", 0, 0, 0, 0, 0,
            "#7A4E24", "minecraft:copper_ingot:0.75-0.82,iaf:tin_ingot:0.18-0.25", 900, 0, 0, 1000, 0),
    // billon: silver with much copper, the small coin's metal
    BILLON("billon", Kind.SOFT, "Billon", new String[] {"Білонний", "Білонна", "Білонне", "Білонні"}, "copper", 5.5F, 150, 1.0F, 6, 0.6F,
            "#8E836E", "iaf:silver_ingot:0.25-0.5,minecraft:copper_ingot:0.5-0.75", 960, 450, 800, 980, 0.65F);

    /** What a kind of metal can be made into. */
    public enum Kind {
        SOFT(true, false, true, false, false),
        HARD(true, true, true, true, true),
        BRITTLE(false, false, false, false, false);

        /** Forged into plates and nails (soft metals too: they bend, but hold a rivet or a sheet). */
        public final boolean forge;
        /** Forged into tool and weapon heads: only a hard metal keeps an edge (a soft one bends at the first blow). */
        public final boolean tools;
        /** Plates cut into wire (soft wire also winds round a grip). */
        public final boolean wire;
        /** Wire cut into chains (rings) and woven into mail. */
        public final boolean mail;
        /** Hard enough for armour plates and rods (metal handles). */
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
    /** The ingot (forged from) and its texture (the tones its parts are coloured in). */
    public final String ingot;
    public final String ingotTexture;
    public final String english;
    /** The Ukrainian adjective by gender: masculine, feminine, neuter, plural (or one genitive: "дзвонової бронзи"). */
    public final String[] ukrainian;
    /** As a tool: mining tier, speed, durability, damage added. */
    public final String tier;
    public final float speed;
    public final int durability;
    public final float damage;
    /** Good blows to forge a tool half (wire takes a little less). */
    public final int strikes;
    /** How much better or worse mail of it holds than iron mail. */
    public final float mail;

    /** A metal of its own making (zinc, the alloys): the tint its ingot is coloured in, else null. */
    public final String tint;
    /** What it is alloyed of ("ingot:least-most,..."), or null. */
    public final String alloy;
    /** Where it melts, the heat it is worked in, where it burns, and how hard it is under the hammer. */
    public final int melts;
    public final int workLow;
    public final int workHigh;
    public final int burns;
    public final float hardness;

    MetalCatalog(String id, Kind kind, String ingot, String ingotTexture, String english, String[] ukrainian, String tier,
            float speed, int durability, float damage, int strikes, float mail) {
        this(id, kind, ingot, ingotTexture, english, ukrainian, tier, speed, durability, damage, strikes, mail, null, null, 0, 0, 0, 0, 0);
    }

    /** A metal of its own making: its ingot iaf:<id>_ingot, coloured from its tint. */
    MetalCatalog(String id, Kind kind, String english, String[] ukrainian, String tier, float speed, int durability, float damage,
            int strikes, float mail, String tint, String alloy, int melts, int workLow, int workHigh, int burns, float hardness) {
        this(id, kind, "iaf:" + id + "_ingot", "iaf:item/" + id + "_ingot", english, ukrainian, tier, speed, durability, damage, strikes,
                mail, tint, alloy, melts, workLow, workHigh, burns, hardness);
    }

    MetalCatalog(String id, Kind kind, String ingot, String ingotTexture, String english, String[] ukrainian, String tier,
            float speed, int durability, float damage, int strikes, float mail, String tint, String alloy, int melts, int workLow,
            int workHigh, int burns, float hardness) {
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

    /**
     * A part made of the metal: its id suffix, English noun, Ukrainian noun and the gender its adjective takes (0..3);
     * a worn piece also its place, warmth, weight and wear (else null).
     */
    public record Part(String suffix, String english, String ukrainian, int gender, boolean single, GearSpec gear, int wear) {
        Part(String suffix, String english, String ukrainian, int gender, boolean single) {
            this(suffix, english, ukrainian, gender, single, null, 0);
        }
    }

    public static final Part INGOT = new Part("ingot", "Ingot", "злиток", 0, false);
    public static final Part NUGGET = new Part("nugget", "Nugget", "самородок", 0, false);
    public static final Part PLATE = new Part("plate", "Plate", "пластина", 1, false);
    public static final Part ARMOR_PLATE = new Part("armor_plate", "Armor Plate", "бронеплита", 1, false);
    /** A Moremian armour plate: the plate covered with cloth and set with brass rivets, as the land's brigandines are. */
    public static final Part MOREMIAN_ARMOR_PLATE = new Part("moremian_armor_plate", "Moremian Armor Plate", "моремська бронеплита", 1, false);
    public static final Part NAILS = new Part("nails", "Nails", "цвяхи", 3, false);
    public static final Part ROD = new Part("rod", "Rod", "жезл", 0, false);
    /** A cross guard, forged from a rod: it goes over a short grip under a blade. */
    public static final Part GUARD = new Part("guard", "Guard", "гарда", 1, false);
    public static final Part PICK_HALF = new Part("pick_half", "Pick Head", "головка кайла", 1, false);
    public static final Part AXE_HALF = new Part("axe_half", "Axe Head", "головка сокири", 1, false);
    public static final Part HATCHET_BLADE = new Part("hatchet_blade", "Hatchet Blade", "лезо топірця", 2, false);
    public static final Part BROAD_AXE_BLADE = new Part("broad_axe_blade", "Broad Axe Blade", "широке лезо сокири", 2, false);
    public static final Part HAMMER_HEAD = new Part("hammer_head", "Hammer Head", "головка молота", 1, false);
    public static final Part SHOVEL_HEAD = new Part("shovel_head", "Shovel Blade", "полотно лопати", 2, false);
    /** a horseman's war hammer: a hammer face one side, a beak the other */
    public static final Part WAR_HAMMER_HEAD = new Part("war_hammer_head", "War Hammer Head", "головка бойового молота", 1, false);
    public static final Part HOE_HEAD = new Part("hoe_head", "Hoe Head", "головка мотики", 1, false);
    // weapon blades and heads: a hard metal's work, forged on the anvil, fitted at the bench on a grip, a haft, a rod
    public static final Part HUNTING_SWORD_BLADE = new Part("hunting_sword_blade", "Hunting Sword Blade", "лезо мисливського меча", 2, false);
    public static final Part SHORT_SWORD_BLADE = new Part("short_sword_blade", "Short Sword Blade", "лезо короткого меча", 2, false);
    public static final Part LONG_SWORD_BLADE = new Part("long_sword_blade", "Long Sword Blade", "лезо довгого меча", 2, false);
    public static final Part SPEAR_HEAD = new Part("spear_head", "Spear Head", "вістря списа", 2, false);
    public static final Part DAGGER_BLADE = new Part("dagger_blade", "Dagger Blade", "лезо кинджала", 2, false);
    public static final Part CUDGEL_HEAD = new Part("cudgel_head", "Cudgel Cap", "оголів'я кийка", 2, false);
    public static final Part MACE_HEAD = new Part("mace_head", "Mace Head", "оголів'я булави", 2, false);

    /**
     * The heads and blades: its module kind, the part, what it is forged from on the anvil (plate, rod or ingot) and how
     * many, what is welded on as it is finished (a plate, or none), how much work against a plain half, its sides
     * (two: one piece over both sides of the haft), and whether it is a weapon (no tool: it mines nothing).
     *   most blades from plates; massive heads an ingot with a plate; long blades a rod with a plate
     */
    public record Head(String kind, Part part, String from, int count, String with, float work, int sides, boolean weapon,
            String style, int skill, String bonus) {
        Head(String kind, Part part, String from, int count, String with, float work, int sides, boolean weapon) {
            this(kind, part, from, count, with, work, sides, weapon, "common", 0, "");
        }
    }

    // Moremian (Bohemian) blades: the land's own makes, forged only by a practised hand (skill 6), a little better
    public static final Part MOREMIAN_TESAK_BLADE = new Part("moremian_tesak_blade", "Moremian Tesak Blade", "лезо моремського тесака", 2, false);
    public static final Part MOREMIAN_LONG_SWORD_BLADE = new Part("moremian_long_sword_blade", "Moremian Long Sword Blade",
            "лезо моремського довгого меча", 2, false);
    public static final Part MOREMIAN_SPEAR_HEAD = new Part("moremian_spear_head", "Moremian Spear Head", "моремське вістря списа", 2, false);

    public static final List<Head> HEADS = List.of(
            new Head("pick", null, "plate", 1, null, 1.0F, 1, false),
            new Head("axe", null, "plate", 1, null, 1.0F, 1, false),
            new Head("hatchet", HATCHET_BLADE, "plate", 1, null, 0.8F, 1, false),
            new Head("broad_axe", BROAD_AXE_BLADE, "ingot", 1, "plate", 1.8F, 2, false),
            new Head("hammer", HAMMER_HEAD, "ingot", 1, "plate", 1.6F, 2, false),
            new Head("shovel", SHOVEL_HEAD, "plate", 1, null, 0.8F, 1, false),
            new Head("war_hammer", WAR_HAMMER_HEAD, "ingot", 1, "plate", 1.8F, 2, true),
            new Head("hoe", HOE_HEAD, "plate", 1, null, 0.7F, 1, false),
            new Head("hunting_sword", HUNTING_SWORD_BLADE, "plate", 1, null, 1.3F, 2, true),
            new Head("short_sword", SHORT_SWORD_BLADE, "plate", 2, null, 1.6F, 2, true),
            new Head("long_sword", LONG_SWORD_BLADE, "rod", 1, "plate", 2.4F, 2, true),
            new Head("spear", SPEAR_HEAD, "plate", 1, null, 1.1F, 2, true),
            new Head("dagger", DAGGER_BLADE, "plate", 1, null, 0.8F, 2, true),
            new Head("cudgel", CUDGEL_HEAD, "plate", 1, null, 0.6F, 2, true),
            new Head("mace", MACE_HEAD, "ingot", 1, "plate", 1.8F, 2, true),
            // a tesak: a broad single-edged blade (a falchion), heavy at the point, from two plates
            new Head("hunting_sword", MOREMIAN_TESAK_BLADE, "plate", 2, null, 1.8F, 2, true, "moremia", 6, "\"damage\": 1.5, \"speed\": 0.95"),
            // a long blade with a deep fuller down it: lighter for its length, it lasts
            new Head("long_sword", MOREMIAN_LONG_SWORD_BLADE, "rod", 1, "plate", 3.0F, 2, true, "moremia", 6, "\"damage\": 0.5, \"durability\": 60"),
            // a spear head with lugs below the blade (that keep a foe off the haft)
            new Head("spear", MOREMIAN_SPEAR_HEAD, "plate", 1, null, 1.5F, 2, true, "moremia", 6, "\"damage\": 0.5, \"durability\": 40"));
    public static final Part WIRE = new Part("wire", "Wire", "дріт", 0, false);
    public static final Part CHAINS = new Part("chains", "Chains", "ланцюги", 3, false);
    public static final Part MAIL_SHEET = new Part("mail_sheet", "Mail Sheet", "кольчужне полотно", 2, true);
    // mail, woven at the bench from sheets
    public static final Part MAIL_COIF = new Part("mail_coif", "Mail Coif", "кольчужний каптур", 0, true, new GearSpec("coif", 1, 2.5), 260);
    public static final Part MAIL_HAUBERK = new Part("mail_hauberk", "Mail Hauberk", "кольчуга", 1, true, new GearSpec("chainmail", 1, 9.0), 260);
    public static final Part MAIL_CHAUSSES = new Part("mail_chausses", "Mail Chausses", "кольчужні шосси", 3, true, new GearSpec("chausses", 1, 4.5), 260);
    // plate, riveted at the bench from armour plates, nails and leather (and chains for mail at the joints)
    public static final Part HELMET = new Part("helmet", "Helmet", "шолом", 0, true, new GearSpec("helmet", 0, 2.2), 420);
    public static final Part CUIRASS = new Part("cuirass", "Cuirass", "кіраса", 1, true, new GearSpec("cuirass", 0, 8.0), 420);
    public static final Part VAMBRACES = new Part("vambraces", "Vambraces", "наручі", 3, true, new GearSpec("vambrace", 0, 1.6), 420);
    public static final Part GREAVES = new Part("greaves", "Greaves", "наголінники", 3, true, new GearSpec("greaves", 0, 2.5), 420);
    public static final List<Part> MAIL_PIECES = List.of(MAIL_COIF, MAIL_HAUBERK, MAIL_CHAUSSES);
    public static final Part GAUNTLETS = new Part("gauntlets", "Gauntlets", "латні рукавиці", 3, true, new GearSpec("gloves", 0, 1.0), 380);
    public static final List<Part> PLATE_PIECES = List.of(HELMET, CUIRASS, VAMBRACES, GREAVES, GAUNTLETS);
    // shaped on the anvil from plates (raised, dished, bent), then fitted at the bench into plate armour
    public static final Part HELMET_BOWL = new Part("helmet_bowl", "Helmet Bowl", "чаша шолома", 1, false);
    public static final Part BREASTPLATE = new Part("breastplate", "Breastplate", "нагрудник", 0, false);
    public static final Part BACKPLATE = new Part("backplate", "Backplate", "наспинник", 0, false);
    public static final Part VAMBRACE_TUBE = new Part("vambrace_tube", "Vambrace Tube", "гнута пластина наруча", 1, false);
    public static final Part GREAVE_SHELL = new Part("greave_shell", "Greave Shell", "гнута пластина наголінника", 1, false);
    public static final Part GAUNTLET_PLATES = new Part("gauntlet_plates", "Gauntlet Plates", "пластини рукавиць", 3, false);
    public static final List<Part> SHAPED = List.of(HELMET_BOWL, BREASTPLATE, BACKPLATE, VAMBRACE_TUBE, GREAVE_SHELL, GAUNTLET_PLATES);

    /** The parts this metal is made into, by its kind. */
    public List<Part> parts() {
        List<Part> parts = new ArrayList<>();
        if (tint != null) {
            parts.add(INGOT);                                  // its own ingot (zinc, the alloys)
        }
        if (ownNugget()) {
            parts.add(NUGGET);                                 // for re-forging and fine measures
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
            parts.addAll(SHAPED);
            parts.addAll(PLATE_PIECES);
        }
        if (kind.tools) {
            parts.add(PICK_HALF);
            parts.add(AXE_HALF);
            for (Head head : HEADS) {
                if (head.part() != null) {
                    parts.add(head.part());                    // the blades and heads beyond a pick and an axe half
                }
            }
        }
        if (kind.wire) {
            parts.add(WIRE);
        }
        if (kind.mail) {
            parts.add(CHAINS);
            parts.add(MAIL_SHEET);
            parts.addAll(MAIL_PIECES);
        }
        return parts;
    }

    /** Its nugget: vanilla's or ours where one is made already, else one of its own (generated). */
    public String nugget() {
        return switch (id) {
            case "iron", "copper", "gold" -> "minecraft:" + id + "_nugget";
            case "tin", "silver" -> "iaf:" + id + "_nugget";
            default -> "iaf:" + id + "_nugget";
        };
    }

    /** Whether its nugget is ours to make (no one else has). */
    public boolean ownNugget() {
        return kind.forge && nugget().equals("iaf:" + id + "_nugget") && !id.equals("tin") && !id.equals("silver");
    }

    public String itemId(Part part) {
        return id + "_" + part.suffix();
    }

    /** Every metal part as a catalog line (a worn piece through the gear entry: equippable, worn by the worn layer). */
    public static ItemDefinition[] definitions() {
        List<ItemDefinition> definitions = new ArrayList<>();
        for (MetalCatalog metal : values()) {
            for (Part part : metal.parts()) {
                String id = metal.itemId(part);
                // an adjective by gender ("Бронзовий злиток"), or one genitive for a name of two words ("Злиток дзвонової бронзи")
                String ukrainian = metal.ukrainian.length == 1
                        ? Character.toUpperCase(part.ukrainian().charAt(0)) + part.ukrainian().substring(1) + " " + metal.ukrainian[0]
                        : metal.ukrainian[part.gender()] + " " + part.ukrainian();
                String english = metal.english + " " + part.english();
                if (part.gear() != null) {
                    int wear = Math.round(part.wear() * metal.mail);
                    definitions.add(() -> GearItems.entry(id, part.gear(), wear, false, null, english, ukrainian));
                    continue;
                }
                boolean material = part != PICK_HALF && part != AXE_HALF && HEADS.stream().noneMatch(h -> h.part() == part)
                        && part != MAIL_SHEET && !SHAPED.contains(part);
                definitions.add(() -> {
                    ItemEntry.Builder builder = ItemEntry.builder(id)
                            .tab(material ? CatalogTabs.METALS_IAF : CatalogTabs.ORES_IAF)
                            .name("en_us", english)
                            .name("uk_ua", ukrainian);
                    if (part.single()) {
                        builder = builder.stack(1);            // a sheet is kept as far as it is woven
                    }
                    return builder.build();
                });
            }
        }
        return definitions.toArray(ItemDefinition[]::new);
    }
}
