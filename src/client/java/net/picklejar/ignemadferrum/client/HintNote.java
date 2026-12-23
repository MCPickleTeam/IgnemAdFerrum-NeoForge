package net.picklejar.ignemadferrum.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.client.smithing.StationView;
import net.picklejar.ignemadferrum.network.HintsS2C;

public final class HintNote {
    private static final int WIDTH = 176;
    private static final int PAD = 9;
    private static final int LINE = 10;
    private static final int TOP = 36;
    private static final long SLIDE_MS = 350;
    private static final long PAUSE_MS = 1500;

    private static final List<HintsS2C.Hint> SEEN = new ArrayList<>();
    private static final ArrayDeque<HintsS2C.Hint> WAITING = new ArrayDeque<>();
    private static HintsS2C.Hint current;
    private static long age;
    private static long last;
    private static long life;
    private static long pause;

    private HintNote() {
    }

    public static void install() {
        HintsS2C.clientHandler = packet -> {
            ClientSettings.load();
            if (!packet.fresh()) {
                SEEN.clear();
            }
            SEEN.addAll(packet.hints());
            if (packet.fresh() && ClientSettings.showHints) {
                WAITING.addAll(packet.hints());
            }
        };
    }

    public static void clear() {
        SEEN.clear();
        WAITING.clear();
        current = null;
    }

    static List<HintsS2C.Hint> seen() {
        return SEEN;
    }

    static void turn(boolean on) {
        ClientSettings.showHints = on;
        ClientSettings.save();
        if (!on) {
            WAITING.clear();
            current = null;
        }
    }

    public static String takeChapter() {
        if (current == null) {
            return null;
        }
        String chapter = current.chapter();
        current = null;
        pause = PAUSE_MS;
        return chapter;
    }

    private static String hintText() {
        String text = KeyNames.fill(InfoChapters.page(current.chapter(), current.page()).text());
        int end = text.indexOf('\n');
        return end < 0 ? text : text.substring(0, end);
    }

    public static boolean dismiss() {
        if (current == null) {
            return false;
        }
        age = Math.max(age, life - SLIDE_MS);
        return true;
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        long passed = Math.min(now - last, 100);
        last = now;
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.screen != null || StationView.working()
                || minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }
        if (current == null) {
            pause -= passed;
            if (pause > 0 || WAITING.isEmpty() || TerritoryToast.showing()) {
                return;
            }
            current = WAITING.poll();
            if (InfoChapters.page(current.chapter(), current.page()) == null) {
                current = null;
                return;
            }
            age = 0;
            life = 6000 + 45L * hintText().length();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.6F));
        }
        age += passed;
        if (age >= life) {
            current = null;
            pause = PAUSE_MS;
            return;
        }
        Font font = minecraft.font;
        List<FormattedCharSequence> title = font.split(Component.translatable(InfoChapters.get(current.chapter()).title()), WIDTH - 2 * PAD - 8);
        List<FormattedCharSequence> text = font.split(Component.literal(hintText()), WIDTH - 2 * PAD);
        Component hide = KeyNames.of(IgnemAdFerrumClient.SHOW_QUEST_KEY);
        List<FormattedCharSequence> foot = font.split(Component.translatable("hint.iaf.more", KeyNames.of(IgnemAdFerrumClient.OPEN_MENU_KEY), hide), WIDTH - 2 * PAD);
        int height = 2 * PAD - 2 + (title.size() + text.size() + foot.size()) * LINE + 9;

        int guiScale = Math.max(1, (int) minecraft.getWindow().getGuiScale());
        float scale = (guiScale <= 2 ? guiScale : Math.round(guiScale * 0.7F)) / (float) guiScale;
        double slide = Math.clamp(Math.min(age, life - age) / (double) SLIDE_MS, 0.0, 1.0);
        slide = slide * slide * (3 - 2 * slide);
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) (graphics.guiWidth() - (WIDTH + 8) * scale * slide), TOP);
        graphics.pose().scale(scale, scale);
        PaperUi.note(graphics, 0, 0, WIDTH, height);
        int y = PAD;
        PaperUi.diamond(graphics, PAD + 2, y + 3, PaperUi.accent());
        y = lines(graphics, font, title, PAD + 8, y, PaperUi.accent());
        graphics.fill(PAD, y + 1, WIDTH - PAD, y + 2, PaperUi.faded(0x50));
        y = lines(graphics, font, text, PAD, y + 5, PaperUi.ink());
        lines(graphics, font, foot, PAD, y + 4, PaperUi.faded(0xA0));
        graphics.pose().popMatrix();
    }

    private static int lines(GuiGraphicsExtractor graphics, Font font, List<FormattedCharSequence> lines, int x, int y, int colour) {
        for (FormattedCharSequence line : lines) {
            graphics.text(font, line, x, y, colour, false);
            y += LINE;
        }
        return y;
    }
}
