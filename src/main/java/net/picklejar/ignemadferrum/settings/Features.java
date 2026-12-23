package net.picklejar.ignemadferrum.settings;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class Features {
    public enum Feature {
        STAMINA,
        WOUNDS,
        SOILING,
        CARRYING,
        SKILLS,
        KNOWLEDGE,
        SMITHING_AIM,
        SMITHING_HEAT,
        COMBAT,
        DIRECTIONAL_COMBAT,
        BODY_AIM,
        LAYER_RULES,
        MAP_FOG,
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

    public static volatile boolean smoke = true;

    private Features() {
    }

    public static boolean on(Feature feature) {
        if ((feature == Feature.STAMINA || feature == Feature.DIRECTIONAL_COMBAT || feature == Feature.BODY_AIM)
                && !ON.getOrDefault(Feature.COMBAT, true)) {
            return false;
        }
        return ON.getOrDefault(feature, true);
    }

    public static synchronized void set(Feature feature, boolean on) {
        ON.put(feature, on);
    }

    public static synchronized Map<String, Boolean> snapshot() {
        Map<String, Boolean> all = new LinkedHashMap<>();
        for (Feature feature : Feature.values()) {
            all.put(feature.key(), on(feature));
        }
        return all;
    }

    public static synchronized void apply(Map<String, Boolean> all) {
        all.forEach((key, on) -> {
            Feature feature = Feature.byKey(key);
            if (feature != null) {
                ON.put(feature, on);
            }
        });
    }
}
