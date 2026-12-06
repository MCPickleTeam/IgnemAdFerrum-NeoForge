package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.config.TimingConfig;

/**
 * The mod's settings, on a sheet of paper: the player's own map settings, and the interaction timing, which can be
 * changed only on the player's own world (on a server it is the server's and is only shown).
 */
public class IafSettingsScreen extends Screen {
    private static final int SHEET_WIDTH = 300;
    private static final int ROW_HEIGHT = 13;
    private static final int MARGIN_X = 22;
    private static final double[] MULTIPLIERS = {0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 3.0};

    private final Screen parent;
    private final List<Row> rows = new ArrayList<>();
    private final List<Heading> headings = new ArrayList<>();
    private int sheetLeft;
    private int sheetTop;
    private int sheetRight;
    private int sheetBottom;
    private DoneButton done;

    private record Heading(String key, int y) {}

    public IafSettingsScreen(Screen parent) {
        super(Component.translatable("settings.iaf.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientSettings.load();
        rows.clear();
        headings.clear();
        boolean ownWorld = minecraft.getSingleplayerServer() != null;
        int rowCount = 6 + 2 + 4;
        int sheetHeight = 30 + 3 * 16 + rowCount * ROW_HEIGHT + 34;
        sheetLeft = (width - SHEET_WIDTH) / 2;
        sheetRight = sheetLeft + SHEET_WIDTH;
        sheetTop = Math.max(14, (height - sheetHeight) / 2);
        sheetBottom = sheetTop + sheetHeight;

        int y = sheetTop + 30;
        headings.add(new Heading("settings.iaf.section.map", y));
        y += 16;
        y = add(y, "settings.iaf.fog_theme", true, () -> themeName(MapFog.theme()),
                () -> MapFog.setTheme(nextTheme()));
        y = add(y, "settings.iaf.sepia", true, () -> yesNo(ClientSettings.sepiaMap),
                () -> ClientSettings.sepiaMap = !ClientSettings.sepiaMap);
        y = add(y, "settings.iaf.labels", true, () -> yesNo(ClientSettings.showLabels),
                () -> ClientSettings.showLabels = !ClientSettings.showLabels);
        y = add(y, "settings.iaf.waypoints", true, () -> yesNo(ClientSettings.showWaypoints),
                () -> ClientSettings.showWaypoints = !ClientSettings.showWaypoints);
        y = add(y, "settings.iaf.hidden_waypoints", true, () -> yesNo(ClientSettings.showHiddenWaypoints),
                () -> ClientSettings.showHiddenWaypoints = !ClientSettings.showHiddenWaypoints);
        y = add(y, "settings.iaf.player_marker", true, () -> yesNo(ClientSettings.showPlayerMarker),
                () -> ClientSettings.showPlayerMarker = !ClientSettings.showPlayerMarker);

        headings.add(new Heading("settings.iaf.section.combat", y));
        y += 16;
        y = add(y, "settings.iaf.hit_strip", true, () -> yesNo(ClientSettings.showHitStrip),
                () -> ClientSettings.showHitStrip = !ClientSettings.showHitStrip);
        y = add(y, "settings.iaf.doll", true, () -> yesNo(ClientSettings.showDoll),
                () -> ClientSettings.showDoll = !ClientSettings.showDoll);

        headings.add(new Heading(ownWorld ? "settings.iaf.section.timing" : "settings.iaf.section.timing_server", y));
        y += 16;
        y = add(y, "settings.iaf.timing", ownWorld, () -> yesNo(InteractionProgressRenderer.isEnabled()),
                () -> changeTiming(timing -> timing.setEnabled(!timing.isEnabled())));
        y = add(y, "settings.iaf.hold_to_use", ownWorld, () -> yesNo(InteractionProgressRenderer.isHoldToUse()),
                () -> changeTiming(timing -> timing.setHoldToUse(!timing.isHoldToUse())));
        y = add(y, "settings.iaf.skip_creative", ownWorld, () -> yesNo(InteractionProgressRenderer.isSkipInCreative()),
                () -> changeTiming(timing -> timing.setSkipInCreative(!timing.isSkipInCreative())));
        add(y, "settings.iaf.duration", ownWorld,
                () -> "×" + trim(InteractionProgressRenderer.getGlobalMultiplier()),
                () -> changeTiming(timing -> timing.setGlobalMultiplier(nextMultiplier(timing.getGlobalMultiplier()))));

        done = new DoneButton(width / 2 - 40, sheetBottom - 22, Component.translatable("gui.done"), this::onClose);
        addRenderableWidget(done);
    }

    private int add(int y, String key, boolean active, Supplier<String> value, Runnable change) {
        Row row = new Row(sheetLeft + MARGIN_X, y, SHEET_WIDTH - 2 * MARGIN_X, Component.translatable(key), value,
                () -> {
                    change.run();
                    ClientSettings.save();
                });
        row.active = active;
        addRenderableWidget(row);
        rows.add(row);
        return y + ROW_HEIGHT;
    }

    private void changeTiming(java.util.function.Consumer<TimingConfig> change) {
        MinecraftServer server = minecraft.getSingleplayerServer();
        TimingConfig timing = ModConfigs.getTiming();
        if (server == null || timing == null) {
            return;
        }
        change.accept(timing);
        IgnemAdFerrum.applyTimingChange(server);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        PaperUi.sheet(graphics, "settings", sheetLeft, sheetTop, sheetRight, sheetBottom);
        PaperUi.heading(graphics, font, title.getString(), width / 2, sheetTop + 12,
                sheetLeft + MARGIN_X, sheetRight - MARGIN_X);
        for (Heading heading : headings) {
            String text = Component.translatable(heading.key()).getString();
            graphics.text(font, text, sheetLeft + MARGIN_X, heading.y() + 3, PaperUi.accent(), false);
            graphics.fill(sheetLeft + MARGIN_X, heading.y() + 13, sheetRight - MARGIN_X, heading.y() + 14,
                    PaperUi.faded(0x60));
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private static MapFog.Theme nextTheme() {
        MapFog.Theme[] all = MapFog.Theme.values();
        return all[(MapFog.theme().ordinal() + 1) % all.length];
    }

    private static String themeName(MapFog.Theme theme) {
        return Component.translatable("settings.iaf.fog_theme." + theme.name().toLowerCase()).getString();
    }

    private static String yesNo(boolean value) {
        return Component.translatable(value ? "options.on" : "options.off").getString();
    }

    private static double nextMultiplier(double current) {
        for (double candidate : MULTIPLIERS) {
            if (candidate > current + 1e-6) {
                return candidate;
            }
        }
        return MULTIPLIERS[0];
    }

    private static String trim(double value) {
        return value == Math.rint(value) ? Integer.toString((int) value) : Double.toString(value);
    }

    /** A setting: its name in ink on the left, its value in oxblood on the right; a click changes it. */
    private final class Row extends AbstractButton {
        private final Supplier<String> value;
        private final Runnable change;

        private Row(int x, int y, int width, Component label, Supplier<String> value, Runnable change) {
            super(x, y, width, ROW_HEIGHT, label);
            this.value = value;
            this.change = change;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean hovered = active && isHoveredOrFocused();
            int text = active ? PaperUi.ink() : PaperUi.faded(0x80);
            graphics.text(font, getMessage(), getX(), getY() + 2, text, false);
            String shown = value.get();
            int valueWidth = font.width(shown);
            int valueX = getX() + width - valueWidth - 8;
            graphics.text(font, shown, valueX, getY() + 2, active ? PaperUi.accent() : PaperUi.faded(0x80), false);
            if (hovered) {
                graphics.fill(getX(), getY() + 11, getX() + width, getY() + 12, PaperUi.faded(0x70));
                PaperUi.diamond(graphics, valueX - 6, getY() + 5, PaperUi.accent());
                PaperUi.diamond(graphics, getX() + width - 3, getY() + 5, PaperUi.accent());
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            change.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }

    /** "Done", in ink, oxblood with diamonds when under the mouse. */
    private final class DoneButton extends AbstractButton {
        private final Runnable action;

        private DoneButton(int x, int y, Component label, Runnable action) {
            super(x, y, 80, 12, label);
            this.action = action;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean hovered = isHoveredOrFocused();
            String text = getMessage().getString();
            int textWidth = font.width(text);
            int x = getX() + (width - textWidth) / 2;
            graphics.text(font, text, x, getY() + 2, hovered ? PaperUi.accent() : PaperUi.ink(), false);
            if (hovered) {
                PaperUi.diamond(graphics, x - 6, getY() + 5, PaperUi.accent());
                PaperUi.diamond(graphics, x + textWidth + 5, getY() + 5, PaperUi.accent());
            }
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
