package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.equipment.TooHeavyTho;
import net.picklejar.ignemadferrum.network.GuideS2C;
import net.picklejar.ignemadferrum.network.SettingC2S;
import net.picklejar.ignemadferrum.network.TimerModulesS2C;
import net.picklejar.ignemadferrum.settings.Features;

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

    private static int page;
    private int scroll;

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) Math.round(scrollY * 16);
        rebuildWidgets();
        return true;
    }
    private static final String[] PAGES = {"settings.iaf.page.map", "settings.iaf.page.look", "settings.iaf.page.notices", "settings.iaf.page.server"};

    @Override
    protected void init() {
        ClientSettings.load();
        if (minecraft.player == null && ServerLifecycleHooks.getCurrentServer() == null) {
            IgnemAdFerrum.showDefaults();
        }
        rows.clear();
        headings.clear();
        int rowCount = switch (page) {
            case 0 -> 6;
            case 1 -> 9;
            case 2 -> 1 + Notices.values().length;
            default -> 1 + Features.Feature.values().length + 9;
        };
        int headingCount = page == 3 ? 3 : 2;
        int sheetHeight = 30 + 16 + headingCount * 16 + rowCount * ROW_HEIGHT + 34;
        sheetLeft = (width - SHEET_WIDTH) / 2;
        sheetRight = sheetLeft + SHEET_WIDTH;
        int overflow = Math.max(0, sheetHeight + 12 - height);
        scroll = Math.clamp(scroll, 0, overflow);
        sheetTop = (overflow > 0 ? 6 : (height - sheetHeight) / 2) - scroll;
        sheetBottom = sheetTop + sheetHeight;

        int tabWidth = (SHEET_WIDTH - 2 * MARGIN_X) / PAGES.length;
        for (int i = 0; i < PAGES.length; i++) {
            int index = i;
            addRenderableWidget(new TabButton(sheetLeft + MARGIN_X + i * tabWidth, sheetTop + 26, tabWidth,
                    Component.translatable(PAGES[i]), i == page, () -> {
                        page = index;
                        scroll = 0;
                        rebuildWidgets();
                    }));
        }
        int y = sheetTop + 46;
        switch (page) {
            case 0 -> y = mapPage(y);
            case 1 -> y = lookPage(y);
            case 2 -> y = noticePage(y);
            default -> y = serverPage(y);
        }

        done = new DoneButton(width / 2 - 40, sheetBottom - 22, Component.translatable("gui.done"), this::onClose);
        addRenderableWidget(done);
    }

    private int mapPage(int y) {
        headings.add(new Heading("settings.iaf.section.map", y));
        y += 16;
        y = add(y, "settings.iaf.fog_theme", true, () -> themeName(CloudyClouds.theme()),
                () -> CloudyClouds.setTheme(nextTheme()));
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
        return y;
    }

    private int lookPage(int y) {
        headings.add(new Heading("settings.iaf.section.combat", y));
        y += 16;
        y = add(y, "settings.iaf.hit_strip", true, () -> yesNo(ClientSettings.showHitStrip),
                () -> ClientSettings.showHitStrip = !ClientSettings.showHitStrip);
        y = add(y, "settings.iaf.doll", true, () -> yesNo(ClientSettings.showDoll),
                () -> ClientSettings.showDoll = !ClientSettings.showDoll);
        if (minecraft.player != null && Features.on(Features.Feature.GUIDE)) {
            y = add(y, "settings.iaf.guide", true, () -> yesNo(!GuideS2C.shown.skipped()),
                    () -> minecraft.player.connection.sendCommand(GuideS2C.shown.skipped() ? "iaf guide resume" : "iaf guide skip"));
        }
        headings.add(new Heading("settings.iaf.section.look", y));
        y += 16;
        y = add(y, "settings.iaf.station_lean", true, () -> yesNo(ClientSettings.stationLean),
                () -> ClientSettings.stationLean = !ClientSettings.stationLean);
        y = add(y, "settings.iaf.grade_look", true, () -> yesNo(ClientSettings.gradeLook),
                () -> ClientSettings.gradeLook = !ClientSettings.gradeLook);
        y = add(y, "settings.iaf.worn_soiling", true, () -> yesNo(ClientSettings.wornSoiling), () -> {
            ClientSettings.wornSoiling = !ClientSettings.wornSoiling;
            WornLayer.clear();
        });
        y = add(y, "settings.iaf.smoke", true, () -> yesNo(ClientSettings.smoke),
                () -> ClientSettings.smoke = !ClientSettings.smoke);
        y = add(y, "settings.iaf.lush_grass", true, () -> yesNo(ClientSettings.lushGrass),
                () -> ClientSettings.lushGrass = !ClientSettings.lushGrass);
        y = add(y, "settings.iaf.leaves", true, () -> ClientSettings.leaves.label(),
                () -> ClientSettings.leaves = ClientSettings.leaves.next());
        return y;
    }

    private int noticePage(int y) {
        headings.add(new Heading("settings.iaf.section.notices", y));
        y += 16;
        y = add(y, "settings.iaf.notices", true, () -> yesNo(ClientSettings.showNotices), Notices::turnAll);
        headings.add(new Heading("settings.iaf.section.notice_kinds", y));
        y += 16;
        for (Notices notice : Notices.values()) {
            y = add(y, notice.label(), () -> ClientSettings.showNotices, () -> yesNo(notice.chosen), notice::turn);
        }
        return y;
    }

    private boolean canEdit() {
        return minecraft.getSingleplayerServer() != null || (minecraft.player != null
                && minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
    }

    private static void send(String key, String value) {
        ClientPacketDistributor.sendToServer(new SettingC2S(key, value));
    }

    private int serverPage(int y) {
        boolean edit = canEdit();
        headings.add(new Heading(edit ? "settings.iaf.section.gameplay"
                : minecraft.player == null ? "settings.iaf.section.gameplay_defaults" : "settings.iaf.section.gameplay_server", y));
        y += 16;
        y = add(y, "settings.iaf.inventory", edit,
                () -> Component.translatable("settings.iaf.inventory." + TooHeavyTho.preset.name().toLowerCase()).getString(),
                () -> send("inventory", TooHeavyTho.Preset.values()[(TooHeavyTho.preset.ordinal() + 1) % TooHeavyTho.Preset.values().length].name()));
        headings.add(new Heading("settings.iaf.section.systems", y));
        y += 16;
        for (Features.Feature feature : Features.Feature.values()) {
            y = add(y, "settings.iaf.feature." + feature.key(), () -> edit && Features.available(feature),
                    () -> yesNo(Features.chosen(feature)),
                    () -> send("feature." + feature.key(), Boolean.toString(!Features.chosen(feature))));
        }
        headings.add(new Heading("settings.iaf.section.timing", y));
        y += 16;
        y = add(y, "settings.iaf.timing", edit, () -> yesNo(InteractionProgressRenderer.isEnabled()),
                () -> send("timing.enabled", Boolean.toString(!InteractionProgressRenderer.isEnabled())));
        y = add(y, "settings.iaf.hold_to_use", edit, () -> yesNo(InteractionProgressRenderer.isHoldToUse()),
                () -> send("timing.hold", Boolean.toString(!InteractionProgressRenderer.isHoldToUse())));
        y = add(y, "settings.iaf.skip_creative", edit, () -> yesNo(InteractionProgressRenderer.isSkipInCreative()),
                () -> send("timing.skip_creative", Boolean.toString(!InteractionProgressRenderer.isSkipInCreative())));
        y = add(y, "settings.iaf.duration", edit, () -> "×" + trim(InteractionProgressRenderer.getGlobalMultiplier()),
                () -> send("timing.multiplier", Double.toString(nextMultiplier(InteractionProgressRenderer.getGlobalMultiplier()))));
        y = add(y, "settings.iaf.breaking", edit, () -> yesNo(TimerModulesS2C.breakingOn),
                () -> send("timing.breaking", Boolean.toString(!TimerModulesS2C.breakingOn)));
        y = add(y, "settings.iaf.breaking_duration", edit, () -> "×" + trim(TimerModulesS2C.breakingMultiplier),
                () -> send("timing.breaking_multiplier", Double.toString(nextMultiplier(TimerModulesS2C.breakingMultiplier))));
        y = add(y, "settings.iaf.bare_hand", edit, () -> yesNo(TimerModulesS2C.bareHandHurts),
                () -> send("timing.bare_hand", Boolean.toString(!TimerModulesS2C.bareHandHurts)));
        y = add(y, "settings.iaf.crafting", edit, () -> yesNo(TimerModulesS2C.craftingOn),
                () -> send("timing.crafting", Boolean.toString(!TimerModulesS2C.craftingOn)));
        y = add(y, "settings.iaf.crafting_duration", edit, () -> "×" + trim(TimerModulesS2C.craftingMultiplier),
                () -> send("timing.crafting_multiplier", Double.toString(nextMultiplier(TimerModulesS2C.craftingMultiplier))));
        return y;
    }

    private final class TabButton extends AbstractButton {
        private final boolean shown;
        private final Runnable action;

        private TabButton(int x, int y, int width, Component label, boolean shown, Runnable action) {
            super(x, y, width, 12, label);
            this.shown = shown;
            this.action = action;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            String text = getMessage().getString();
            int x = getX() + (width - font.width(text)) / 2;
            boolean lit = shown || isHoveredOrFocused();
            graphics.text(font, text, x, getY() + 2, lit ? PaperUi.accent() : PaperUi.ink(), false);
            if (shown) {
                graphics.fill(getX() + 4, getY() + 12, getX() + width - 4, getY() + 13, PaperUi.accent());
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

    private int add(int y, String key, boolean active, Supplier<String> value, Runnable change) {
        return add(y, key, () -> active, value, change);
    }

    private int add(int y, String key, BooleanSupplier usable, Supplier<String> value, Runnable change) {
        Row row = new Row(sheetLeft + MARGIN_X, y, SHEET_WIDTH - 2 * MARGIN_X, Component.translatable(key), usable, value,
                () -> {
                    change.run();
                    ClientSettings.save();
                });
        addRenderableWidget(row);
        rows.add(row);
        return y + ROW_HEIGHT;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        PaperUi.sheet(graphics, "settings", sheetLeft, sheetTop, sheetRight, sheetBottom);
        PaperUi.heading(graphics, font, title.getString(), width / 2, sheetTop + 12,
                sheetLeft + MARGIN_X, sheetRight - MARGIN_X);
        rows.forEach(row -> row.active = row.usable.getAsBoolean());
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
        LushLook.refresh();
    }

    private static CloudyClouds.Theme nextTheme() {
        CloudyClouds.Theme[] all = CloudyClouds.Theme.values();
        return all[(CloudyClouds.theme().ordinal() + 1) % all.length];
    }

    private static String themeName(CloudyClouds.Theme theme) {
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

    private final class Row extends AbstractButton {
        private final BooleanSupplier usable;
        private final Supplier<String> value;
        private final Runnable change;

        private Row(int x, int y, int width, Component label, BooleanSupplier usable, Supplier<String> value, Runnable change) {
            super(x, y, width, ROW_HEIGHT, label);
            this.usable = usable;
            this.active = usable.getAsBoolean();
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
