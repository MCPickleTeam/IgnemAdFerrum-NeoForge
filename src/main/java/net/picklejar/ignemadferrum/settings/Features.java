package net.picklejar.ignemadferrum.settings;

import java.util.Collections;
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

    private static volatile Map<Feature, Boolean> chosen = Map.of();

    public static volatile boolean smoke = true;

    private Features() {
    }

    public static boolean on(Feature feature) {
        return chosen(feature) && available(feature);
    }

    public static boolean chosen(Feature feature) {
        return chosen.getOrDefault(feature, true);
    }

    public static boolean available(Feature feature) {
        return switch (feature) {
            case STAMINA, DIRECTIONAL_COMBAT, BODY_AIM -> chosen(Feature.COMBAT);
            default -> true;
        };
    }

    public static synchronized void set(Feature feature, boolean on) {
        Map<Feature, Boolean> next = new EnumMap<>(Feature.class);
        next.putAll(chosen);
        next.put(feature, on);
        chosen = Collections.unmodifiableMap(next);
    }

    public static synchronized Map<String, Boolean> snapshot() {
        Map<String, Boolean> all = new LinkedHashMap<>();
        for (Feature feature : Feature.values()) {
            all.put(feature.key(), chosen(feature));
        }
        return all;
    }

    public static synchronized void apply(Map<String, Boolean> all) {
        Map<Feature, Boolean> next = new EnumMap<>(Feature.class);
        all.forEach((key, on) -> {
            Feature feature = Feature.byKey(key);
            if (feature != null && on != null) {
                next.put(feature, on);
            }
        });
        chosen = Collections.unmodifiableMap(next);
    }
}
