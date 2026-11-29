package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.renderer.Panorama;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.CubeMapTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class IafMenuScreens {
    private static final Identifier PANORAMA_TEXTURE = Identifier.withDefaultNamespace(
            "textures/gui/title/background/panorama");
    private static final Identifier PANORAMA_SOURCE = texture("panorama/panorama");
    private static final Identifier SMOKE = texture("animation/menu_smoke_tile.png");
    private static final Identifier FAR_EMBERS = texture("animation/menu_embers_far_tile.png");
    private static final Identifier NEAR_EMBERS = texture("animation/menu_embers_near_tile.png");
    private static final int TILE_SIZE = 256;
    private static final Panorama PANORAMA = new Panorama();
    private static boolean panoramaRegistered;

    private IafMenuScreens() {}

    private static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "iaf_menu/" + path);
    }

    public static void onScreenBackground(ScreenEvent.Render.Background event) {
        Screen screen = event.getScreen();
        if (screen instanceof SelectWorldScreen || screen instanceof JoinMultiplayerScreen
                || screen instanceof OptionsScreen) {
            renderBackground(event.getGuiGraphics(), screen.width, screen.height);
        }
    }

    public static void renderBackground(GuiGraphicsExtractor graphics, int width, int height) {
        if (!panoramaRegistered) {
            Minecraft.getInstance().getTextureManager().registerAndLoad(
                    PANORAMA_TEXTURE, new CubeMapTexture(PANORAMA_SOURCE));
            panoramaRegistered = true;
        }

        PANORAMA.extractRenderState(graphics, width, height, true);
        long time = System.currentTimeMillis();
        renderMovingTile(graphics, SMOKE, width, height, time, 150_000L, 220_000L);
        renderMovingTile(graphics, FAR_EMBERS, width, height, time, 110_000L, 170_000L);
        renderMovingTile(graphics, NEAR_EMBERS, width, height, time, 48_000L, 72_000L);
    }

    private static void renderMovingTile(GuiGraphicsExtractor graphics, Identifier texture,
                                         int width, int height, long time, long horizontalPeriod,
                                         long verticalPeriod) {
        int offsetX = (int) (time % horizontalPeriod * TILE_SIZE / horizontalPeriod);
        int offsetY = (int) (time % verticalPeriod * TILE_SIZE / verticalPeriod);
        for (int y = -offsetY; y < height; y += TILE_SIZE) {
            for (int x = -offsetX; x < width; x += TILE_SIZE) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, texture,
                        x, y, TILE_SIZE, TILE_SIZE, 0, 0, TILE_SIZE, TILE_SIZE,
                        TILE_SIZE, TILE_SIZE);
            }
        }
    }
}