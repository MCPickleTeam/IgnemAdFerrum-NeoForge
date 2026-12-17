package net.picklejar.ignemadferrum.combat;

import com.google.gson.JsonObject;

/**
 * How a weapon wounds: its damage panel (the weight of thrust, strike and slash in its blows), how hard it hits
 * (impact, for staggering and breaking guards), how much of a blow it stops when blocking, how it wears armour, and
 */
public record WeaponStats(DamageProfile panel, double baseImpact, double blockImpactMitigation, double armorBreak,
                          double attackSpeedMultiplier, int style, double reach, double training) {
    // how a weapon is held and swung, which picks its animations: one hand, a two-handed sword, a polearm, a heavy
    // one-handed weapon (mace, axe)
    public static final int ONE_HANDED = 0;
    public static final int LONGSWORD = 1;
    public static final int POLEARM = 2;
    public static final int HEAVY = 3;
    // bare fists (and claws): punches, their own animations
    public static final int FISTS = 4;
    // a shield (only ever a guard): what its guarding trains
    public static final int SHIELD = 5;

    // how far a weapon reaches from the eye to what it hits (metres), when its data does not say
    public static final double DEFAULT_REACH = 2.3;

    // a bare fist, a claw or anything not made to fight with: all strike
    public static final WeaponStats UNARMED = new WeaponStats(new DamageProfile(0, 1.0, 0), 8, 0.2, 0.5, 1.25,
            FISTS, 1.6, -1);

    public WeaponStats(DamageProfile panel, double baseImpact, double blockImpactMitigation, double armorBreak,
            double attackSpeedMultiplier) {
        this(panel, baseImpact, blockImpactMitigation, armorBreak, attackSpeedMultiplier, ONE_HANDED, 1.6, -1);
    }

    static WeaponStats read(JsonObject json) {
        return new WeaponStats(
                DamageProfile.read(json.getAsJsonObject("damage_panel"), UNARMED.panel()),
                number(json, "base_impact", UNARMED.baseImpact()),
                number(json, "block_impact_mitigation", UNARMED.blockImpactMitigation()),
                number(json, "armor_break_multiplier", UNARMED.armorBreak()),
                number(json, "attack_speed_multiplier", 1.0),
                style(json.has("style") ? json.get("style").getAsString() : ""),
                number(json, "reach", DEFAULT_REACH),
                number(json, "training", -1));
    }

    public boolean isTraining() {
        return training >= 0;
    }

    static int style(String name) {
        return switch (name) {
            case "longsword" -> LONGSWORD;
            case "polearm" -> POLEARM;
            case "heavy" -> HEAVY;
            default -> ONE_HANDED;
        };
    }

    static double number(JsonObject json, String key, double fallback) {
        return json.has(key) ? json.get(key).getAsDouble() : fallback;
    }
}
