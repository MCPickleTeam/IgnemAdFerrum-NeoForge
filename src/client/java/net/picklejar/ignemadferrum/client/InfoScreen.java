package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.network.GuideS2C;
import org.lwjgl.glfw.GLFW;

public class InfoScreen extends Screen {
    private static final int BOOK_WIDTH = 400;
    private static final int BOOK_HEIGHT = 232;
    private static final int ROW = 11;
    private static final int MARGIN = 16;
    private static final int HALF = 174;
    private static final int ITEM = 18;

    private record Entry(String id, String title, String text, InfoChapters.Chapter chapter) {
    }

    private record Line(FormattedCharSequence text, int colour, InfoChapters.Picture picture, List<ItemStack> items) {
        Line(FormattedCharSequence text, int colour) {
            this(text, colour, null, List.of());
        }
    }

    private final Screen parent;
    private final List<Entry> entries = new ArrayList<>();
    private int selected;
    private int view;
    private int listScroll;
    private int left;
    private int top;

    public InfoScreen(Screen parent) {
        this(parent, null);
    }

    public InfoScreen(Screen parent, String entry) {
        super(Component.translatable("item.iaf.commoner_survival"));
        this.parent = parent;
        for (InfoChapters.Chapter chapter : InfoChapters.all()) {
            if (open(chapter.id()) && (!chapter.afterHint() || HintNote.seen().stream().anyMatch(hint -> hint.page().equals(chapter.id())))) {
                entries.add(new Entry(chapter.id(), chapter.title(), chapter.text(), chapter));
            }
        }
        String wanted = entry;
        if (wanted == null) {
            GuideS2C.Quest current = GuideS2C.shown.current();
            wanted = current == null ? "" : current.info();
        }
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(wanted)) {
                selected = i;
            }
        }
    }

    public static boolean open(String chapter) {
        GuideS2C guide = GuideS2C.shown;
        GuideS2C.Quest current = guide.current();
        for (GuideS2C.Quest quest : guide.quests()) {
            if (quest.info().equals(chapter) && !quest.done() && quest != current) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void init() {
        left = (width - BOOK_WIDTH) / 2;
        top = (height - BOOK_HEIGHT) / 2;
    }

    private int fold() {
        return left + BOOK_WIDTH / 2;
    }

    private int halfLeft(int side) {
        return side == 0 ? left + MARGIN : left + BOOK_WIDTH - MARGIN - HALF;
    }

    private int textTop() {
        return top + MARGIN + 18;
    }

    private int bottom() {
        return top + BOOK_HEIGHT - MARGIN;
    }

    private int visibleLines() {
        return (bottom() - 4 - textTop()) / (font.lineHeight + 1);
    }

    private int visibleRows() {
        return (bottom() - textTop()) / ROW;
    }

    private int shownWidth(InfoChapters.Picture picture) {
        return Math.min(picture.width() * Math.max(1, picture.scale()), HALF);
    }

    private int shownHeight(InfoChapters.Picture picture) {
        return Math.min(picture.height() * shownWidth(picture) / picture.width(), (visibleLines() - 1) * (font.lineHeight + 1));
    }

    private List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        Entry entry = entries.get(selected);
        if (entry.chapter() != null) {
            for (InfoChapters.Picture picture : entry.chapter().pictures()) {
                lines.add(new Line(FormattedCharSequence.EMPTY, 0, picture, List.of()));
            }
            List<ItemStack> items = entry.chapter().items();
            int perRow = Math.max(1, HALF / ITEM);
            for (int i = 0; i < items.size(); i += perRow) {
                lines.add(new Line(FormattedCharSequence.EMPTY, 0, null, items.subList(i, Math.min(items.size(), i + perRow))));
            }
        }
        String[] paragraphs = KeyNames.fill(entry.text()).split("\n");
        for (int i = 0; i < paragraphs.length; i++) {
            if (i > 0) {
                lines.add(new Line(FormattedCharSequence.EMPTY, 0));
            }
            font.split(Component.literal(paragraphs[i]), HALF).forEach(line -> lines.add(new Line(line, PaperUi.ink())));
        }
        return lines;
    }

    private int rows(Line line) {
        if (line.picture() != null) {
            return (shownHeight(line.picture()) + 4 + font.lineHeight) / (font.lineHeight + 1);
        }
        return line.items().isEmpty() ? 1 : 2;
    }

    private List<List<Line>> pages() {
        List<List<Line>> pages = new ArrayList<>();
        List<Line> page = new ArrayList<>();
        pages.add(page);
        int used = 0;
        for (Line line : lines()) {
            int rows = rows(line);
            if (used + rows > visibleLines() && used > 0) {
                page = new ArrayList<>();
                pages.add(page);
                used = 0;
                if (line.picture() == null && line.items().isEmpty() && line.text() == FormattedCharSequence.EMPTY) {
                    continue;
                }
            }
            page.add(line);
            used += rows;
        }
        return pages;
    }

    private int lastView(List<List<Line>> pages) {
        return pages.size() / 2;
    }

    private void turn(int to) {
        int clamped = Math.clamp(to, 0, entries.isEmpty() ? 0 : lastView(pages()));
        if (clamped != view) {
            view = clamped;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
        }
    }

    private boolean overBack(double x, double y) {
        return view > 0 && x >= halfLeft(0) && x < halfLeft(0) + 10 && y >= bottom() - 2 && y < bottom() + 10;
    }

    private boolean overNext(double x, double y) {
        return !entries.isEmpty() && view < lastView(pages()) && x >= halfLeft(1) + HALF - 10 && x < halfLeft(1) + HALF
                && y >= bottom() - 2 && y < bottom() + 10;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        PaperUi.sheet(graphics, "info", left, top, left + BOOK_WIDTH, top + BOOK_HEIGHT);
        int fold = fold();
        graphics.fill(fold - 1, top + 8, fold, top + BOOK_HEIGHT - 8, PaperUi.faded(0x40));
        graphics.fill(fold, top + 8, fold + 1, top + BOOK_HEIGHT - 8, PaperUi.faded(0x90));

        if (entries.isEmpty()) {
            return;
        }
        List<List<Line>> pages = pages();
        view = Math.clamp(view, 0, lastView(pages));
        String heading = Component.translatable(entries.get(selected).title()).getString();
        ItemStack hovered = null;
        if (view == 0) {
            int listLeft = halfLeft(0);
            int listRight = listLeft + HALF;
            PaperUi.heading(graphics, font, title.getString(), (listLeft + listRight) / 2, top + MARGIN, listLeft, listRight);
            listScroll = Math.clamp(listScroll, 0, Math.max(0, entries.size() - visibleRows()));
            for (int i = listScroll; i < Math.min(entries.size(), listScroll + visibleRows()); i++) {
                int y = textTop() + (i - listScroll) * ROW;
                boolean over = mouseX >= listLeft && mouseX < listRight && mouseY >= y - 1 && mouseY < y + ROW - 1;
                int colour = i == selected || over ? PaperUi.accent() : PaperUi.ink();
                String name = Component.translatable(entries.get(i).title()).getString();
                graphics.text(font, font.plainSubstrByWidth(name, HALF - 10), listLeft + 8, y, colour, false);
                if (i == selected) {
                    PaperUi.diamond(graphics, listLeft + 2, y + 3, PaperUi.accent());
                }
            }
            hovered = page(graphics, pages.get(0), 1, heading, mouseX, mouseY, hovered);
        } else {
            for (int side = 0; side < 2; side++) {
                int index = view * 2 - 1 + side;
                if (index < pages.size()) {
                    hovered = page(graphics, pages.get(index), side, heading, mouseX, mouseY, hovered);
                }
            }
            graphics.text(font, "‹", halfLeft(0), bottom(), overBack(mouseX, mouseY) ? PaperUi.accent() : PaperUi.ink(), false);
        }
        if (view < lastView(pages)) {
            graphics.text(font, "›", halfLeft(1) + HALF - font.width("›"), bottom(), overNext(mouseX, mouseY) ? PaperUi.accent() : PaperUi.ink(), false);
        }
        if (hovered != null) {
            graphics.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
        }
    }

    private ItemStack page(GuiGraphicsExtractor graphics, List<Line> lines, int side, String heading, int mouseX, int mouseY, ItemStack hovered) {
        int x0 = halfLeft(side);
        PaperUi.heading(graphics, font, heading, x0 + HALF / 2, top + MARGIN, x0, x0 + HALF);
        int y = textTop();
        for (Line line : lines) {
            if (line.picture() != null) {
                InfoChapters.Picture picture = line.picture();
                int frame = picture.frames() <= 1 ? 0 : (int) (Util.getMillis() / 50 / Math.max(1, picture.frameTime()) % picture.frames());
                graphics.blit(RenderPipelines.GUI_TEXTURED, picture.texture(), x0 + (HALF - shownWidth(picture)) / 2, y + 2, 0,
                        frame * picture.height(), shownWidth(picture), shownHeight(picture), picture.width(), picture.height(),
                        picture.width(), picture.height() * picture.frames());
            }
            for (int k = 0; k < line.items().size(); k++) {
                int x = x0 + k * ITEM;
                graphics.item(line.items().get(k), x, y + 2);
                if (mouseX >= x && mouseX < x + 16 && mouseY >= y + 2 && mouseY < y + 18) {
                    hovered = line.items().get(k);
                }
            }
            graphics.text(font, line.text(), x0, y, line.colour(), false);
            y += rows(line) * (font.lineHeight + 1);
        }
        return hovered;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && overBack(event.x(), event.y())) {
            turn(view - 1);
            return true;
        }
        if (event.button() == 0 && overNext(event.x(), event.y())) {
            turn(view + 1);
            return true;
        }
        int listLeft = halfLeft(0);
        if (view == 0 && event.button() == 0 && event.x() >= listLeft && event.x() < listLeft + HALF && event.y() >= textTop() - 1) {
            int index = listScroll + (int) ((event.y() - textTop() + 1) / ROW);
            if (index >= listScroll && index < Math.min(entries.size(), listScroll + visibleRows())) {
                selected = index;
                view = 0;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            if (view == 0 && mouseX < fold()) {
                listScroll -= (int) Math.signum(scrollY) * 3;
            } else {
                turn(view - (int) Math.signum(scrollY));
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_RIGHT) {
            turn(view + 1);
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_LEFT) {
            turn(view - 1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
