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
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.picklejar.ignemadferrum.network.GuideS2C;
import org.lwjgl.glfw.GLFW;

public class InfoScreen extends Screen {
    private static final int BOOK_WIDTH = 400;
    private static final int BOOK_HEIGHT = 232;
    private static final int MARGIN = 18;
    private static final int HALF = 164;
    private static final int ROW = 11;
    private static final int CAP = 20;
    private static final int SLOT = 18;

    private final Screen parent;
    private final List<InfoChapters.Chapter> entries = new ArrayList<>();
    private int selected;
    private int wantedPage = -1;
    private int view;
    private int listScroll;
    private int left;
    private int top;

    public InfoScreen(Screen parent) {
        this(parent, InfoChapters.DEFAULT_BOOK, null);
    }

    public InfoScreen(Screen parent, String book, String entry) {
        super(Component.translatable(Util.makeDescriptionId("item", Identifier.parse(book))));
        this.parent = parent;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(net.picklejar.ignemadferrum.network.OpenedC2S.BOOK);
        for (InfoChapters.Chapter chapter : InfoChapters.all()) {
            if (chapter.book().equals(book) && open(chapter.id())) {
                entries.add(chapter);
            }
        }
        String wanted = entry;
        if (wanted == null) {
            GuideS2C.Quest current = GuideS2C.shown.current();
            wanted = current == null ? "" : current.info();
        }
        int hash = wanted.indexOf('#');
        if (hash >= 0) {
            wantedPage = Integer.parseInt(wanted.substring(hash + 1));
            wanted = wanted.substring(0, hash);
        }
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(wanted)) {
                selected = i;
            }
        }
        List<Identifier> recipes = new ArrayList<>();
        for (InfoChapters.Chapter chapter : entries) {
            for (InfoChapters.Page page : chapter.pages()) {
                if (page.recipe() != null) {
                    recipes.add(page.recipe());
                }
            }
        }
        InfoRecipes.ask(recipes);
    }

    public static boolean open(String chapter) {
        return !GuideS2C.shown.hidden().contains(chapter);
    }

    @Override
    protected void init() {
        left = (width - BOOK_WIDTH) / 2;
        top = (height - BOOK_HEIGHT) / 2;
        if (wantedPage >= 0 && wantedPage < pages().size()) {
            List<Sheet> sheets = sheets();
            for (int i = 0; i < sheets.size(); i++) {
                if (sheets.get(i).first() && sheets.get(i).page() == pages().get(wantedPage)) {
                    view = (i + 1) / 2;
                    break;
                }
            }
        }
        wantedPage = -1;
    }

    private int halfLeft(int side) {
        return side == 0 ? left + MARGIN : left + BOOK_WIDTH - MARGIN - HALF;
    }

    private int bodyTop() {
        return top + MARGIN + 16;
    }

    private int bottom() {
        return top + BOOK_HEIGHT - MARGIN - 6;
    }

    private int visibleRows() {
        return (bottom() - bodyTop()) / ROW;
    }

    private record Sheet(InfoChapters.Page page, boolean first, boolean cap, int y, List<String> lines) {
    }

    private List<InfoChapters.Page> pages() {
        return entries.isEmpty() ? List.of() : entries.get(selected).pages();
    }

    private int pictureHeight(InfoChapters.Picture picture) {
        if (picture == null) {
            return 0;
        }
        int w = Math.min(picture.width(), HALF);
        return picture.frameHeight() * w / picture.textureWidth() + 6;
    }

    private List<Sheet> sheets() {
        List<Sheet> sheets = new ArrayList<>();
        List<InfoChapters.Page> pages = pages();
        int line = font.lineHeight + 1;
        for (int i = 0; i < pages.size(); i++) {
            InfoChapters.Page page = pages.get(i);
            int y = top + MARGIN + (i == 0 ? 14 : 0) + pictureHeight(page.picture());
            if (page.recipe() != null) {
                y += recipeHeight(page.recipe());
            }
            y += formHeight(page.form());
            String text = KeyNames.fill(page.text());
            boolean cap = i == 0 && !text.isEmpty();
            List<String> lines = wrap(cap ? text.substring(1) : text, HALF, cap ? 2 : 0, HALF - CAP - 2);
            int fits = Math.max(0, (bottom() - y) / line);
            if (cap) {
                fits = Math.max(fits, 2);
            }
            sheets.add(new Sheet(page, true, cap, y, lines.subList(0, Math.min(fits, lines.size()))));
            int from = Math.min(fits, lines.size());
            int full = (bottom() - top - MARGIN) / line;
            while (from < lines.size()) {
                int to = Math.min(lines.size(), from + full);
                sheets.add(new Sheet(page, false, false, top + MARGIN, lines.subList(from, to)));
                from = to;
            }
        }
        return sheets;
    }

    private int lastView() {
        return sheets().size() / 2;
    }

    private void turn(int to) {
        int clamped = Math.clamp(to, 0, lastView());
        if (clamped != view) {
            view = clamped;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
        }
    }

    private boolean overBack(double x, double y) {
        return view > 0 && x >= halfLeft(0) - 4 && x < halfLeft(0) + 10 && y >= bottom() && y < bottom() + 12;
    }

    private boolean overNext(double x, double y) {
        return view < lastView() && x >= halfLeft(1) + HALF - 10 && x < halfLeft(1) + HALF + 4 && y >= bottom() && y < bottom() + 12;
    }

    private List<String> wrap(String text, int width, int narrowLines, int narrowWidth) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                int limit = lines.size() < narrowLines ? narrowWidth : width;
                String next = line.isEmpty() ? word : line + " " + word;
                if (font.width(next) > limit && !line.isEmpty()) {
                    lines.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(next);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        PaperUi.book(graphics, left, top, left + BOOK_WIDTH, top + BOOK_HEIGHT);
        PaperUi.pageFrame(graphics, halfLeft(0) - 7, top + 8, halfLeft(0) + HALF + 7, top + BOOK_HEIGHT - 8);
        PaperUi.pageFrame(graphics, halfLeft(1) - 7, top + 8, halfLeft(1) + HALF + 7, top + BOOK_HEIGHT - 8);
        if (entries.isEmpty()) {
            return;
        }
        List<Sheet> sheets = sheets();
        view = Math.clamp(view, 0, lastView());
        if (view == 0) {
            list(graphics, mouseX, mouseY);
            page(graphics, sheets, 0, 1);
        } else {
            page(graphics, sheets, view * 2 - 1, 0);
            page(graphics, sheets, view * 2, 1);
            arrow(graphics, "◀", halfLeft(0) - 2, overBack(mouseX, mouseY));
        }
        if (view < lastView()) {
            arrow(graphics, "▶", halfLeft(1) + HALF - font.width("▶") * 2 + 2, overNext(mouseX, mouseY));
        }
    }

    private void list(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x0 = halfLeft(0);
        PaperUi.heading(graphics, font, title.getString(), x0 + HALF / 2, top + MARGIN, x0, x0 + HALF);
        listScroll = Math.clamp(listScroll, 0, Math.max(0, entries.size() - visibleRows()));
        for (int i = listScroll; i < Math.min(entries.size(), listScroll + visibleRows()); i++) {
            int y = bodyTop() + (i - listScroll) * ROW;
            boolean over = mouseX >= x0 && mouseX < x0 + HALF && mouseY >= y - 1 && mouseY < y + ROW - 1;
            int colour = i == selected || over ? PaperUi.accent() : PaperUi.ink();
            String name = Component.translatable(entries.get(i).title()).getString();
            graphics.text(font, font.plainSubstrByWidth(name, HALF - 10), x0 + 8, y, colour, false);
            if (i == selected) {
                PaperUi.diamond(graphics, x0 + 2, y + 3, PaperUi.accent());
            }
        }
    }

    private void page(GuiGraphicsExtractor graphics, List<Sheet> sheets, int index, int side) {
        if (index >= sheets.size()) {
            return;
        }
        Sheet sheet = sheets.get(index);
        InfoChapters.Page page = sheet.page();
        int x0 = halfLeft(side);
        int y = top + MARGIN;
        if (sheet.first()) {
            if (index == 0) {
                String heading = Component.translatable(entries.get(selected).title()).getString();
                PaperUi.heading(graphics, font, heading, x0 + HALF / 2, y, x0, x0 + HALF);
                y += 14;
            }
            InfoChapters.Picture picture = page.picture();
            if (picture != null) {
                int w = Math.min(picture.width(), HALF);
                int h = picture.frameHeight() * w / picture.textureWidth();
                int frame = picture.frames() <= 1 ? 0 : (int) (Util.getMillis() / 50 / Math.max(1, picture.frameTime()) % picture.frames());
                graphics.blit(RenderPipelines.GUI_TEXTURED, picture.texture(), x0 + (HALF - w) / 2, y, 0, frame * picture.frameHeight(), w, h,
                        picture.textureWidth(), picture.frameHeight(), picture.textureWidth(), picture.frameHeight() * picture.frames());
                y += h + 6;
            }
            if (page.recipe() != null) {
                recipe(graphics, page.recipe(), x0, y);
            }
            var target = page.form() == null ? null : net.picklejar.ignemadferrum.smithing.Shaping.target(page.form());
            if (target != null) {
                int at = y + (page.recipe() != null ? recipeHeight(page.recipe()) : 0);
                var middle = net.picklejar.ignemadferrum.client.smithing.ShapeDrawing.middle(target);
                net.picklejar.ignemadferrum.client.smithing.ShapeDrawing.draw(graphics, font, middle, null, x0 + 4, at, true);
                net.picklejar.ignemadferrum.client.smithing.ShapeDrawing.ranges(graphics, font, target, x0 + 4, at + net.picklejar.ignemadferrum.client.smithing.ShapeDrawing.STACKED);
            }
        }
        y = sheet.y();
        if (sheet.cap()) {
            PaperUi.initial(graphics, font, KeyNames.fill(page.text()).substring(0, 1), x0, y - 1, CAP);
        }
        for (int i = 0; i < sheet.lines().size(); i++) {
            int indent = sheet.cap() && i < 2 ? CAP + 2 : 0;
            graphics.text(font, sheet.lines().get(i), x0 + indent, y, PaperUi.ink(), false);
            y += font.lineHeight + 1;
        }
        String number = String.valueOf(index + 1);
        graphics.text(font, number, x0 + (HALF - font.width(number)) / 2, bottom() + 2, PaperUi.faded(0x90), false);
    }

    private void arrow(GuiGraphicsExtractor graphics, String glyph, int x, boolean over) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, bottom() - 2);
        graphics.pose().scale(2, 2);
        graphics.text(font, glyph, 0, 0, over ? PaperUi.ink() : PaperUi.accent(), false);
        graphics.pose().popMatrix();
    }

    private int formHeight(String form) {
        var target = form == null ? null : net.picklejar.ignemadferrum.smithing.Shaping.target(form);
        return target == null ? 0 : net.picklejar.ignemadferrum.client.smithing.ShapeDrawing.STACKED
                + 10 * net.picklejar.ignemadferrum.client.smithing.ShapeDrawing.rangeLines(target) + 4;
    }

    private int recipeHeight(Identifier id) {
        RecipeDisplay display = InfoRecipes.get(id);
        if (display == null) {
            return 0;
        }
        int count = display instanceof ShapedCraftingRecipeDisplay shaped ? shaped.height()
                : display instanceof ShapelessCraftingRecipeDisplay shapeless
                ? (shapeless.ingredients().size() + square(shapeless.ingredients().size()) - 1) / square(shapeless.ingredients().size()) : 1;
        return Math.max(1, count) * SLOT + 5;
    }

    private static int square(int size) {
        return Math.max(1, Math.min(3, (int) Math.ceil(Math.sqrt(size))));
    }

    private int recipe(GuiGraphicsExtractor graphics, Identifier id, int x0, int y) {
        RecipeDisplay display = InfoRecipes.get(id);
        List<SlotDisplay> slots;
        int columns;
        SlotDisplay result;
        if (display instanceof ShapedCraftingRecipeDisplay shaped) {
            slots = shaped.ingredients();
            columns = shaped.width();
            result = shaped.result();
        } else if (display instanceof ShapelessCraftingRecipeDisplay shapeless) {
            slots = shapeless.ingredients();
            columns = square(slots.size());
            result = shapeless.result();
        } else if (display != null) {
            slots = List.of();
            columns = 0;
            result = display.result();
        } else {
            return y;
        }
        ContextMap context = SlotDisplayContext.fromLevel(minecraft.level);
        int rows = columns == 0 ? 1 : (slots.size() + columns - 1) / columns;
        int width = columns * SLOT + 22 + SLOT;
        int x = x0 + (HALF - width) / 2;
        for (int i = 0; i < slots.size(); i++) {
            slot(graphics, slots.get(i), context, x + i % columns * SLOT, y + i / columns * SLOT);
        }
        int arrowY = y + rows * SLOT / 2 - 4;
        graphics.text(font, "▶", x + columns * SLOT + 7, arrowY, PaperUi.accent(), false);
        slot(graphics, result, context, x + columns * SLOT + 22, y + (rows - 1) * SLOT / 2);
        return y + rows * SLOT + 5;
    }

    private void slot(GuiGraphicsExtractor graphics, SlotDisplay display, ContextMap context, int x, int y) {
        graphics.outline(x, y, SLOT, SLOT, PaperUi.faded(0xA0));
        graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x18000000);
        List<ItemStack> stacks = display.resolveForStacks(context);
        if (!stacks.isEmpty()) {
            ItemStack stack = stacks.get((int) (Util.getMillis() / 1000 % stacks.size()));
            graphics.item(stack, x + 1, y + 1);
            graphics.itemDecorations(font, stack, x + 1, y + 1);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (overBack(event.x(), event.y())) {
                turn(view - 1);
                return true;
            }
            if (overNext(event.x(), event.y())) {
                turn(view + 1);
                return true;
            }
            int x0 = halfLeft(0);
            if (view == 0 && event.x() >= x0 && event.x() < x0 + HALF && event.y() >= bodyTop() - 1) {
                int index = listScroll + (int) ((event.y() - bodyTop() + 1) / ROW);
                if (index >= listScroll && index < Math.min(entries.size(), listScroll + visibleRows())) {
                    selected = index;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            if (view == 0 && mouseX < left + BOOK_WIDTH / 2) {
                listScroll -= (int) Math.signum(scrollY);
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
