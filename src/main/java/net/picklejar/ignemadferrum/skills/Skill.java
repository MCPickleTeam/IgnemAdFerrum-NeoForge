package net.picklejar.ignemadferrum.skills;

import java.util.Locale;
import net.picklejar.ignemadferrum.combat.WeaponStats;

/**
 * What a character can get better at, as in Kingdom Come (made simpler): the three attributes of the body, the skill of
 * fighting as such and one skill for each kind of weapon, and places kept for skills to come. Every skill goes from 1
 * (a peasant who never held a sword) to 20 and grows by being used.
 */
public enum Skill {
    // attributes: what the body can do (only these are lost in part on death)
    STRENGTH(Category.ATTRIBUTE, true),
    VITALITY(Category.ATTRIBUTE, true),
    AGILITY(Category.ATTRIBUTE, true),
    // fighting: warfare (guarding, parrying, reading a foe) and the weapon kinds
    WARFARE(Category.COMBAT, true),
    SHORT_BLADE(Category.COMBAT, true),
    LONG_BLADE(Category.COMBAT, true),
    BLUNT(Category.COMBAT, true),
    POLEARM(Category.COMBAT, true),
    BOW(Category.COMBAT, true),
    UNARMED(Category.COMBAT, true),
    // places kept for skills to come (shown, not yet learned)
    HORSEMANSHIP(Category.OTHER, false),
    SURVIVAL(Category.OTHER, false),
    CRAFTSMANSHIP(Category.OTHER, false),
    /** Working metal at the forge and the anvil. */
    SMITHING(Category.OTHER, true),
    STEALTH(Category.OTHER, false),
    ALCHEMY(Category.OTHER, false);

    public enum Category {
        ATTRIBUTE, COMBAT, OTHER
    }

    public final Category category;
    /** Whether it can be learned yet (the rest are places kept for later). */
    public final boolean active;

    Skill(Category category, boolean active) {
        this.category = category;
        this.active = active;
    }

    /** Its name in commands and saves. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Skill byId(String id) {
        for (Skill skill : values()) {
            if (skill.id().equals(id)) {
                return skill;
            }
        }
        return null;
    }

    /** The weapon skill a way of holding a weapon trains and leans on. */
    public static Skill forStyle(int style) {
        return switch (style) {
            case WeaponStats.LONGSWORD -> LONG_BLADE;
            case WeaponStats.POLEARM -> POLEARM;
            case WeaponStats.HEAVY -> BLUNT;
            case WeaponStats.FISTS -> UNARMED;
            case WeaponStats.SHIELD -> WARFARE;                 // guarding with a shield is the art of the fight itself
            default -> SHORT_BLADE;
        };
    }
}
