package net.picklejar.ignemadferrum.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.MapPackInfo;

/**
 * The chronicle of Terrumbra, as an open book on a sheet of paper: on the left the territories the player has set
 * foot in (in the order found), on the right the page of the one chosen: its name, what kind of land it is and what
 * is told of it.
 */
public class LoreBookScreen extends Screen {
    private static final int BOOK_WIDTH = 380;
    private static final int BOOK_HEIGHT = 210;
    private static final int ROW = 12;
    private static final int PAGE_MARGIN = 16;

    private static Map<String, String> loreTexts;
    private static String loreLanguage;

    private final Screen parent;
    private List<String> territories = List.of();
    private int selected;
    private int scroll;
    private int left;
    private int top;

    public LoreBookScreen(Screen parent) {
        super(Component.translatable("lore.iaf.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        territories = MapFog.discovered();
        left = (width - BOOK_WIDTH) / 2;
        top = (height - BOOK_HEIGHT) / 2;
        selected = Math.clamp(selected, 0, Math.max(0, territories.size() - 1));
    }

    private int visibleRows() {
        return (BOOK_HEIGHT - 2 * PAGE_MARGIN - 22) / ROW;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        PaperUi.sheet(graphics, "lore", left, top, left + BOOK_WIDTH, top + BOOK_HEIGHT);
        int middle = left + BOOK_WIDTH / 2;
        // the fold between the pages
        graphics.fill(middle - 1, top + 8, middle, top + BOOK_HEIGHT - 8, PaperUi.faded(0x40));
        graphics.fill(middle, top + 8, middle + 1, top + BOOK_HEIGHT - 8, PaperUi.faded(0x90));
        graphics.fill(middle + 1, top + 8, middle + 2, top + BOOK_HEIGHT - 8, PaperUi.faded(0x40));

        int listLeft = left + PAGE_MARGIN;
        int listRight = middle - PAGE_MARGIN;
        PaperUi.heading(graphics, font, title.getString(), (listLeft + listRight) / 2, top + PAGE_MARGIN,
                listLeft, listRight);
        int listTop = top + PAGE_MARGIN + 18;
        if (territories.isEmpty()) {
            for (FormattedCharSequence line : font.split(Component.translatable("lore.iaf.empty"), listRight - listLeft)) {
                graphics.text(font, line, listLeft, listTop, PaperUi.faded(0xA0), false);
                listTop += ROW;
            }
            return;
        }
        int rows = visibleRows();
        scroll = Math.clamp(scroll, 0, Math.max(0, territories.size() - rows));
        for (int i = 0; i < rows && scroll + i < territories.size(); i++) {
            int index = scroll + i;
            int y = listTop + i * ROW;
            boolean hovered = mouseX >= listLeft && mouseX < listRight && mouseY >= y - 1 && mouseY < y + ROW - 1;
            boolean chosen = index == selected;
            String name = territories.get(index);
            int colour = chosen || hovered ? PaperUi.accent() : PaperUi.ink();
            graphics.text(font, font.plainSubstrByWidth(name, listRight - listLeft - 10), listLeft + 8, y, colour, false);
            if (chosen) {
                PaperUi.diamond(graphics, listLeft + 2, y + 3, PaperUi.accent());
            }
        }
        if (territories.size() > rows) {
            String more = (scroll + 1) + "-" + Math.min(territories.size(), scroll + rows) + " / " + territories.size();
            graphics.text(font, more, listRight - font.width(more), top + BOOK_HEIGHT - PAGE_MARGIN - 6,
                    PaperUi.faded(0x90), false);
        }

        // the page of the chosen territory
        String territory = territories.get(selected);
        int pageLeft = middle + PAGE_MARGIN;
        int pageRight = left + BOOK_WIDTH - PAGE_MARGIN;
        PaperUi.heading(graphics, font, territory, (pageLeft + pageRight) / 2, top + PAGE_MARGIN, pageLeft, pageRight);
        int y = top + PAGE_MARGIN + 18;
        MapPackInfo.Pack info = MapPackInfo.get(territory);
        if (info != null) {
            String kind = Component.translatable(info.water() ? "map.iaf.scroll.water" : "map.iaf.scroll.land").getString();
            if (!info.water()) {
                String warmth = info.temperature() < 0.3 ? "cold" : info.temperature() < 0.6 ? "temperate"
                        : info.temperature() < 0.9 ? "warm" : "hot";
                String wetness = info.downfall() < 0.3 ? "dry" : info.downfall() < 0.7 ? "moderate" : "wet";
                kind += " · " + Component.translatable("map.iaf.scroll.warmth." + warmth).getString()
                        + ", " + Component.translatable("map.iaf.scroll.wetness." + wetness).getString();
            }
            graphics.text(font, font.plainSubstrByWidth(kind, pageRight - pageLeft), pageLeft, y, PaperUi.faded(0xB0), false);
            y += ROW + 4;
        }
        String text = loreText(territory);
        for (FormattedCharSequence line : font.split(Component.literal(text), pageRight - pageLeft)) {
            if (y > top + BOOK_HEIGHT - PAGE_MARGIN - 8) {
                break;
            }
            graphics.text(font, line, pageLeft, y, PaperUi.ink(), false);
            y += font.lineHeight + 1;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int middle = left + BOOK_WIDTH / 2;
        int listLeft = left + PAGE_MARGIN;
        int listTop = top + PAGE_MARGIN + 18;
        if (event.button() == 0 && event.x() >= listLeft && event.x() < middle - PAGE_MARGIN && event.y() >= listTop - 1) {
            int index = scroll + (int) ((event.y() - listTop + 1) / ROW);
            if (index >= scroll && index < Math.min(territories.size(), scroll + visibleRows())) {
                selected = index;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            scroll -= (int) Math.signum(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    /** What is told of a territory, in the game's language (English if there is no page in it). */
    private static String loreText(String territory) {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (loreTexts == null || !language.equals(loreLanguage)) {
            loreTexts = new HashMap<>();
            read("en_us", loreTexts);
            if (!"en_us".equals(language)) {
                read(language, loreTexts);
            }
            loreLanguage = language;
        }
        String text = loreTexts.get(territory);
        return text != null ? text : Component.translatable("lore.iaf.unwritten").getString();
    }

    private static void read(String language, Map<String, String> into) {
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(
                    Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "lore/" + language + ".json"));
            if (resource.isPresent()) {
                try (Reader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    for (String key : root.keySet()) {
                        into.put(key, root.get(key).getAsString());
                    }
                }
            }
        } catch (Exception ignored) {
            // no pages in this language
        }
    }
}
