package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;

/**
 * The game menu: a torn sheet of paper (in the map's paper style) laid over the game, with its title in oxblood
 * between ink rules and the entries as inked pictures with their names; the one under the mouse is marked in oxblood.
 */
public class IafMenuScreen extends Screen {
    private static final Identifier ICONS = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "gui/menu_icons.png");
    private static final int ENTRY_WIDTH = 64;
    private static final int ENTRY_HEIGHT = 50;
    private static final int GAP_X = 6;
    private static final int GAP_Y = 8;
    private static final int ICON_SIZE = 32;
    private static final int COLUMNS = 4;
    private static final int ROWS = 2;
    private static final int MARGIN_X = 22;
    private static final int MARGIN_TOP = 30;
    private static final int MARGIN_BOTTOM = 26;

    private final Screen parent;
    private final List<Entry> entries = new ArrayList<>();
    private int sheetLeft;
    private int sheetTop;
    private int sheetRight;
    private int sheetBottom;

    private record Entry(EntryButton button, int icon, boolean active) {}

    public IafMenuScreen(Screen parent) {
        super(Component.translatable("menu.iaf.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        entries.clear();
        int gridWidth = COLUMNS * ENTRY_WIDTH + (COLUMNS - 1) * GAP_X;
        int gridHeight = ROWS * ENTRY_HEIGHT + (ROWS - 1) * GAP_Y;
        sheetLeft = (width - gridWidth) / 2 - MARGIN_X;
        sheetRight = sheetLeft + gridWidth + 2 * MARGIN_X;
        sheetTop = (height - gridHeight) / 2 - MARGIN_TOP;
        sheetBottom = sheetTop + gridHeight + MARGIN_TOP + MARGIN_BOTTOM;

        addEntry(0, "menu.iaf.info", 0, 0, true, () -> minecraft.setScreen(new InfoScreen(this)));
        addEntry(1, "menu.iaf.settings", 1, 0, true, () -> minecraft.setScreen(new IafSettingsScreen(this)));
        addEntry(2, "menu.iaf.quests", 2, 0, false, () -> {});
        addEntry(3, "menu.iaf.open_map", 3, 0, true, this::openMap);
        addEntry(4, "menu.iaf.factions", 0, 1, false, () -> {});
        addEntry(5, "menu.iaf.messages", 1, 1, false, () -> {});
        addEntry(6, "menu.iaf.guide", 2, 1, true, () -> minecraft.setScreen(new LoreBookScreen(this)));
        addEntry(7, "menu.iaf.close", 3, 1, true, this::onClose);
    }

    private void addEntry(int icon, String labelKey, int column, int row, boolean active, Runnable action) {
        int x = sheetLeft + MARGIN_X + column * (ENTRY_WIDTH + GAP_X);
        int y = sheetTop + MARGIN_TOP + row * (ENTRY_HEIGHT + GAP_Y);
        EntryButton button = new EntryButton(x, y, Component.translatable(labelKey), action);
        button.active = active;
        addRenderableWidget(button);
        entries.add(new Entry(button, icon, active));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        MapFog.Theme style = MapFog.theme();
        int ink = 0xFF000000 | style.ink;
        int accent = 0xFF000000 | style.accent;
        PaperUi.sheet(graphics, "menu", sheetLeft, sheetTop, sheetRight, sheetBottom);

        String titleText = title.getString();
        int titleWidth = font.width(titleText);
        int titleY = sheetTop + 12;
        graphics.text(font, titleText, width / 2 - titleWidth / 2, titleY, accent, false);
        graphics.fill(sheetLeft + MARGIN_X, titleY + 4, width / 2 - titleWidth / 2 - 8, titleY + 5, ink);
        graphics.fill(width / 2 + titleWidth / 2 + 8, titleY + 4, sheetRight - MARGIN_X, titleY + 5, ink);

        for (Entry entry : entries) {
            EntryButton button = entry.button();
            boolean hovered = entry.active() && button.isHoveredOrFocused();
            int x = button.getX();
            int y = button.getY();
            int iconX = x + (ENTRY_WIDTH - ICON_SIZE) / 2;
            int iconColour = entry.active() ? 0xFFFFFFFF : 0x66FFFFFF;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, iconX, y + (hovered ? 0 : 1), entry.icon() * ICON_SIZE, 0,
                    ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE, 256, 32, iconColour);
            String label = button.getMessage().getString();
            int labelWidth = font.width(label);
            int labelX = x + (ENTRY_WIDTH - labelWidth) / 2;
            int labelY = y + 37;
            int colour = !entry.active() ? (0x70 << 24) | style.ink : hovered ? accent : ink;
            graphics.text(font, label, labelX, labelY, colour, false);
            if (hovered) {
                PaperUi.diamond(graphics, labelX - 6, labelY + 3, accent);
                PaperUi.diamond(graphics, labelX + labelWidth + 5, labelY + 3, accent);
            }
        }

        String controls = Component.translatable("menu.iaf.controls").getString();
        graphics.text(font, controls, width / 2 - font.width(controls) / 2, sheetBottom - 16,
                (0xA0 << 24) | style.ink, false);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (IgnemAdFerrumClient.OPEN_MAP_KEY.matches(event)) {
            openMap();
            return true;
        }
        return super.keyPressed(event);
    }

    public void openMap() {
        minecraft.setScreen(new FullMapScreen(this));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    /** An entry's click area; the screen draws the entry itself. */
    private static final class EntryButton extends AbstractButton {
        private final Runnable action;

        private EntryButton(int x, int y, Component label, Runnable action) {
            super(x, y, ENTRY_WIDTH, ENTRY_HEIGHT, label);
            this.action = action;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            // drawn by the screen
        }

        @Override
        public void onPress(InputWithModifiers input) {
            action.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }
}
