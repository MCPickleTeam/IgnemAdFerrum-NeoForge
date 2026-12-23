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

public final class PaperUi {
    private static final Map<String, String> sheetKeys = new HashMap<>();
    private static final Map<String, DynamicTexture> sheets = new HashMap<>();

    private PaperUi() {
    }

    public static void sheet(GuiGraphicsExtractor graphics, String name, int left, int top, int right, int bottom) {
        CloudyClouds.Theme style = CloudyClouds.theme();
        int pad = 12;
        int w = right - left + 2 * pad;
        int h = bottom - top + 2 * pad;
        if (w <= 0 || h <= 0) {
            return;
        }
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

    public static void draw(GuiGraphicsExtractor graphics, AbstractTexture texture, int x, int y, int w, int h) {
        if (texture == null) {
            return;
        }
        graphics.blit(texture.getTextureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST),
                x, y, x + w, y + h, 0.0F, 1.0F, 0.0F, 1.0F);
    }

    public static int[] band(CloudyClouds.Theme style) {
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
        } catch (IOException | RuntimeException exception) {
            IgnemAdFerrum.LOGGER.warn("Couldnt read the paper edge of " + style.name().toLowerCase() + ": " + exception);
        }
        return null;
    }

    public static int ink() {
        return 0xFF000000 | CloudyClouds.theme().ink;
    }

    public static int accent() {
        return 0xFF000000 | CloudyClouds.theme().accent;
    }

    public static int faded(int alpha) {
        return (alpha << 24) | CloudyClouds.theme().ink;
    }

    public static void heading(GuiGraphicsExtractor graphics, Font font, String text, int centreX, int y,
                               int left, int right) {
        int width = font.width(text);
        graphics.text(font, text, centreX - width / 2, y, accent(), false);
        graphics.fill(left, y + 4, centreX - width / 2 - 8, y + 5, ink());
        graphics.fill(centreX + width / 2 + 8, y + 4, right, y + 5, ink());
    }

    public static void note(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        CloudyClouds.Theme style = CloudyClouds.theme();
        graphics.fill(left + 2, top + 2, right + 2, bottom + 2, 0x50000000);
        graphics.fill(left, top, right, bottom, 0xFF000000 | lighten(style.paper, 0.35));
        graphics.outline(left, top, right - left, bottom - top, ink());
    }

    private static final Identifier LEATHER = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/book/leather.png");
    private static final Identifier GRAIN = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/book/grain.png");

    private static void tile(GuiGraphicsExtractor graphics, Identifier texture, int left, int top, int right, int bottom) {
        for (int y = top; y < bottom; y += 64) {
            for (int x = left; x < right; x += 64) {
                int w = Math.min(64, right - x);
                int h = Math.min(64, bottom - y);
                graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, w, h, 64, 64);
            }
        }
    }

    public static void book(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        CloudyClouds.Theme style = CloudyClouds.theme();
        graphics.fill(left - 9, top - 6, right + 11, bottom + 10, 0x60000000);
        tile(graphics, LEATHER, left - 10, top - 10, right + 10, bottom + 8);
        graphics.outline(left - 10, top - 10, right - left + 20, bottom - top + 18, 0xFF24150D);
        graphics.outline(left - 7, top - 7, right - left + 14, bottom - top + 12, 0x60D9B44A);
        int edge = 0xFF000000 | darken(style.paper, 0.18);
        graphics.fill(left - 2, top - 1, right + 2, bottom + 4, edge);
        for (int i = 0; i < 3; i++) {
            graphics.fill(left - 1, bottom + 1 + i, right + 1, bottom + 2 + i, 0xFF000000 | (i % 2 == 0 ? lighten(style.paper, 0.15) : darken(style.paper, 0.1)));
        }
        graphics.fill(left, top, right, bottom, 0xFF000000 | style.paper);
        tile(graphics, GRAIN, left, top, right, bottom);
        int middle = (left + right) / 2;
        for (int i = 0; i < 10; i++) {
            int alpha = (10 - i) * 7 << 24;
            graphics.fill(middle - i - 1, top, middle - i, bottom, alpha);
            graphics.fill(middle + i, top, middle + i + 1, bottom, alpha);
        }
        graphics.fill(middle - 1, top - 1, middle + 1, bottom + 3, 0xFF000000 | darken(style.paper, 0.45));
    }

    public static void pageFrame(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.outline(left, top, right - left, bottom - top, faded(0xC0));
        graphics.outline(left + 2, top + 2, right - left - 4, bottom - top - 4, (0x90 << 24) | CloudyClouds.theme().accent);
        int[][] corners = {{left + 1, top + 1}, {right - 2, top + 1}, {left + 1, bottom - 2}, {right - 2, bottom - 2}};
        for (int[] corner : corners) {
            diamond(graphics, corner[0], corner[1], accent());
            graphics.fill(corner[0] - 4, corner[1], corner[0] - 3, corner[1] + 1, ink());
            graphics.fill(corner[0] + 4, corner[1], corner[0] + 5, corner[1] + 1, ink());
            graphics.fill(corner[0], corner[1] - 4, corner[0] + 1, corner[1] - 3, ink());
            graphics.fill(corner[0], corner[1] + 4, corner[0] + 1, corner[1] + 5, ink());
        }
        diamond(graphics, (left + right) / 2, top + 1, accent());
        diamond(graphics, (left + right) / 2, bottom - 2, accent());
    }

    public static void initial(GuiGraphicsExtractor graphics, Font font, String letter, int x, int y, int size) {
        CloudyClouds.Theme style = CloudyClouds.theme();
        graphics.fill(x, y, x + size, y + size, 0xFF000000 | lighten(style.paper, 0.2));
        graphics.fill(x + 2, y + 2, x + size - 2, y + size - 2, (0x30 << 24) | style.accent);
        graphics.outline(x, y, size, size, ink());
        graphics.outline(x + 2, y + 2, size - 4, size - 4, accent());
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + size / 2.0F, y + size / 2.0F);
        graphics.pose().scale(2.0F, 2.0F);
        graphics.text(font, letter, -font.width(letter) / 2, -font.lineHeight / 2 + 1, accent(), false);
        graphics.pose().popMatrix();
        diamond(graphics, x + 4, y + size - 5, ink());
        diamond(graphics, x + size - 5, y + 4, ink());
    }

    public static int darken(int rgb, double t) {
        int r = (int) (((rgb >> 16) & 0xFF) * (1 - t));
        int g = (int) (((rgb >> 8) & 0xFF) * (1 - t));
        int b = (int) ((rgb & 0xFF) * (1 - t));
        return (r << 16) | (g << 8) | b;
    }

    public static void band(GuiGraphicsExtractor graphics, int left, int right, int y) {
        graphics.fill(left, y, right, y + 1, ink());
        graphics.fill(left, y + 8, right, y + 9, ink());
        graphics.fill(left + 1, y + 2, right - 1, y + 7, (0x40 << 24) | CloudyClouds.theme().accent);
        int count = Math.max(1, (right - left) / 14);
        int step = (right - left) / count;
        for (int i = 0; i < count; i++) {
            int x = left + step / 2 + i * step;
            diamond(graphics, x, y + 4, accent());
            graphics.fill(x - 1, y + 3, x + 2, y + 6, accent());
            if (i + 1 < count) {
                graphics.fill(x + step / 2 - 1, y + 4, x + step / 2 + 1, y + 5, ink());
            }
        }
    }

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
