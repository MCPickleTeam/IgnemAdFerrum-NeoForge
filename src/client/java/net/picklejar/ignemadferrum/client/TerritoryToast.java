package net.picklejar.ignemadferrum.client;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * A note of paper that slides in at the right side of the screen when the player sets foot in a territory for the
 * first time: "New territory on the map" in oxblood over the territory's name in ink. Several in a row wait their turn.
 */
public final class TerritoryToast {
    private static final long SHOW_MS = 5000;
    private static final long SLIDE_MS = 350;
    private static final int TOP = 36;

    private static final ArrayDeque<String> queue = new ArrayDeque<>();
    private static String current;
    private static long shownAt;

    private TerritoryToast() {
    }

    public static void show(String territory) {
        queue.add(territory);
    }

    static boolean showing() {
        return current != null || !queue.isEmpty();
    }

    public static void render(GuiGraphicsExtractor graphics) {
        long now = System.currentTimeMillis();
        if (current != null && now - shownAt > SHOW_MS) {
            current = null;
        }
        if (current == null) {
            current = queue.poll();
            shownAt = now;
            if (current == null) {
                return;
            }
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui) {
            return;
        }
        Font font = minecraft.font;
        String heading = Component.translatable("toast.iaf.territory").getString();
        int width = Math.max(font.width(heading), font.width(current)) + 20;
        int height = 30;
        long age = now - shownAt;
        double slide = Math.min(1.0, Math.min(age, SHOW_MS - age) / (double) SLIDE_MS);
        slide = slide * slide * (3 - 2 * slide);
        int screenWidth = graphics.guiWidth();
        int x = screenWidth - (int) Math.round((width + 8) * slide);
        int y = TOP;
        PaperUi.note(graphics, x, y, x + width, y + height);
        graphics.fill(x + 3, y + 3, x + width - 3, y + 4, PaperUi.faded(0x50));
        graphics.text(font, heading, x + 10, y + 6, PaperUi.accent(), false);
        graphics.text(font, current, x + 10, y + 17, PaperUi.ink(), false);
        PaperUi.diamond(graphics, x + 5, y + 10, PaperUi.accent());
    }
}
