package net.picklejar.ignemadferrum.skills;

import java.util.Locale;
import net.picklejar.ignemadferrum.combat.WeaponStats;

public enum Skill {
    STRENGTH(Category.ATTRIBUTE, true),
    VITALITY(Category.ATTRIBUTE, true),
    AGILITY(Category.ATTRIBUTE, true),
    WARFARE(Category.COMBAT, true),
    SHORT_BLADE(Category.COMBAT, true),
    LONG_BLADE(Category.COMBAT, true),
    BLUNT(Category.COMBAT, true),
    POLEARM(Category.COMBAT, true),
    BOW(Category.COMBAT, true),
    UNARMED(Category.COMBAT, true),
    HORSEMANSHIP(Category.OTHER, false),
    SURVIVAL(Category.OTHER, false),
    CRAFTSMANSHIP(Category.OTHER, false),
    SMITHING(Category.OTHER, true),
    STEALTH(Category.OTHER, false),
    ALCHEMY(Category.OTHER, false);

    public enum Category {
        ATTRIBUTE, COMBAT, OTHER
    }

    public final Category category;
    public final boolean active;

    Skill(Category category, boolean active) {
        this.category = category;
        this.active = active;
    }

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

    public static Skill forStyle(int style) {
        return switch (style) {
            case WeaponStats.LONGSWORD -> LONG_BLADE;
            case WeaponStats.POLEARM -> POLEARM;
            case WeaponStats.HEAVY -> BLUNT;
            case WeaponStats.FISTS -> UNARMED;
            case WeaponStats.SHIELD -> WARFARE;
            default -> SHORT_BLADE;
        };
    }
}
