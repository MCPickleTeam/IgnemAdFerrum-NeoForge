package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.TreeMap;
import net.picklejar.ignemadferrum.knowledge.Knowledge;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.MapPackInfo;

public class LoreBookScreen extends Screen {
    private static final int BOOK_WIDTH = 380;
    private static final int BOOK_HEIGHT = 210;
    private static final int ROW = 12;
    private static final int PAGE_MARGIN = 16;

    private static Map<String, String> loreTexts;
    private static String loreLanguage;

    private final Screen parent;
    private record Row(int kind, String label, String id) {
        boolean pickable() {
            return kind == TERRITORY || kind == KNOWLEDGE;
        }
    }

    private static final int HEADER = 0;
    private static final int GROUP = 1;
    private static final int TERRITORY = 2;
    private static final int KNOWLEDGE = 3;
    private static final int NOTE = 4;

    private static final java.util.Set<String> OPENED = new java.util.HashSet<>();
    private List<Row> rows = List.of();
    private int selected = -1;
    private int scroll;
    private int left;
    private int top;

    public LoreBookScreen(Screen parent) {
        super(Component.translatable("lore.iaf.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        rows = rows();
        left = (width - BOOK_WIDTH) / 2;
        top = (height - BOOK_HEIGHT) / 2;
        if (selected < 0 || selected >= rows.size() || !rows.get(selected).pickable()) {
            selected = -1;
            for (int i = 0; i < rows.size() && selected < 0; i++) {
                selected = rows.get(i).pickable() ? i : -1;
            }
        }
    }

    private static List<Row> rows() {
        List<Row> found = new ArrayList<>();
        found.add(new Row(HEADER, Component.translatable("lore.iaf.territories").getString(), "territories"));
        List<String> territories = MapFog.discovered();
        if (OPENED.contains("territories")) {
            if (territories.isEmpty()) {
                found.add(new Row(NOTE, Component.translatable("lore.iaf.empty").getString(), null));
            }
            territories.forEach(name -> found.add(new Row(TERRITORY, name, name)));
        }
        found.add(new Row(HEADER, Component.translatable("lore.iaf.knowledge").getString(), "knowledge"));
        if (!OPENED.contains("knowledge")) {
            return List.copyOf(found);
        }
        var player = Minecraft.getInstance().player;
        Map<String, List<String>> groups = new TreeMap<>();
        if (player != null) {
            Knowledge.known(player).forEach(id -> groups.computeIfAbsent(Knowledge.clientCategory(id), key -> new ArrayList<>()).add(id));
        }
        if (groups.isEmpty()) {
            found.add(new Row(NOTE, Component.translatable("lore.iaf.no_knowledge").getString(), null));
        }
        groups.forEach((group, ids) -> {
            found.add(new Row(GROUP, Component.translatable(lang("knowledge_category", group)).getString(), "group:" + group));
            if (!OPENED.contains("group:" + group)) {
                return;
            }
            ids.stream().map(id -> new Row(KNOWLEDGE, Component.translatable(lang("knowledge", id)).getString(), id))
                    .sorted(Comparator.comparing(Row::label)).forEach(found::add);
        });
        return List.copyOf(found);
    }

    private static String lang(String prefix, String id) {
        return prefix + "." + id.replace(':', '.').replace('/', '.');
    }

    private int visibleRows() {
        return (BOOK_HEIGHT - 2 * PAGE_MARGIN - 22) / ROW;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        PaperUi.sheet(graphics, "lore", left, top, left + BOOK_WIDTH, top + BOOK_HEIGHT);
        int middle = left + BOOK_WIDTH / 2;
        graphics.fill(middle - 1, top + 8, middle, top + BOOK_HEIGHT - 8, PaperUi.faded(0x40));
        graphics.fill(middle, top + 8, middle + 1, top + BOOK_HEIGHT - 8, PaperUi.faded(0x90));
        graphics.fill(middle + 1, top + 8, middle + 2, top + BOOK_HEIGHT - 8, PaperUi.faded(0x40));

        int listLeft = left + PAGE_MARGIN;
        int listRight = middle - PAGE_MARGIN;
        PaperUi.heading(graphics, font, title.getString(), (listLeft + listRight) / 2, top + PAGE_MARGIN,
                listLeft, listRight);
        int listTop = top + PAGE_MARGIN + 18;
        int visible = visibleRows();
        scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - visible));
        for (int i = 0; i < visible && scroll + i < rows.size(); i++) {
            int index = scroll + i;
            int y = listTop + i * ROW;
            Row row = rows.get(index);
            boolean over = mouseX >= listLeft && mouseX < listRight && mouseY >= y - 1 && mouseY < y + ROW - 1;
            String mark = OPENED.contains(row.id()) ? "▼ " : "▶ ";
            if (row.kind() == HEADER) {
                graphics.text(font, font.plainSubstrByWidth(mark + row.label(), listRight - listLeft), listLeft, y, over ? PaperUi.ink() : PaperUi.accent(), false);
                graphics.fill(listLeft, y + 9, listRight, y + 10, PaperUi.faded(0x60));
                continue;
            }
            int indent = row.kind() == GROUP ? 4 : 12;
            if (row.kind() == GROUP) {
                graphics.text(font, font.plainSubstrByWidth(mark + row.label(), listRight - listLeft - indent), listLeft + indent, y, over ? PaperUi.accent() : PaperUi.ink(), false);
                continue;
            }
            if (row.kind() == NOTE) {
                graphics.text(font, font.plainSubstrByWidth(row.label(), listRight - listLeft - indent), listLeft + indent, y, PaperUi.faded(0xB0), false);
                continue;
            }
            boolean hovered = mouseX >= listLeft && mouseX < listRight && mouseY >= y - 1 && mouseY < y + ROW - 1;
            boolean chosen = index == selected;
            int colour = chosen || hovered ? PaperUi.accent() : PaperUi.ink();
            graphics.text(font, font.plainSubstrByWidth(row.label(), listRight - listLeft - indent - 2), listLeft + indent + 2, y, colour, false);
            if (chosen) {
                PaperUi.diamond(graphics, listLeft + indent - 6, y + 3, PaperUi.accent());
            }
        }
        if (rows.size() > visible) {
            String more = (scroll + 1) + "-" + Math.min(rows.size(), scroll + visible) + " / " + rows.size();
            graphics.text(font, more, listRight - font.width(more), top + BOOK_HEIGHT - PAGE_MARGIN - 6,
                    PaperUi.faded(0x90), false);
        }

        if (selected < 0) {
            return;
        }
        Row picked = rows.get(selected);
        int pageLeft = middle + PAGE_MARGIN;
        int pageRight = left + BOOK_WIDTH - PAGE_MARGIN;
        if (picked.kind() == KNOWLEDGE) {
            knowledgePage(graphics, picked, pageLeft, pageRight);
            return;
        }
        String territory = picked.id();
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

    private void knowledgePage(GuiGraphicsExtractor graphics, Row row, int pageLeft, int pageRight) {
        PaperUi.heading(graphics, font, row.label(), (pageLeft + pageRight) / 2, top + PAGE_MARGIN, pageLeft, pageRight);
        int y = top + PAGE_MARGIN + 18;
        String group = Component.translatable(lang("knowledge_category", Knowledge.clientCategory(row.id()))).getString();
        graphics.text(font, font.plainSubstrByWidth(group, pageRight - pageLeft), pageLeft, y, PaperUi.faded(0xB0), false);
        y += ROW + 4;
        String key = lang("knowledge", row.id()) + ".desc";
        if (!I18n.exists(key)) {
            return;
        }
        for (FormattedCharSequence line : font.split(Component.translatable(key), pageRight - pageLeft)) {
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
            if (index >= scroll && index < Math.min(rows.size(), scroll + visibleRows()) && (rows.get(index).kind() == HEADER || rows.get(index).kind() == GROUP)) {
                String key = rows.get(index).id();
                Row was = selected >= 0 && selected < rows.size() ? rows.get(selected) : null;
                if (!OPENED.remove(key)) {
                    OPENED.add(key);
                }
                rows = rows();
                selected = was == null ? -1 : rows.indexOf(was);
                return true;
            }
            if (index >= scroll && index < Math.min(rows.size(), scroll + visibleRows()) && rows.get(index).pickable()) {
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
        }
    }
}
