package net.picklejar.ignemadferrum.combat;

import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.Map;

public record ArmorStats(DamageProfile defense, Map<BodyPart, Cover> parts, double staminaCostIncrease,
                         double attackSpeedPenalty, double movementSpeedPenalty, double floor, Material material) {
    public enum Material {
        SOFT,
        MAIL,
        PLATE;

        static Material byId(String id) {
            for (Material material : values()) {
                if (material.name().equalsIgnoreCase(id)) {
                    return material;
                }
            }
            return null;
        }
    }

    public record Cover(double protection, double impactMitigation) {}

    public static final ArmorStats NONE = new ArmorStats(DamageProfile.NONE, Map.of(), 0, 0, 0, 0, Material.SOFT);

    public Cover coverOf(BodyPart part) {
        for (BodyPart candidate : part.withNeighbours()) {
            Cover cover = parts.get(candidate);
            if (cover != null) {
                return cover;
            }
        }
        return null;
    }

    static ArmorStats read(JsonObject json, Material material) {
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
                WeaponStats.number(json, "movement_speed_penalty", 0),
                WeaponStats.number(json, "floor", 0), material);
    }
}
