package net.picklejar.ignemadferrum.client;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class TerritoryToast {
    private static final long SHOW_MS = 5000;
    private static final long SLIDE_MS = 350;
    private static final int TOP = 36;

    private record Note(Notices kind, String heading, String text, net.minecraft.world.item.ItemStack icon) {
    }

    private static final ArrayDeque<Note> queue = new ArrayDeque<>();
    private static Note current;
    private static long shownAt;

    private TerritoryToast() {
    }

    public static void show(Notices kind, String text) {
        show(kind, Component.translatable("toast.iaf." + kind.name().toLowerCase(java.util.Locale.ROOT)).getString(), text,
                net.minecraft.world.item.ItemStack.EMPTY);
    }

    public static void show(Notices kind, String heading, String text, net.minecraft.world.item.ItemStack icon) {
        if (kind.on()) {
            queue.add(new Note(kind, heading, text, icon));
        }
    }

    static void silence() {
        queue.removeIf(note -> !note.kind().on());
        if (current != null && !current.kind().on()) {
            current = null;
        }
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
        String heading = current.heading();
        String text = current.text();
        int pad = current.icon().isEmpty() ? 0 : 20;
        int width = Math.max(font.width(heading), font.width(text)) + 20 + pad;
        int height = 30;
        long age = now - shownAt;
        double slide = Math.min(1.0, Math.min(age, SHOW_MS - age) / (double) SLIDE_MS);
        slide = slide * slide * (3 - 2 * slide);
        int screenWidth = graphics.guiWidth();
        int x = screenWidth - (int) Math.round((width + 8) * slide);
        int y = TOP;
        PaperUi.note(graphics, x, y, x + width, y + height);
        graphics.fill(x + 3, y + 3, x + width - 3, y + 4, PaperUi.faded(0x50));
        if (pad > 0) {
            graphics.item(current.icon(), x + 10, y + 7);
        }
        graphics.text(font, heading, x + 10 + pad, y + 6, PaperUi.accent(), false);
        graphics.text(font, text, x + 10 + pad, y + 17, PaperUi.ink(), false);
        PaperUi.diamond(graphics, x + 5, y + 10, PaperUi.accent());
    }
}
