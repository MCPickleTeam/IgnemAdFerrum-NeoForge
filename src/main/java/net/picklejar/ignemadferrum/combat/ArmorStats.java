package net.picklejar.ignemadferrum.combat;

import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.Map;

/**
 * How a worn piece protects: its defense against each kind of damage, which body parts it covers and how fully
 * (protection 0..1 of its defense, and the share of a blow's impact it soaks), and what wearing it costs.
 */
public record ArmorStats(DamageProfile defense, Map<BodyPart, Cover> parts, double staminaCostIncrease,
                         double attackSpeedPenalty, double movementSpeedPenalty) {
    public record Cover(double protection, double impactMitigation) {}

    public static final ArmorStats NONE = new ArmorStats(DamageProfile.NONE, Map.of(), 0, 0, 0);

    /** The cover of a part, or of the nearest neighbour this piece covers; null if none. */
    public Cover coverOf(BodyPart part) {
        for (BodyPart candidate : part.withNeighbours()) {
            Cover cover = parts.get(candidate);
            if (cover != null) {
                return cover;
            }
        }
        return null;
    }

    static ArmorStats read(JsonObject json) {
        Map<BodyPart, Cover> parts = new EnumMap<>(BodyPart.class);
        JsonObject protectedParts = json.getAsJsonObject("protected_parts");
        if (protectedParts != null) {
            for (String key : protectedParts.keySet()) {
                BodyPart part = BodyPart.byId(key);
                JsonObject cover = protectedParts.getAsJsonObject(key);
                if (part != null) {
                    parts.put(part, new Cover(WeaponStats.number(cover, "protection", 1.0),
                            WeaponStats.number(cover, "impact_mitigation", 0.0)));
                }
            }
        }
        return new ArmorStats(DamageProfile.read(json.getAsJsonObject("defense"), DamageProfile.NONE), Map.copyOf(parts),
                WeaponStats.number(json, "stamina_cost_increase", 0),
                WeaponStats.number(json, "attack_speed_penalty", 0),
                WeaponStats.number(json, "movement_speed_penalty", 0));
    }
}
