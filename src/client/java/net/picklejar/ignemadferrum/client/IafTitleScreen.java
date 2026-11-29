package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class IafTitleScreen extends Screen {
    private static final Identifier BUTTON = texture("buttons/button.png");
    private static final Identifier BUTTON_HIGHLIGHTED = texture("buttons/button_highlighted.png");
    private static final Identifier BUTTON_DISABLED = texture("buttons/button_disabled.png");
    private static final Identifier TITLE_ORNAMENT = texture("buttons/title_ornament.png");
    private static final Identifier BRANDING = texture("branding/pickle_jar_badge.png");
    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ORNAMENT_WIDTH = 160;
    private static final int ORNAMENT_HEIGHT = 12;
    private static final int BRANDING_WIDTH = 78;
    private static final int BRANDING_HEIGHT = 22;
    private static final int BUTTON_GAP = 8;

    public IafTitleScreen() {
        super(Component.literal("Ignem Ad Ferrum"));
    }

    private static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "iaf_menu/" + path);
    }

    @Override
    protected void init() {
        clearWidgets();

        int buttonX = (width - BUTTON_WIDTH) / 2;
        int firstButtonY = height / 2 - (3 * BUTTON_HEIGHT + 2 * BUTTON_GAP) / 2;
        addRenderableWidget(new MenuButton(buttonX, firstButtonY, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable("menu.singleplayer"), BUTTON,
                () -> minecraft.setScreen(new SelectWorldScreen(this))));
        addRenderableWidget(new MenuButton(buttonX, firstButtonY + BUTTON_HEIGHT + BUTTON_GAP,
                BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("menu.multiplayer"), BUTTON,
                () -> minecraft.setScreen(new JoinMultiplayerScreen(this))));
        addRenderableWidget(new MenuButton(buttonX, firstButtonY + 2 * (BUTTON_HEIGHT + BUTTON_GAP),
                BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("menu.options"), BUTTON,
                () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options, false))));
        addRenderableWidget(new MenuButton(width - 80, height - 24, 72, 16,
                Component.translatable("menu.quit"), null, minecraft::stop));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        IafMenuScreens.renderBackground(graphics, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int ornamentX = (width - ORNAMENT_WIDTH) / 2;
        int firstButtonY = height / 2 - (3 * BUTTON_HEIGHT + 2 * BUTTON_GAP) / 2;
        int ornamentY = firstButtonY - ORNAMENT_HEIGHT - 8;
        int titleY = ornamentY - Minecraft.getInstance().font.lineHeight - 4;
        graphics.centeredText(Minecraft.getInstance().font, title.getString(), width / 2, titleY, 0xFFFFE6D0);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TITLE_ORNAMENT,
                ornamentX, ornamentY, 0, 0, ORNAMENT_WIDTH, ORNAMENT_HEIGHT,
                ORNAMENT_WIDTH, ORNAMENT_HEIGHT);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BRANDING,
                8, height - BRANDING_HEIGHT - 8, 0, 0, BRANDING_WIDTH, BRANDING_HEIGHT,
                BRANDING_WIDTH, BRANDING_HEIGHT);
    }

    @Override
    public void onClose() {}

    private static final class MenuButton extends AbstractButton {
        private final Identifier texture;
        private final Runnable action;

        private MenuButton(int x, int y, int width, int height, Component label,
                           Identifier texture, Runnable action) {
            super(x, y, width, height, label);
            this.texture = texture;
            this.action = action;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                       float partialTick) {
            if (texture != null) {
                Identifier stateTexture = !active ? BUTTON_DISABLED : isHoveredOrFocused()
                        ? BUTTON_HIGHLIGHTED : BUTTON;
                graphics.blit(RenderPipelines.GUI_TEXTURED, stateTexture,
                        getX(), getY(), 0, 0, width, height, BUTTON_WIDTH, BUTTON_HEIGHT,
                        BUTTON_WIDTH, BUTTON_HEIGHT);
            }

            int color = texture == null
                    ? (isHoveredOrFocused() ? 0xFFFFCF85 : 0xFFE0D4C1)
                    : 0xFFFFE6D0;
            graphics.centeredText(Minecraft.getInstance().font, getMessage().getString(),
                    getX() + width / 2, getY() + (height - Minecraft.getInstance().font.lineHeight) / 2, color);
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