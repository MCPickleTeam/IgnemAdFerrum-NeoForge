package net.picklejar.ignemadferrum.combat;

import com.google.gson.JsonObject;

/** An amount for each kind of damage: thrust (stabbing), strike (blunt blows) and slash (cutting). */
public record DamageProfile(double thrust, double strike, double slash) {
    public static final DamageProfile NONE = new DamageProfile(0, 0, 0);

    public double total() {
        return thrust + strike + slash;
    }

    public DamageProfile scale(double factor) {
        return new DamageProfile(thrust * factor, strike * factor, slash * factor);
    }

    public DamageProfile plus(DamageProfile other) {
        return new DamageProfile(thrust + other.thrust, strike + other.strike, slash + other.slash);
    }

    static DamageProfile read(JsonObject json, DamageProfile fallback) {
        if (json == null) {
            return fallback;
        }
        return new DamageProfile(
                json.has("thrust") ? json.get("thrust").getAsDouble() : 0,
                json.has("strike") ? json.get("strike").getAsDouble() : 0,
                json.has("slash") ? json.get("slash").getAsDouble() : 0);
    }
}
