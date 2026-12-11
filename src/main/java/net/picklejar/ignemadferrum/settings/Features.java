package net.picklejar.ignemadferrum.settings;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The mod's systems that can be turned off, each on its own: gameplay ones are the server's (its settings, changed by
 * the owner of a world or an operator, sent to every player), the look ones each player's own.
 */
public final class Features {
    /** Gameplay systems (the server's). */
    public enum Feature {
        /** Stamina: blows, dodges, work at the anvil tire the body. */
        STAMINA,
        /** Wounds: cuts, bleeding, bruises and broken bones. */
        WOUNDS,
        /** Dirt, blood and wet on what is worn. */
        SOILING,
        /** Carrying limits: only the places in hand and a pouch's (off: the whole vanilla inventory). */
        CARRYING,
        /** Skills grow with use (off: they stay as they are). */
        SKILLS,
        /** The anvil's grade follows the aim of each blow (off: it follows the smith's skill alone). */
        SMITHING_AIM,
        /** Hot metal cools (off: once heated it stays workable). */
        SMITHING_HEAT,
        /** KCD-style directional blows n guard (off: each blow goes the way that suits the weapon best, any guard in front holds) */
        DIRECTIONAL_COMBAT,
        /** aiming at body parts (off: blows land on a random part, like mobs do) */
        BODY_AIM,
        /** what must be worn under what (off: mail n plate go on over anything) */
        LAYER_RULES,
        /** fog of war on the map (off: the whole map is shown) */
        MAP_FOG,
        /** Blood on weapons that cut. */
        WEAPON_BLOOD;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public static Feature byKey(String key) {
            for (Feature feature : values()) {
                if (feature.key().equals(key)) {
                    return feature;
                }
            }
            return null;
        }
    }

    private static final Map<Feature, Boolean> ON = new EnumMap<>(Feature.class);

    /** The look: forge and station smoke (each player's own, set by the client's settings). */
    public static volatile boolean smoke = true;

    private Features() {
    }

    public static boolean on(Feature feature) {
        return ON.getOrDefault(feature, true);
    }

    public static synchronized void set(Feature feature, boolean on) {
        ON.put(feature, on);
    }

    /** All the gameplay switches, by key (to send them). */
    public static synchronized Map<String, Boolean> snapshot() {
        Map<String, Boolean> all = new LinkedHashMap<>();
        for (Feature feature : Feature.values()) {
            all.put(feature.key(), on(feature));
        }
        return all;
    }

    /** The switches as sent (by key). */
    public static synchronized void apply(Map<String, Boolean> all) {
        all.forEach((key, on) -> {
            Feature feature = Feature.byKey(key);
            if (feature != null) {
                ON.put(feature, on);
            }
        });
    }
}
