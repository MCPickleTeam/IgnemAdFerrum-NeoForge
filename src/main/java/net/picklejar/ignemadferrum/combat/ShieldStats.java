package net.picklejar.ignemadferrum.combat;

import com.google.gson.JsonObject;

/**
 * What a shield does (data/<namespace>/combat/shields/*.json, after Kingdom Come Combat's shields): how much of a blow
 * it stops, how wide it covers, how much easier it makes a perfect parry, and what carrying it costs (attacks and
 * dodges dearer, slower swings, slower steps while locked on a foe); a large shield beaten down by a spent arm cannot
 * be raised again for a while.
 */
public record ShieldStats(boolean large, double blockImpactMitigation, double attackStaminaCost, double dodgeStaminaCost,
                          double lockedMovementSpeed, double attackSpeed, double blockingAngle, double perfectWindow,
                          int exhaustedDisableTicks) {
    /** No shield: nothing changes. */
    public static final ShieldStats NONE = new ShieldStats(false, 0, 1, 1, 1, 1, 1, 1, 0);

    static ShieldStats read(JsonObject json) {
        return new ShieldStats(
                "large".equals(json.has("type") ? json.get("type").getAsString() : "small"),
                WeaponStats.number(json, "block_impact_mitigation", 0.8),
                WeaponStats.number(json, "attack_stamina_cost_multiplier", 1.0),
                WeaponStats.number(json, "dodge_stamina_cost_multiplier", 1.0),
                WeaponStats.number(json, "locked_movement_speed_multiplier", 1.0),
                WeaponStats.number(json, "attack_speed_multiplier", 1.0),
                WeaponStats.number(json, "blocking_angle_multiplier", 1.0),
                WeaponStats.number(json, "perfect_window_multiplier", 1.0),
                (int) WeaponStats.number(json, "exhausted_disable_ticks", 0));
    }
}
