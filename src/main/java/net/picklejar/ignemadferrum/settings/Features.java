package net.picklejar.ignemadferrum.settings;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The mod's systems that can be turned off, each on its own: gameplay ones are the server's (its settings, changed by
 * the owner of a world or an operator, sent to every player), the look ones each player's own.
 */
public final class Features {
    // gameplay systems (the server's)
    public enum Feature {
        // stamina: blows, dodges, work at the anvil tire the body
        STAMINA,
        // wounds: cuts, bleeding, bruises and broken bones
        WOUNDS,
        // dirt, blood and wet on what is worn
        SOILING,
        // carrying limits: only the places in hand and a pouch's (off: the whole vanilla inventory)
        CARRYING,
        // skills grow with use (off: they stay as they are)
        SKILLS,
        // the anvil's grade follows the aim of each blow (off: it follows the smith's skill alone)
        SMITHING_AIM,
        // hot metal cools (off: once heated it stays workable)
        SMITHING_HEAT,
        // the whole KCD-style fight (off: vanilla-like - plain damage less what the armour holds, no stamina, no rose,
        // no aiming, a guard just halves a blow). turns the three below off with it
        COMBAT,
        // KCD-style directional blows and guard (off: each blow goes the way that suits the weapon best, any guard in front holds)
        DIRECTIONAL_COMBAT,
        // aiming at body parts (off: blows land on a random part, like mobs do)
        BODY_AIM,
        // what must be worn under what (off: mail and plate go on over anything)
        LAYER_RULES,
        // fog of war on the map (off: the whole map is shown)
        MAP_FOG,
        // blood on weapons that cut
        WEAPON_BLOOD,
        GUIDE,
        START_KIT;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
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

    // the look: forge and station smoke (each player's own, set by the client's settings)
    public static volatile boolean smoke = true;

    private Features() {
    }

    public static boolean on(Feature feature) {
        if ((feature == Feature.STAMINA || feature == Feature.DIRECTIONAL_COMBAT || feature == Feature.BODY_AIM)
                && !ON.getOrDefault(Feature.COMBAT, true)) {
            return false;  // the fight is off as a whole
        }
        return ON.getOrDefault(feature, true);
    }

    public static synchronized void set(Feature feature, boolean on) {
        ON.put(feature, on);
    }

    // all the gameplay switches, by key (to send them)
    public static synchronized Map<String, Boolean> snapshot() {
        Map<String, Boolean> all = new LinkedHashMap<>();
        for (Feature feature : Feature.values()) {
            all.put(feature.key(), on(feature));
        }
        return all;
    }

    // the switches as sent (by key)
    public static synchronized void apply(Map<String, Boolean> all) {
        all.forEach((key, on) -> {
            Feature feature = Feature.byKey(key);
            if (feature != null) {
                ON.put(feature, on);
            }
        });
    }
}
