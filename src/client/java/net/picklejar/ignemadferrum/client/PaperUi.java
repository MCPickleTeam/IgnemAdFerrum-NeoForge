package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * The look shared by the mod's screens: torn paper sheets in the player's paper style (parchment, ash or blood),
 * ink text, oxblood headings between ink rules, small paper notes and ink diamonds.
 */
public final class PaperUi {
    private static final Map<String, String> sheetKeys = new HashMap<>();
    private static final Map<String, DynamicTexture> sheets = new HashMap<>();

    private PaperUi() {
    }

    // draws a torn sheet whose edge lines are left, top, right, bottom (screen
    // coordinates); name names its cached texture (one per screen)
    public static void sheet(GuiGraphicsExtractor graphics, String name, int left, int top, int right, int bottom) {
        MapFog.Theme style = MapFog.theme();
        int pad = 12;
        int w = right - left + 2 * pad;
        int h = bottom - top + 2 * pad;
        if (w <= 0 || h <= 0) {
            return;
        }
        // painted at the screen's own resolution (not in GUI pixels), so the paper and its torn edge stay fine
        int scale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
        int bandScale = Math.max(1, scale / 2);
        int sw = w * scale;
        int sh = h * scale;
        Identifier texture = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "dynamic/sheet_" + name);
        String key = sw + "x" + sh + ":" + style;
        if (!key.equals(sheetKeys.get(name)) || !sheets.containsKey(name)) {
            int p = pad * scale;
            int[] pixels = MapSheet.paint(sw, sh, p, p, sw - p, sh - p, band(style), style.paper, bandScale);
            NativeImage image = new NativeImage(sw, sh, false);
            for (int y = 0; y < sh; y++) {
                for (int x = 0; x < sw; x++) {
                    image.setPixel(x, y, pixels[y * sw + x]);
                }
            }
            DynamicTexture dynamic = new DynamicTexture(() -> "IAF paper sheet " + name, image);
            Minecraft.getInstance().getTextureManager().register(texture, dynamic);
            sheets.put(name, dynamic);
            sheetKeys.put(name, key);
        }
        draw(graphics, sheets.get(name), left - pad, top - pad, w, h);
    }

    // draws a whole texture into a GUI rectangle, pixel for pixel (the texture-view blit takes the corners)
    public static void draw(GuiGraphicsExtractor graphics, AbstractTexture texture, int x, int y, int w, int h) {
        if (texture == null) {
            return;
        }
        graphics.blit(texture.getTextureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST),
                x, y, x + w, y + h, 0.0F, 1.0F, 0.0F, 1.0F);
    }


    // the torn edge band of a paper style (ARGB, 128x48), or null if it can not be read
    public static int[] band(MapFog.Theme style) {
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(
                    IgnemAdFerrum.MODID, "textures/gui/map/edge_band_" + style.name().toLowerCase() + ".png"));
            if (resource.isPresent()) {
                try (InputStream input = resource.get().open(); NativeImage image = NativeImage.read(input)) {
                    if (image.getWidth() == MapSheet.BAND_WIDTH && image.getHeight() == MapSheet.BAND_HEIGHT) {
                        return image.getPixels();
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // a plain sheet then
        }
        return null;
    }

    public static int ink() {
        return 0xFF000000 | MapFog.theme().ink;
    }

    public static int accent() {
        return 0xFF000000 | MapFog.theme().accent;
    }

    public static int faded(int alpha) {
        return (alpha << 24) | MapFog.theme().ink;
    }

    // a heading in oxblood, centred on centreX, with ink rules from left and to right
    public static void heading(GuiGraphicsExtractor graphics, Font font, String text, int centreX, int y,
                               int left, int right) {
        int width = font.width(text);
        graphics.text(font, text, centreX - width / 2, y, accent(), false);
        graphics.fill(left, y + 4, centreX - width / 2 - 8, y + 5, ink());
        graphics.fill(centreX + width / 2 + 8, y + 4, right, y + 5, ink());
    }

    // a small note of lighter paper with an ink border and a shadow
    public static void note(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        MapFog.Theme style = MapFog.theme();
        graphics.fill(left + 2, top + 2, right + 2, bottom + 2, 0x50000000);
        graphics.fill(left, top, right, bottom, 0xFF000000 | lighten(style.paper, 0.35));
        graphics.outline(left, top, right - left, bottom - top, ink());
    }

    public static void book(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        MapFog.Theme style = MapFog.theme();
        int cover = 0xFF000000 | darken(style.accent, 0.55);
        graphics.fill(left - 7, top - 6, right + 7, bottom + 8, 0x60000000);
        graphics.fill(left - 8, top - 8, right + 8, bottom + 7, cover);
        graphics.outline(left - 8, top - 8, right - left + 16, bottom - top + 15, 0xFF000000 | darken(style.accent, 0.75));
        int edge = 0xFF000000 | darken(style.paper, 0.18);
        graphics.fill(left - 2, top - 1, right + 2, bottom + 3, edge);
        graphics.fill(left - 1, top - 1, right + 1, bottom + 2, 0xFF000000 | lighten(style.paper, 0.1));
        graphics.fill(left, top, right, bottom, 0xFF000000 | style.paper);
        int middle = (left + right) / 2;
        for (int i = 0; i < 10; i++) {
            int alpha = (10 - i) * 7 << 24;
            graphics.fill(middle - i - 1, top, middle - i, bottom, alpha);
            graphics.fill(middle + i, top, middle + i + 1, bottom, alpha);
        }
        graphics.fill(middle - 1, top - 1, middle + 1, bottom + 3, 0xFF000000 | darken(style.paper, 0.45));
    }

    public static int darken(int rgb, double t) {
        int r = (int) (((rgb >> 16) & 0xFF) * (1 - t));
        int g = (int) (((rgb >> 8) & 0xFF) * (1 - t));
        int b = (int) ((rgb & 0xFF) * (1 - t));
        return (r << 16) | (g << 8) | b;
    }

    // a small ink diamond centred on (x, y)
    public static void diamond(GuiGraphicsExtractor graphics, int x, int y, int colour) {
        graphics.fill(x, y - 2, x + 1, y + 3, colour);
        graphics.fill(x - 1, y - 1, x + 2, y + 2, colour);
        graphics.fill(x - 2, y, x + 3, y + 1, colour);
    }

    public static int lighten(int rgb, double t) {
        int r = (int) (((rgb >> 16) & 0xFF) + (255 - ((rgb >> 16) & 0xFF)) * t);
        int g = (int) (((rgb >> 8) & 0xFF) + (255 - ((rgb >> 8) & 0xFF)) * t);
        int b = (int) ((rgb & 0xFF) + (255 - (rgb & 0xFF)) * t);
        return (r << 16) | (g << 8) | b;
    }
}
