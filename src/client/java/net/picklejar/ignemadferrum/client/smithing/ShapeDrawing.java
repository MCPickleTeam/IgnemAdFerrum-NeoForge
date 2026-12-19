package net.picklejar.ignemadferrum.client.smithing;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.picklejar.ignemadferrum.client.PaperUi;
import net.picklejar.ignemadferrum.smithing.Shaping;

public final class ShapeDrawing {
    public static final int SIDE_BY_SIDE = 40;
    public static final int STACKED = 70;

    private ShapeDrawing() {
    }

    public static Map<String, Float> middle(Map<String, float[]> target) {
        Map<String, Float> found = new HashMap<>();
        target.forEach((key, range) -> found.put(key, (range[0] + range[1]) / 2));
        return found;
    }

    public static void draw(GuiGraphicsExtractor graphics, Font font, Map<String, Float> values, Map<String, Float> target,
            int x, int y, boolean stacked) {
        int sideX = stacked ? x : x + 124;
        int sideY = stacked ? y + 36 : y;
        graphics.text(font, Component.translatable("smithing.iaf.view_top"), x, y, PaperUi.faded(0xA0), false);
        graphics.text(font, Component.translatable("smithing.iaf.view_side"), sideX, sideY, PaperUi.faded(0xA0), false);
        if (target != null) {
            outline(graphics, target, x, y + 24, true, 0xFF3A6B2A);
            outline(graphics, target, sideX, sideY + 22, false, 0xFF3A6B2A);
        }
        piece(graphics, values, x, y + 24, true);
        piece(graphics, values, sideX, sideY + 22, false);
    }

    public static int ranges(GuiGraphicsExtractor graphics, Font font, Map<String, float[]> target, int x, int y) {
        for (String value : Shaping.VALUES) {
            float[] range = target.get(value);
            if (range == null || range[0] <= 0 && range[1] >= 100) {
                continue;
            }
            graphics.text(font, Component.translatable("smithing.iaf.value." + value).append(" " + Math.round(range[0]) + "–" + Math.round(range[1])),
                    x, y, PaperUi.ink(), false);
            y += 10;
        }
        return y;
    }

    public static int columns(GuiGraphicsExtractor graphics, Font font, Map<String, float[]> target, int x, int y, int width) {
        int n = 0;
        for (String value : Shaping.VALUES) {
            float[] range = target.get(value);
            if (range == null || range[0] <= 0 && range[1] >= 100) {
                continue;
            }
            graphics.text(font, Component.translatable("smithing.iaf.value." + value).append(" " + Math.round(range[0]) + "–" + Math.round(range[1])),
                    x + (n % 2) * (width / 2), y + (n / 2) * 10, PaperUi.ink(), false);
            n++;
        }
        return y + (n + 1) / 2 * 10;
    }

    public static int rangeLines(Map<String, float[]> target) {
        int lines = 0;
        for (String value : Shaping.VALUES) {
            float[] range = target.get(value);
            if (range != null && !(range[0] <= 0 && range[1] >= 100)) {
                lines++;
            }
        }
        return lines;
    }

    private static int[] column(Map<String, Float> v, int i, boolean top) {
        int length = 8 + Math.round(v.getOrDefault("length", 0F) * 1.1F);
        int across = top ? 3 + Math.round(v.getOrDefault("width", 0F) * 0.2F) : 2 + Math.round(v.getOrDefault("thickness", 0F) * 0.2F);
        int point = Math.round(v.getOrDefault("point", 0F) * 0.25F);
        int left = length - i;
        int size = point > 0 && left <= point ? Math.max(1, across * left / (point + 1)) : across;
        return new int[] {length, size};
    }

    private static void piece(GuiGraphicsExtractor graphics, Map<String, Float> v, int x, int mid, boolean top) {
        int length = column(v, 0, top)[0];
        int edge = Math.round(v.getOrDefault("edge", 0F) * 0.08F);
        for (int i = 0; i < length; i++) {
            int size = column(v, i, top)[1];
            int from = mid - size / 2;
            graphics.fill(x + i, from, x + i + 1, from + size, 0xFF2A2622);
            if (size > 2) {
                graphics.fill(x + i, from + 1, x + i + 1, from + size - 1, 0xFF8A8580);
            }
            if (top && edge > 0 && size > 2) {
                graphics.fill(x + i, from + size - 1 - Math.min(edge, size - 2), x + i + 1, from + size - 1, 0xFFD8D4CC);
            }
            if (!top && edge > 0 && size > 2) {
                graphics.fill(x + i, from + size - 1, x + i + 1, from + size, 0xFFD8D4CC);
            }
        }
    }

    private static void outline(GuiGraphicsExtractor graphics, Map<String, Float> v, int x, int mid, boolean top, int colour) {
        int length = column(v, 0, top)[0];
        for (int i = 0; i < length; i++) {
            int size = column(v, i, top)[1] + 4;
            int from = mid - size / 2;
            graphics.fill(x + i, from, x + i + 1, from + 1, colour);
            graphics.fill(x + i, from + size - 1, x + i + 1, from + size, colour);
        }
        graphics.fill(x + length, mid - 3, x + length + 1, mid + 3, colour);
    }
}
