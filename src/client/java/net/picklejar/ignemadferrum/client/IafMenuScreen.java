package net.picklejar.ignemadferrum.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;

import java.util.ArrayList;
import java.util.List;

public class IafMenuScreen extends Screen {
    private static final Identifier GUI_ICONS_ATLAS = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "gui/gui_icons_atlas.png");
    private static final int BUTTON_WIDTH = 60;
    private static final int BUTTON_HEIGHT = 48;
    private static final int BUTTON_GAP_X = 8;
    private static final int BUTTON_GAP_Y = 12;
    private static final int ICON_SIZE = 32;
    private static final int COLUMNS = 4;

    private final Screen parent;
    private final List<MenuButton> menuButtons = new ArrayList<>();

    private record MenuButton(Button button, int iconIndex, Component label, int x, int y) {}

    public IafMenuScreen(Screen parent) {
        super(Component.translatable("menu.iaf.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        menuButtons.clear();

        addMenuButton(0, "menu.iaf.info", 0, 0, false, () -> {});
        addMenuButton(1, "menu.iaf.settings", 1, 0, true,
                () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options, minecraft.level != null)));
        addMenuButton(2, "menu.iaf.quests", 2, 0, false, () -> {});
        addMenuButton(3, "menu.iaf.open_map", 3, 0, true, this::openMap);
        addMenuButton(4, "menu.iaf.factions", 0, 1, false, () -> {});
        addMenuButton(5, "menu.iaf.messages", 1, 1, false, () -> {});
        addMenuButton(6, "menu.iaf.guide", 2, 1, false, () -> {});
        addMenuButton(7, "menu.iaf.close", 3, 1, true, this::onClose);
    }

    private void addMenuButton(int iconIndex, String labelKey, int column, int row, boolean active, Runnable action) {
        int gridWidth = COLUMNS * BUTTON_WIDTH + (COLUMNS - 1) * BUTTON_GAP_X;
        int x = Math.max(8, (width - gridWidth) / 2) + column * (BUTTON_WIDTH + BUTTON_GAP_X);
        int y = height / 2 - 55 + row * (BUTTON_HEIGHT + BUTTON_GAP_Y);
        Component label = Component.translatable(labelKey);
        Button button = Button.builder(label, widget -> action.run())
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build();
        button.active = active;
        addRenderableWidget(button);
        menuButtons.add(new MenuButton(button, iconIndex, label, x, y));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title.getString(), width / 2, height / 2 - 86, 0xFFFFE6B0);
        for (MenuButton entry : menuButtons) {
            boolean hovered = entry.button().active
                    && mouseX >= entry.x() && mouseX < entry.x() + BUTTON_WIDTH
                    && mouseY >= entry.y() && mouseY < entry.y() + BUTTON_HEIGHT;
            int iconX = entry.x() + (BUTTON_WIDTH - ICON_SIZE) / 2;
            graphics.blit(RenderPipelines.GUI_TEXTURED, GUI_ICONS_ATLAS,
                    iconX, entry.y() + 1, entry.iconIndex() * ICON_SIZE, hovered ? ICON_SIZE : 0,
                    ICON_SIZE, ICON_SIZE, 256, 64);
            graphics.centeredText(font, entry.label().getString(), entry.x() + BUTTON_WIDTH / 2,
                    entry.y() + 35, entry.button().active ? 0xFFFFFFFF : 0xFF8C8170);
        }
        graphics.centeredText(font, Component.translatable("menu.iaf.controls").getString(),
                width / 2, height - 18, 0xFFCCCCCC);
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
}