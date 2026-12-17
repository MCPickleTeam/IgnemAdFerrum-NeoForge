package net.picklejar.ignemadferrum.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.picklejar.ignemadferrum.settings.Features;

/**
 * The player's own settings of the mod (this computer only): how the world map looks and what it shows. Kept in
 * {@code config/iaf-client.properties}.
 */
public final class ClientSettings {
    public static String fogTheme = "parchment";
    public static boolean sepiaMap;
    public static boolean showLabels = true;
    public static boolean showWaypoints = true;
    public static boolean showHiddenWaypoints;
    public static boolean showPlayerMarker = true;
    // the strip of how each blow went through the layers (off: the condition screen tells it)
    public static boolean showHitStrip;
    // the paper doll at the bottom left while wounded
    public static boolean showDoll = true;
    public static boolean showHints = true;
    // the look: leaning in over a station, the grade seen on things (grime, gleam), dirt and blood on what is worn, smoke
    public static boolean stationLean = true;
    public static boolean gradeLook = true;
    public static boolean wornSoiling = true;
    public static boolean smoke = true;

    private static boolean loaded;

    private ClientSettings() {
    }

    public static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Properties properties = new Properties();
        Path file = file();
        if (!Files.exists(file)) {
            // the map style used to be kept on its own
            file = file.resolveSibling("iaf-map.properties");
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException ignored) {
            return;
        }
        fogTheme = properties.getProperty("fog_theme", fogTheme);
        sepiaMap = flag(properties, "sepia_map", sepiaMap);
        showLabels = flag(properties, "show_labels", showLabels);
        showWaypoints = flag(properties, "show_waypoints", showWaypoints);
        showHiddenWaypoints = flag(properties, "show_hidden_waypoints", showHiddenWaypoints);
        showPlayerMarker = flag(properties, "show_player_marker", showPlayerMarker);
        showHitStrip = flag(properties, "show_hit_strip", showHitStrip);
        showDoll = flag(properties, "show_doll", showDoll);
        showHints = flag(properties, "show_hints", showHints);
        stationLean = flag(properties, "station_lean", stationLean);
        gradeLook = flag(properties, "grade_look", gradeLook);
        wornSoiling = flag(properties, "worn_soiling", wornSoiling);
        smoke = flag(properties, "smoke", smoke);
        Features.smoke = smoke;
    }

    public static void save() {
        Properties properties = new Properties();
        properties.setProperty("fog_theme", fogTheme);
        properties.setProperty("sepia_map", Boolean.toString(sepiaMap));
        properties.setProperty("show_labels", Boolean.toString(showLabels));
        properties.setProperty("show_waypoints", Boolean.toString(showWaypoints));
        properties.setProperty("show_hidden_waypoints", Boolean.toString(showHiddenWaypoints));
        properties.setProperty("show_player_marker", Boolean.toString(showPlayerMarker));
        properties.setProperty("show_hit_strip", Boolean.toString(showHitStrip));
        properties.setProperty("show_doll", Boolean.toString(showDoll));
        properties.setProperty("show_hints", Boolean.toString(showHints));
        properties.setProperty("station_lean", Boolean.toString(stationLean));
        properties.setProperty("grade_look", Boolean.toString(gradeLook));
        properties.setProperty("worn_soiling", Boolean.toString(wornSoiling));
        properties.setProperty("smoke", Boolean.toString(smoke));
        Features.smoke = smoke;
        try {
            Files.createDirectories(file().getParent());
            try (Writer writer = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                properties.store(writer, "Ignem Ad Ferrum: this player's settings");
            }
        } catch (IOException ignored) {
            // not remembered then
        }
    }

    private static boolean flag(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("iaf-client.properties");
    }
}
