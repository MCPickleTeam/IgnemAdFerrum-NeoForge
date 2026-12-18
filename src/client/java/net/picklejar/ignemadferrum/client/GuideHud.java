package net.picklejar.ignemadferrum.client;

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
import net.picklejar.ignemadferrum.network.GuideS2C;

public final class GuideHud {
    private static final int TOP = 14;
    private static final int WIDTH = 170;
    private static final int TEXT = 8;
    private static final int STEP = 19;
    private static final int LINE = 10;
    private static final int TITLE = 0xE8C27A;
    private static final int TODO = 0xF2E8D5;
    private static final int DONE = 0xB0A48E;
    private static final int OXBLOOD = 0xA8382C;
    private static final int VEIL = 0x140C0A;
    private static final long SHOW_MS = 7000;
    private static final long NEW_MS = 12000;
    private static final long FINISHED_MS = 3000;
    private static final long FADE_MS = 350;
    private static final long FLASH_MS = 900;

    private static GuideS2C taken = GuideS2C.NOTHING;
    private static GuideS2C.Quest quest;
    private static long[] doneAt = {};
    private static long shownAt;
    private static long until;
    private static boolean finished;
    private static boolean slept;

    private record Row(FormattedCharSequence text, int x, int y, int colour, int step, boolean first) {
    }

    private GuideHud() {
    }

    public static void clear() {
        taken = GuideS2C.NOTHING;
        slept = false;
        set(null);
    }

    private static void set(GuideS2C.Quest next) {
        quest = next;
        doneAt = new long[next == null ? 0 : next.steps().size()];
        until = 0;
        finished = false;
    }

    private static void show(long now, long ms) {
        if (now >= until) {
            shownAt = now;
        }
        until = Math.max(until, now + ms);
    }

    private static void enter(GuideS2C.Quest next, long now) {
        set(next);
        if (next != null) {
            show(now, NEW_MS);
        }
    }

    public static void toggle() {
        long now = System.currentTimeMillis();
        if (quest == null) {
            return;
        }
        if (now < until - FADE_MS) {
            until = now + FADE_MS;
        } else if (!finished) {
            show(now, SHOW_MS);
        }
    }

    private static void take(GuideS2C packet, long now) {
        taken = packet;
        if (packet.quests().isEmpty()) {
            set(null);
            return;
        }
        if (finished) {
            return;
        }
        GuideS2C.Quest current = packet.current();
        GuideS2C.Quest same = quest == null ? null : packet.quests().stream()
                .filter(each -> each.title().equals(quest.title()) && each.stage().equals(quest.stage()) && each.steps().size() == quest.steps().size())
                .findFirst().orElse(null);
        if (same == null || same != current && !same.done()) {
            enter(current, now);
            return;
        }
        boolean any = false;
        for (int i = 0; i < same.steps().size(); i++) {
            if (same.steps().get(i).done() && !quest.steps().get(i).done()) {
                doneAt[i] = now;
                any = true;
            }
        }
        quest = same;
        finished = same.done();
        if (any) {
            show(now, SHOW_MS);
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1.2F, 0.4F));
        }
        if (finished) {
            until = now + FINISHED_MS;
        }
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator()
                || minecraft.getDebugOverlay().showDebugScreen() || StationView.working()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (minecraft.screen == null) {
            if (taken != GuideS2C.shown) {
                take(GuideS2C.shown, now);
            }
            boolean sleeping = minecraft.player.isSleeping();
            if (slept && !sleeping) {
                show(now, SHOW_MS);
            }
            slept = sleeping;
        } else if (minecraft.player.isSleeping()) {
            slept = true;
        }
        if (finished && now >= until) {
            enter(taken.current(), now);
        }
        if (quest == null || now >= until) {
            return;
        }

        Font font = minecraft.font;
        List<Row> rows = new ArrayList<>();
        int y = wrap(rows, font, quest.heading(), TEXT, 6, TITLE, -1);
        int rule = y + 1;
        y += 6;
        for (int i = 0; i < quest.steps().size(); i++) {
            GuideS2C.Step step = quest.steps().get(i);
            if (step.done()) {
                continue;
            }
            y = wrap(rows, font, Component.translatable(step.text()), STEP, y, step.done() ? DONE : TODO, i) + 2;
            for (GuideS2C.Part part : step.parts()) {
                y = wrap(rows, font, Component.literal("- " + KeyNames.fill(part.text())), STEP + 6, y, part.done() ? DONE : TODO, -1) + 1;
            }
            break;
        }
        if (!finished) {
            y = wrap(rows, font, Component.translatable("guide.iaf.keys",
                    KeyNames.of(IgnemAdFerrumClient.SHOW_QUEST_KEY), KeyNames.of(IgnemAdFerrumClient.QUESTS_KEY)),
                    TEXT, y + 2, DONE, -1);
        }
        int height = y + 4;

        double seen = Math.clamp(Math.min(now - shownAt, until - now) / (double) FADE_MS, 0.0, 1.0);
        seen = seen * seen * (3 - 2 * seen);
        int guiScale = Math.max(1, (int) minecraft.getWindow().getGuiScale());
        float scale = (guiScale <= 2 ? guiScale : Math.round(guiScale * 0.6F)) / (float) guiScale;
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) (-12 * (1 - seen)), TOP);
        graphics.pose().scale(scale, scale);
        for (int x = 0; x < WIDTH; x += 2) {
            double left = Math.min(1.0, (WIDTH - x) / (WIDTH * 0.6));
            left = left * left * (3 - 2 * left) * seen;
            graphics.fill(x, 0, x + 2, height, colour(VEIL, 0.62 * left));
            graphics.fill(x, 0, x + 2, 1, colour(TITLE, 0.45 * left));
            graphics.fill(x, height - 1, x + 2, height, colour(TITLE, 0.45 * left));
            if (x >= TEXT) {
                graphics.fill(x, rule, x + 2, rule + 1, colour(OXBLOOD, left));
            }
        }
        graphics.fill(0, 0, 2, height, colour(OXBLOOD, seen));
        PaperUi.diamond(graphics, TEXT, rule, colour(TITLE, seen));
        for (Row row : rows) {
            int colour = row.colour();
            if (row.step() >= 0) {
                if (now - doneAt[row.step()] < FLASH_MS) {
                    colour = TITLE;
                }
                if (row.first()) {
                    box(graphics, TEXT, row.y(), quest.steps().get(row.step()).done(), colour(colour, seen));
                }
            }
            if (seen > 0.05) {
                graphics.text(font, row.text(), row.x(), row.y(), colour(colour, seen), true);
            }
        }
        graphics.pose().popMatrix();
    }

    private static int colour(int rgb, double alpha) {
        return (int) Math.round(255 * alpha) << 24 | rgb;
    }

    private static int wrap(List<Row> rows, Font font, Component text, int x, int y, int colour, int step) {
        boolean first = true;
        for (FormattedCharSequence line : font.split(text, WIDTH - x - 14)) {
            rows.add(new Row(line, x, y, colour, step, first));
            first = false;
            y += LINE;
        }
        return y;
    }

    static void box(GuiGraphicsExtractor graphics, int x, int y, boolean done, int colour) {
        graphics.outline(x, y, 7, 7, colour);
        if (done) {
            graphics.fill(x + 2, y + 2, x + 5, y + 5, colour);
        }
    }
}
