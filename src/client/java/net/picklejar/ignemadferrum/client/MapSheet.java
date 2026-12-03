package net.picklejar.ignemadferrum.client;

/**
 * The paper sheet the world map is drawn on, as it lies on the table: a rectangle of paper whose four sides are
 * torn (each side copies the torn edge of the style's edge band, turned to face outwards, the corners split on the
 * diagonal), with a soft shadow on the table below and to the right.
 */
public final class MapSheet {
    public static final int BAND_WIDTH = 128;
    public static final int BAND_HEIGHT = 48;
    /** The band row that lies on the sheet's edge line; rows above it tear away outwards. */
    private static final int EDGE_ROW = 10;
    /** Band rows used: the torn edge and a strip of paper below it (the band's lower part is not used). */
    private static final int BAND_ROWS = 24;
    private static final int SHADOW_OFFSET = 3;
    private static final int SHADOW_ALPHA = 0x70;

    private MapSheet() {
    }

    /**
     * Paints the sheet into a {@code width} by {@code height} ARGB image (transparent around it): its edge lines are
     * {@code left}, {@code top}, {@code right}, {@code bottom}; {@code band} is the style's 128x48 edge band (ARGB) and
     * {@code paper} the paper colour (RGB) of its inside.
     */
    public static int[] paint(int width, int height, int left, int top, int right, int bottom, int[] band, int paper) {
        return paint(width, height, left, top, right, bottom, band, paper, 1);
    }

    /**
     * As above, with the band drawn {@code scale} image pixels per band pixel (so the sheet can be painted at the
     * screen's own resolution while its torn edge keeps a sensible size).
     */
    public static int[] paint(int width, int height, int left, int top, int right, int bottom, int[] band, int paper,
                              int scale) {
        int[] image = new int[width * height];
        int reach = EDGE_ROW * scale;
        for (int y = Math.max(0, top - reach); y < Math.min(height, bottom + reach); y++) {
            for (int x = Math.max(0, left - reach); x < Math.min(width, right + reach); x++) {
                int dTop = y - top;
                int dBottom = bottom - 1 - y;
                int dLeft = x - left;
                int dRight = right - 1 - x;
                int depth = Math.min(Math.min(dTop, dBottom), Math.min(dLeft, dRight));
                int row = Math.floorDiv(depth, scale) + EDGE_ROW;
                int colour;
                if (row < 0) {
                    continue;
                } else if (row >= BAND_ROWS || band == null) {
                    colour = depth >= 0 ? paperAt(x, y, paper) : 0;
                } else {
                    // the side this pixel belongs to, and how far along it (each side reads the band its own way)
                    int along;
                    if (depth == dTop) {
                        along = x - left;
                    } else if (depth == dBottom) {
                        along = right - x + 37;
                    } else if (depth == dLeft) {
                        along = bottom - y + 71;
                    } else {
                        along = y - top + 101;
                    }
                    colour = band[row * BAND_WIDTH + Math.floorMod(Math.floorDiv(along, scale), BAND_WIDTH)];
                }
                image[y * width + x] = colour;
            }
        }
        // shadow on the table, where the sheet does not cover it
        for (int y = height - 1; y >= 0; y--) {
            for (int x = width - 1; x >= 0; x--) {
                int i = y * width + x;
                if ((image[i] >>> 24) != 0) {
                    continue;
                }
                int sx = x - SHADOW_OFFSET * scale;
                int sy = y - SHADOW_OFFSET * scale;
                if (sx >= 0 && sy >= 0 && (image[sy * width + sx] >>> 24) == 0xFF) {
                    image[i] = SHADOW_ALPHA << 24;
                }
            }
        }
        return image;
    }

    /** Paper with a fine grain and a faint large-scale stain. */
    private static int paperAt(int x, int y, int paper) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        int grain = (int) ((h & 7) - 3);
        int stain = (int) Math.round((Math.sin(x * 0.037 + Math.sin(y * 0.021) * 2.0) + Math.sin(y * 0.029 - x * 0.011)) * 2.5);
        int d = grain + stain;
        int r = Math.clamp(((paper >> 16) & 0xFF) + d, 0, 255);
        int g = Math.clamp(((paper >> 8) & 0xFF) + d, 0, 255);
        int b = Math.clamp((paper & 0xFF) + d - 1, 0, 255);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
