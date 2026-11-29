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

import java.util.Random;

public final class IafMenuScreens {
    private static final Identifier PANORAMA_TEXTURE = Identifier.withDefaultNamespace(
            "textures/gui/title/background/panorama");
    private static final Identifier PANORAMA_SOURCE = texture("panorama/panorama");
    private static final Identifier PANORAMA_FALLBACK = texture("panorama/scene_equirect_source.png");
    private static final Identifier SMOKE = texture("animation/menu_smoke_tile.png");
    private static final Identifier FAR_EMBERS = texture("animation/menu_embers_far_tile.png");
    private static final Identifier NEAR_EMBERS = texture("animation/menu_embers_near_tile.png");
    private static final Identifier EMBER_SPRITES = texture("animation/ember_sprites.png");
    private static final int TILE_SIZE = 256;
    private static final int EMBER_CELL_SIZE = 9;
    private static final int EMBER_COLUMNS = 4;
    private static final int EMBER_ROWS = 3;
    private static final int EMBER_SHEET_WIDTH = EMBER_COLUMNS * EMBER_CELL_SIZE;
    private static final int EMBER_SHEET_HEIGHT = EMBER_ROWS * EMBER_CELL_SIZE;
    private static final Panorama PANORAMA = new Panorama();
    private static final EmberLayer FAR_EMBER_ANIMATION = createEmberLayer(
            120, 0, 4_000, 8_000, 22, 42, 2, 6, 0.6, 1.5, 3.5, 0x1A2B3C4D);
    private static final EmberLayer MID_EMBER_ANIMATION = createEmberLayer(
            48, 1, 8_000, 8_000, 36, 66, 3, 9, 0.55, 0, 0, 0x2B3C4D5E);
    private static final EmberLayer NEAR_EMBER_ANIMATION = createEmberLayer(
            12, 2, 8_000, 8_000, 55, 95, 5, 12, 0.36, 0, 0, 0x3C4D5E6F);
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

        if (isPanoramaReady()) {
            PANORAMA.extractRenderState(graphics, width, height, true);
        } else {
            graphics.blit(RenderPipelines.GUI_TEXTURED, PANORAMA_FALLBACK,
                    0, 0, width, height, 0, 0, 1024, 512, 1024, 512);
        }
        long time = System.currentTimeMillis();
        renderMovingTile(graphics, SMOKE, width, height, time, 150_000L, 220_000L);
        renderMovingTile(graphics, FAR_EMBERS, width, height, time, 110_000L, 170_000L);
        renderMovingTile(graphics, NEAR_EMBERS, width, height, time, 48_000L, 72_000L);
        renderEmbers(graphics, width, height, time);
    }

    private static boolean isPanoramaReady() {
        try {
            Minecraft.getInstance().getTextureManager().getTexture(PANORAMA_TEXTURE).getTextureView();
            return true;
        } catch (IllegalStateException exception) {
            return false;
        }
    }

    private static EmberLayer createEmberLayer(int count, int spriteRow, int minLifetimeMillis,
                                                int maxLifetimeMillis, int minRise, int maxRise,
                                                int minSway, int maxSway, double maxAlpha,
                                                double minFlickerHz, double maxFlickerHz, long seed) {
        Random random = new Random(seed);
        Ember[] embers = new Ember[count];
        for (int i = 0; i < count; i++) {
            int lifetime = minLifetimeMillis + random.nextInt(maxLifetimeMillis - minLifetimeMillis + 1);
            embers[i] = new Ember(random.nextDouble(), random.nextDouble(),
                    random.nextDouble() * lifetime, lifetime,
                    minRise + random.nextInt(maxRise - minRise + 1),
                    minSway + random.nextInt(maxSway - minSway + 1),
                    random.nextDouble() * Math.PI * 2,
                    minFlickerHz == 0 ? 0 : minFlickerHz + random.nextDouble() * (maxFlickerHz - minFlickerHz),
                    random.nextDouble() * Math.PI * 2);
        }
        return new EmberLayer(embers, spriteRow, maxAlpha);
    }

    private static void renderEmbers(GuiGraphicsExtractor graphics, int width, int height, long time) {
        renderEmberLayer(graphics, width, height, time, FAR_EMBER_ANIMATION);
        renderEmberLayer(graphics, width, height, time, MID_EMBER_ANIMATION);
        renderEmberLayer(graphics, width, height, time, NEAR_EMBER_ANIMATION);
    }

    private static void renderEmberLayer(GuiGraphicsExtractor graphics, int width, int height, long time,
                                         EmberLayer layer) {
        for (Ember ember : layer.embers()) {
            double age = (time + ember.phaseMillis()) % ember.lifetimeMillis() / ember.lifetimeMillis();
            double life = Math.pow(Math.sin(Math.PI * age), 0.8);
            double flicker = ember.flickerHz() == 0 ? 1
                    : 0.75 + 0.25 * Math.sin(time * ember.flickerHz() * Math.PI * 2 / 1_000
                    + ember.flickerPhase());
            double alpha = life * flicker * layer.maxAlpha();
            if (alpha < 0.025) {
                continue;
            }

            int stage = age < 0.22 ? 0 : age < 0.55 ? 1 : age < 0.8 ? 2 : 3;
            int x = (int) Math.round(ember.x() * width
                    + Math.sin(age * Math.PI * 2 + ember.swayPhase()) * ember.sway()) - EMBER_CELL_SIZE / 2;
            int y = (int) Math.round(ember.y() * height - age * ember.rise()) - EMBER_CELL_SIZE / 2;
            int tint = (Math.round((float) alpha * 255) << 24) | 0x00FFFFFF;
            graphics.blit(RenderPipelines.GUI_TEXTURED, EMBER_SPRITES,
                    x, y, stage * EMBER_CELL_SIZE, layer.spriteRow() * EMBER_CELL_SIZE,
                    EMBER_CELL_SIZE, EMBER_CELL_SIZE, EMBER_CELL_SIZE, EMBER_CELL_SIZE,
                    EMBER_SHEET_WIDTH, EMBER_SHEET_HEIGHT, tint);
        }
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

    private record Ember(double x, double y, double phaseMillis, int lifetimeMillis,
                         int rise, int sway, double swayPhase, double flickerHz, double flickerPhase) {}

    private record EmberLayer(Ember[] embers, int spriteRow, double maxAlpha) {}
}