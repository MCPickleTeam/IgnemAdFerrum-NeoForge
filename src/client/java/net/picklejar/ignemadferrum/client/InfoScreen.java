package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.picklejar.ignemadferrum.network.HintsS2C;

/**
 * The "Information" book of the mod menu: how the fight works and what the skills do, chapter by chapter. Chapters on
 * the left, the chosen one on the right (scrolled with the wheel). The text lives in the language files
 */
public class InfoScreen extends Screen {
    private static final String HINTS = "hints";
    private static final List<String> CHAPTERS = List.of("basics", "attacks", "guard", "dodge", "stamina", "armour", "wounds",
            "combos", "bow", "foes", "skills", "learning", "perks", "death", "bench", "forge", HINTS);
    private static final int BOOK_WIDTH = 400;
    private static final int BOOK_HEIGHT = 232;
    private static final int ROW = 11;
    private static final int MARGIN = 16;
    private static final int LIST_WIDTH = 120;

    private record Line(FormattedCharSequence text, int colour) {
    }

    private final Screen parent;
    private final List<String> chapters = new ArrayList<>(CHAPTERS);
    private int selected;
    private int scroll;
    private int left;
    private int top;

    public InfoScreen(Screen parent) {
        this(parent, "basics");
    }

    public InfoScreen(Screen parent, String chapter) {
        super(Component.translatable("info.iaf.title"));
        this.parent = parent;
        for (HintsS2C.Hint hint : HintNote.seen()) {
            if (!hint.chapter().isEmpty() && !chapters.contains(hint.chapter())) {
                chapters.add(hint.chapter());
            }
        }
        selected = Math.max(0, chapters.indexOf(chapter));
    }

    private static String key(String chapter, String what) {
        return "info." + (chapter.indexOf(':') < 0 ? "iaf." + chapter : chapter.replace(':', '.')) + "." + what;
    }

    private boolean onHints() {
        return chapters.get(selected).equals(HINTS);
    }

    private int pageTop() {
        return textTop() + (onHints() ? 16 : 0);
    }

    private Component hintSwitch() {
        return Component.translatable("info.iaf.hints.show");
    }

    private boolean overSwitch(double x, double y) {
        return onHints() && x >= pageLeft() && x < pageLeft() + 14 + font.width(hintSwitch()) && y >= textTop() - 2 && y < textTop() + 10;
    }

    @Override
    protected void init() {
        left = (width - BOOK_WIDTH) / 2;
        top = (height - BOOK_HEIGHT) / 2;
    }

    private int fold() {
        return left + MARGIN + LIST_WIDTH + 8;
    }

    private int pageLeft() {
        return fold() + 10;
    }

    private int pageRight() {
        return left + BOOK_WIDTH - MARGIN;
    }

    private int textTop() {
        return top + MARGIN + 18;
    }

    private int visibleLines() {
        return (top + BOOK_HEIGHT - MARGIN - pageTop()) / (font.lineHeight + 1);
    }

    // the chosen chapter laid out in lines (a blank line between paragraphs)
    private List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        if (onHints()) {
            if (HintNote.seen().isEmpty()) {
                wrap(lines, Component.translatable("info.iaf.hints.none").getString(), PaperUi.faded(0xB0));
            }
            for (HintsS2C.Hint hint : HintNote.seen()) {
                wrap(lines, Component.translatable(hint.key("title")).getString(), PaperUi.accent());
                wrap(lines, KeyNames.fill(hint.key("text")), PaperUi.ink());
                lines.add(new Line(FormattedCharSequence.EMPTY, 0));
            }
            return lines;
        }
        String[] paragraphs = KeyNames.fill(key(chapters.get(selected), "text")).split("\n");
        for (int i = 0; i < paragraphs.length; i++) {
            if (i > 0) {
                lines.add(new Line(FormattedCharSequence.EMPTY, 0));
            }
            wrap(lines, paragraphs[i], PaperUi.ink());
        }
        return lines;
    }

    private void wrap(List<Line> lines, String text, int colour) {
        font.split(Component.literal(text), pageRight() - pageLeft()).forEach(line -> lines.add(new Line(line, colour)));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        PaperUi.sheet(graphics, "info", left, top, left + BOOK_WIDTH, top + BOOK_HEIGHT);
        int fold = fold();
        graphics.fill(fold - 1, top + 8, fold, top + BOOK_HEIGHT - 8, PaperUi.faded(0x40));
        graphics.fill(fold, top + 8, fold + 1, top + BOOK_HEIGHT - 8, PaperUi.faded(0x90));

        int listLeft = left + MARGIN;
        int listRight = fold - 8;
        PaperUi.heading(graphics, font, title.getString(), (listLeft + listRight) / 2, top + MARGIN, listLeft, listRight);
        for (int i = 0; i < chapters.size(); i++) {
            int y = textTop() + i * ROW;
            boolean hovered = mouseX >= listLeft && mouseX < listRight && mouseY >= y - 1 && mouseY < y + ROW - 1;
            int colour = i == selected || hovered ? PaperUi.accent() : PaperUi.ink();
            String name = Component.translatable(key(chapters.get(i), "title")).getString();
            graphics.text(font, font.plainSubstrByWidth(name, listRight - listLeft - 10), listLeft + 8, y, colour, false);
            if (i == selected) {
                PaperUi.diamond(graphics, listLeft + 2, y + 3, PaperUi.accent());
            }
        }

        String chapter = Component.translatable(key(chapters.get(selected), "title")).getString();
        PaperUi.heading(graphics, font, chapter, (pageLeft() + pageRight()) / 2, top + MARGIN, pageLeft(), pageRight());
        if (onHints()) {
            int colour = overSwitch(mouseX, mouseY) ? PaperUi.accent() : PaperUi.ink();
            GuideHud.box(graphics, pageLeft(), textTop(), ClientSettings.showHints, colour);
            graphics.text(font, hintSwitch(), pageLeft() + 12, textTop(), colour, false);
        }
        List<Line> lines = lines();
        int shown = visibleLines();
        scroll = Math.clamp(scroll, 0, Math.max(0, lines.size() - shown));
        int y = pageTop();
        for (int i = scroll; i < Math.min(lines.size(), scroll + shown); i++) {
            graphics.text(font, lines.get(i).text(), pageLeft(), y, lines.get(i).colour(), false);
            y += font.lineHeight + 1;
        }
        if (lines.size() > shown) {
            String more = (scroll + shown < lines.size() ? "▼ " : "") + (scroll > 0 ? "▲" : "");
            graphics.text(font, more, pageRight() - font.width(more), top + BOOK_HEIGHT - MARGIN + 2,
                    PaperUi.faded(0x90), false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && overSwitch(event.x(), event.y())) {
            HintNote.turn(!ClientSettings.showHints);
            return true;
        }
        int listLeft = left + MARGIN;
        if (event.button() == 0 && event.x() >= listLeft && event.x() < fold() - 8 && event.y() >= textTop() - 1) {
            int index = (int) ((event.y() - textTop() + 1) / ROW);
            if (index >= 0 && index < chapters.size()) {
                selected = index;
                scroll = 0;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            scroll -= (int) Math.signum(scrollY) * 3;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
