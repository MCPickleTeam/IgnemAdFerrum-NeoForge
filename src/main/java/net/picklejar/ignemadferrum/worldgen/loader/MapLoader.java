package net.picklejar.ignemadferrum.worldgen.loader;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Loads PNG map images from the resource manager.
 *
 * <p>This class bridges the gap between Minecraft's resource system and the
 * common module's map data format. It reads PNG files and converts them to
 * int[] pixel arrays (ARGB format) for use by LayerPipeline.
 */
public class MapLoader {
    private static final Logger LOGGER = Logger.getLogger(MapLoader.class.getName());

    private MapLoader() {
        // Utility class
    }

    /**
     * Result of loading a map image.
     */
    public record MapData(
            int[] pixels,
            int width,
            int height
    ) {
        /**
         * Gets the ARGB color at the given pixel coordinates.
         *
         * @param x the X coordinate
         * @param y the Y coordinate
         * @return the ARGB color int, or 0 if out of bounds
         */
        public int getPixel(int x, int y) {
            if (x < 0 || x >= width || y < 0 || y >= height) {
                return 0;
            }
            return pixels[y * width + x];
        }
    }

    /**
     * Loads a PNG map from the resource manager.
     *
     * @param manager the resource manager
     * @param mapId   the resource identifier (e.g., "iaf:maps/TerralBiomepackMap3.png")
     * @return the map data with pixels, width, and height
     * @throws IOException if the map cannot be loaded
     */
    public static MapData load(ResourceManager manager, Identifier mapId) throws IOException {
        var resourceOpt = manager.getResource(mapId);
        if (resourceOpt.isEmpty()) {
            throw new IOException("Map resource not found: " + mapId);
        }

        try (InputStream is = resourceOpt.get().open()) {
            BufferedImage image = javax.imageio.ImageIO.read(is);
            if (image == null) {
                throw new IOException("Failed to decode PNG: " + mapId);
            }

            int width = image.getWidth();
            int height = image.getHeight();
            int[] pixels = new int[width * height];

            // Read pixels in ARGB format
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    pixels[y * width + x] = image.getRGB(x, y);
                }
            }

            LOGGER.info(() -> "Loaded map " + mapId + " (" + width + "x" + height + ")");
            return new MapData(pixels, width, height);
        }
    }

    /**
     * Validates that a map resource exists and is readable.
     *
     * @param manager the resource manager
     * @param mapId   the resource identifier
     * @return a list of validation errors, empty if valid
     */
    public static List<String> validate(ResourceManager manager, Identifier mapId) {
        List<String> errors = new ArrayList<>();

        var resourceOpt = manager.getResource(mapId);
        if (resourceOpt.isEmpty()) {
            errors.add("Map resource not found: " + mapId);
            return errors;
        }

        try (InputStream is = resourceOpt.get().open()) {
            BufferedImage image = javax.imageio.ImageIO.read(is);
            if (image == null) {
                errors.add("Failed to decode PNG: " + mapId);
            } else {
                int width = image.getWidth();
                int height = image.getHeight();
                if (width < 16 || height < 16) {
                    errors.add("Map too small: " + width + "x" + height + " (minimum 16x16)");
                }
                if (width > 8192 || height > 8192) {
                    errors.add("Map too large: " + width + "x" + height + " (maximum 8192x8192)");
                }
            }
        } catch (IOException e) {
            errors.add("Error reading map: " + e.getMessage());
        }

        return errors;
    }
}
