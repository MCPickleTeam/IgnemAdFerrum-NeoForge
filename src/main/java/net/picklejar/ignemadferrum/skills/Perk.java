package net.picklejar.ignemadferrum.skills;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A perk, as in Kingdom Come: something a skill teaches, chosen by the player. Every second level of a skill gives a
 * point to spend on its perks; each perk asks for a least level of its skill, and a higher rank (Mule II) for the
 * rank below it. At some levels two perks are offered and only one of them can be taken. A perk works while its skill stands at its level (an attribute lowered by death may switch one off
 * until it is regained).
 */
public record Perk(String id, Skill skill, Kind kind, int rank, int minLevel, String requires) {
    /** What a perk does (the effect, shared by its ranks and, for the weapon perks, by every weapon skill). */
    public enum Kind {
        // strength
        MULE, HEAVY_HAND, BEAR_GRIP, MIGHTY_DRAW, BRUTE,
        // vitality
        SECOND_WIND, THICK_SKIN, MARATHON, IRON_LUNGS,
        // agility
        LIGHT_FEET, QUICK_REFLEXES, ACROBAT, STEADY_HAND,
        // warfare
        RIPOSTE, IRON_GUARD, EVASION, COMPOSURE, BATTLE_READY,
        // every weapon skill
        DRILL, ECONOMY, POWER, ARMOUR_BREAKER, FLESH_HUNTER, WARD,
        // bow
        ARCHERS_EYE, DRAW, BOW_ENDURANCE, LONG_SHOT;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final List<Perk> ALL = new ArrayList<>();
    private static final Skill[] WEAPONS = {Skill.SHORT_BLADE, Skill.LONG_BLADE, Skill.BLUNT, Skill.POLEARM, Skill.UNARMED};

    static {
        // at levels 4 and 6 every skill offers two perks, of which only one can be taken: the player chooses a path
        add(Skill.STRENGTH, Kind.MULE, 1, 2, null);
        add(Skill.STRENGTH, Kind.HEAVY_HAND, 1, 4, null);
        add(Skill.STRENGTH, Kind.BEAR_GRIP, 1, 4, null);
        add(Skill.STRENGTH, Kind.MULE, 2, 6, "strength.mule_1");
        add(Skill.STRENGTH, Kind.MIGHTY_DRAW, 1, 6, null);
        add(Skill.STRENGTH, Kind.MULE, 3, 10, "strength.mule_2");
        add(Skill.STRENGTH, Kind.BRUTE, 1, 14, null);

        add(Skill.VITALITY, Kind.SECOND_WIND, 1, 2, null);
        add(Skill.VITALITY, Kind.THICK_SKIN, 1, 4, null);
        add(Skill.VITALITY, Kind.MARATHON, 1, 4, null);
        add(Skill.VITALITY, Kind.SECOND_WIND, 2, 6, "vitality.second_wind_1");
        add(Skill.VITALITY, Kind.IRON_LUNGS, 1, 6, null);
        add(Skill.VITALITY, Kind.THICK_SKIN, 2, 8, "vitality.thick_skin_1");
        add(Skill.VITALITY, Kind.THICK_SKIN, 3, 12, "vitality.thick_skin_2");

        add(Skill.AGILITY, Kind.LIGHT_FEET, 1, 2, null);
        add(Skill.AGILITY, Kind.QUICK_REFLEXES, 1, 4, null);
        add(Skill.AGILITY, Kind.ACROBAT, 1, 4, null);
        add(Skill.AGILITY, Kind.LIGHT_FEET, 2, 6, "agility.light_feet_1");
        add(Skill.AGILITY, Kind.STEADY_HAND, 1, 6, null);
        add(Skill.AGILITY, Kind.QUICK_REFLEXES, 2, 8, "agility.quick_reflexes_1");

        add(Skill.WARFARE, Kind.RIPOSTE, 1, 2, null);
        add(Skill.WARFARE, Kind.IRON_GUARD, 1, 4, null);              // cheaper blocks ...
        add(Skill.WARFARE, Kind.EVASION, 1, 4, null);                 // ... or cheaper dodges
        add(Skill.WARFARE, Kind.BATTLE_READY, 1, 6, "warfare.riposte_1");
        add(Skill.WARFARE, Kind.COMPOSURE, 1, 6, null);
        add(Skill.WARFARE, Kind.IRON_GUARD, 2, 8, "warfare.iron_guard_1");
        add(Skill.WARFARE, Kind.IRON_GUARD, 3, 12, "warfare.iron_guard_2");

        for (Skill weapon : WEAPONS) {
            String w = weapon.id();
            add(weapon, Kind.DRILL, 1, 2, null);
            add(weapon, Kind.ECONOMY, 1, 4, null);                    // cheaper swings ...
            add(weapon, Kind.POWER, 1, 4, null);                      // ... or harder blows
            add(weapon, Kind.ARMOUR_BREAKER, 1, 6, null);             // better against armour ...
            add(weapon, Kind.FLESH_HUNTER, 1, 6, null);               // ... or against the lightly armoured
            add(weapon, Kind.WARD, 1, 8, null);
            add(weapon, Kind.DRILL, 2, 10, w + ".drill_1");
        }

        add(Skill.BOW, Kind.ARCHERS_EYE, 1, 2, null);
        add(Skill.BOW, Kind.DRAW, 1, 4, null);
        add(Skill.BOW, Kind.BOW_ENDURANCE, 1, 4, null);
        add(Skill.BOW, Kind.ARCHERS_EYE, 2, 6, "bow.archers_eye_1");
        add(Skill.BOW, Kind.LONG_SHOT, 1, 6, null);
        add(Skill.BOW, Kind.DRAW, 2, 8, "bow.draw_1");
    }

    private static void add(Skill skill, Kind kind, int rank, int minLevel, String requires) {
        ALL.add(new Perk(skill.id() + "." + kind.key() + "_" + rank, skill, kind, rank, minLevel, requires));
    }

    public static List<Perk> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static List<Perk> of(Skill skill) {
        return ALL.stream().filter(perk -> perk.skill == skill).toList();
    }

    public static Perk byId(String id) {
        for (Perk perk : ALL) {
            if (perk.id.equals(id)) {
                return perk;
            }
        }
        return null;
    }

    /** The other perk offered at the same level of the same skill (only one of the two can be taken), or null. */
    public Perk alternative() {
        for (Perk other : ALL) {
            if (other != this && other.skill == skill && other.minLevel == minLevel) {
                return other;
            }
        }
        return null;
    }

    /** Whether its kind comes in ranks (Mule I, II, III). */
    public boolean ranked() {
        return ALL.stream().anyMatch(other -> other.skill == skill && other.kind == kind && other.rank > 1);
    }
}
