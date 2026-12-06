package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The "Information" book of the mod menu: how the fight works and what the skills do, chapter by chapter. Chapters on
 * the left, the chosen one on the right (scrolled with the wheel). The text lives in the language files
 * ({@code info.iaf.<chapter>.title} and {@code .text}, paragraphs split by line breaks).
 */
public class InfoScreen extends Screen {
    private static final String[] CHAPTERS = {"basics", "attacks", "guard", "dodge", "stamina", "armour", "wounds",
            "combos", "bow", "foes", "skills", "learning", "perks", "death"};
    private static final int BOOK_WIDTH = 400;
    private static final int BOOK_HEIGHT = 220;
    private static final int ROW = 12;
    private static final int MARGIN = 16;
    private static final int LIST_WIDTH = 120;

    private final Screen parent;
    private int selected;
    private int scroll;
    private int left;
    private int top;

    public InfoScreen(Screen parent) {
        super(Component.translatable("info.iaf.title"));
        this.parent = parent;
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
        return (top + BOOK_HEIGHT - MARGIN - textTop()) / (font.lineHeight + 1);
    }

    /** The chosen chapter laid out in lines (a blank line between paragraphs). */
    private List<FormattedCharSequence> lines() {
        List<FormattedCharSequence> lines = new ArrayList<>();
        String text = Component.translatable("info.iaf." + CHAPTERS[selected] + ".text").getString();
        String[] paragraphs = text.split("\n");
        for (int i = 0; i < paragraphs.length; i++) {
            if (i > 0) {
                lines.add(FormattedCharSequence.EMPTY);
            }
            lines.addAll(font.split(Component.literal(paragraphs[i]), pageRight() - pageLeft()));
        }
        return lines;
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
        for (int i = 0; i < CHAPTERS.length; i++) {
            int y = textTop() + i * ROW;
            boolean hovered = mouseX >= listLeft && mouseX < listRight && mouseY >= y - 1 && mouseY < y + ROW - 1;
            int colour = i == selected || hovered ? PaperUi.accent() : PaperUi.ink();
            String name = Component.translatable("info.iaf." + CHAPTERS[i] + ".title").getString();
            graphics.text(font, font.plainSubstrByWidth(name, listRight - listLeft - 10), listLeft + 8, y, colour, false);
            if (i == selected) {
                PaperUi.diamond(graphics, listLeft + 2, y + 3, PaperUi.accent());
            }
        }

        String chapter = Component.translatable("info.iaf." + CHAPTERS[selected] + ".title").getString();
        PaperUi.heading(graphics, font, chapter, (pageLeft() + pageRight()) / 2, top + MARGIN, pageLeft(), pageRight());
        List<FormattedCharSequence> lines = lines();
        int shown = visibleLines();
        scroll = Math.clamp(scroll, 0, Math.max(0, lines.size() - shown));
        int y = textTop();
        for (int i = scroll; i < Math.min(lines.size(), scroll + shown); i++) {
            graphics.text(font, lines.get(i), pageLeft(), y, PaperUi.ink(), false);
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
        int listLeft = left + MARGIN;
        if (event.button() == 0 && event.x() >= listLeft && event.x() < fold() - 8 && event.y() >= textTop() - 1) {
            int index = (int) ((event.y() - textTop() + 1) / ROW);
            if (index >= 0 && index < CHAPTERS.length) {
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
