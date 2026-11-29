package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;
import net.picklejar.ignemadferrum.common.map.MapProjection;
import net.picklejar.ignemadferrum.map.MapDescriptorLoader;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class FullMapScreen extends Screen {
    private static final Identifier MAP_CONFIG_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "maps/terral_map");
    private static final Identifier MAP_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "dynamic/world_map");
    private static final Identifier MAP_SCREEN_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "gui/terrumbra_map_screen.png");
    private static final Identifier TERRUMBRA_FRAME_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "gui/terrumbra_conquest_frame.png");

    private static boolean mapLoadAttempted;
    private static MapProjection projection;
    private static int mapWidth;
    private static int mapHeight;
    private static String loadError;

    private static final double MIN_ZOOM = 1.0;
    private static final double MAX_ZOOM = 14.0;
    private static final int FRAME_COLOR = 0xFF17110C;
    private static final int FRAME_TRIM_COLOR = 0xFF987344;
    private static final int MAP_WIDGET_SIZE = 10;
    private static final int MAP_TEXTURE_SIZE = 256;
    private static final int PLAYER_MARKER_U = 0;
    private static final int PLAYER_MARKER_V = 200;
    private static final int COMPASS_U = 224;
    private static final int COMPASS_V = 200;
    private static final int COMPASS_SIZE = 32;
    private static final List<MapWaypoint> waypoints = new ArrayList<>();
    private static boolean showPlayerMarker = true;
    private static boolean showWaypoints = true;
    private static boolean showHiddenWaypoints;
    private static boolean showWaypointLabels = true;
    private static boolean sepiaMap;

    private final Screen parent;
    private final List<MapControl> controls = new ArrayList<>();
    private int viewportX;
    private int viewportY;
    private int viewportWidth;
    private int viewportHeight;
    private int mapX;
    private int mapY;
    private int drawnMapWidth;
    private int drawnMapHeight;
    private double zoom = 1.0;
    private double panX;
    private double panY;
    private boolean dragging;
    private boolean dragMoved;
    private double dragStartX;
    private double dragStartY;
    private int targetPixelX = -1;
    private int targetPixelZ = -1;
    private boolean initialViewConfigured;
    private boolean compactView;
    private int selectedWaypoint = -1;

    private enum MapAction {
        ADD_WAYPOINT, DELETE_WAYPOINT, RENAME_WAYPOINT, SHARE_WAYPOINT, HIDE_WAYPOINT,
        UNHIDE_WAYPOINT, TOGGLE_PLAYER, TOGGLE_WAYPOINTS, TOGGLE_HIDDEN_WAYPOINTS,
        TOGGLE_LABELS, TOGGLE_SEPIA, TOGGLE_FULLSCREEN, ZOOM_IN, ZOOM_OUT, FIT,
        CENTER_PLAYER, CLOSE
    }

    private record MapControl(MapAction action, int x, int y, int textureU, int textureV, String tooltipKey) {}

    private record MapWaypoint(int pixelX, int pixelZ, String name, boolean hidden) {
        private MapWaypoint withName(String newName) {
            return new MapWaypoint(pixelX, pixelZ, newName, hidden);
        }

        private MapWaypoint withHidden(boolean newHidden) {
            return new MapWaypoint(pixelX, pixelZ, name, newHidden);
        }
    }

    public FullMapScreen(Screen parent) {
        super(Component.translatable("map.iaf.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        loadMap(minecraft);
        calculateMapBounds();
        controls.clear();
        controls.add(new MapControl(MapAction.ZOOM_IN, 6, 6, 30, 0, "map.iaf.zoom_in"));
        controls.add(new MapControl(MapAction.ZOOM_OUT, 6, 20, 40, 0, "map.iaf.zoom_out"));
        controls.add(new MapControl(MapAction.FIT, 20, 20, -1, 0, "map.iaf.fit"));
        controls.add(new MapControl(MapAction.CENTER_PLAYER, 34, 20, -1, 0, "map.iaf.center_player"));
        controls.add(new MapControl(MapAction.CLOSE, 48, 20, -1, 0, "map.iaf.back"));
        controls.add(new MapControl(MapAction.TOGGLE_FULLSCREEN, 20, 6, 50, 0, "map.iaf.fullscreen"));
        controls.add(new MapControl(MapAction.TOGGLE_SEPIA, 34, 6, 60, 0, "map.iaf.sepia"));
        controls.add(new MapControl(MapAction.TOGGLE_LABELS, -72, 6, 70, 0, "map.iaf.toggle_labels"));
        controls.add(new MapControl(MapAction.TOGGLE_WAYPOINTS, -58, 6, 80, 0, "map.iaf.toggle_waypoints"));
        controls.add(new MapControl(MapAction.TOGGLE_PLAYER, -44, 6, 90, 0, "map.iaf.toggle_player"));
        controls.add(new MapControl(MapAction.TOGGLE_HIDDEN_WAYPOINTS, -30, 6, 100, 0,
                "map.iaf.toggle_hidden_waypoints"));
        controls.add(new MapControl(MapAction.ADD_WAYPOINT, -16, 6, 0, 0, "map.iaf.add_waypoint"));
        controls.add(new MapControl(MapAction.DELETE_WAYPOINT, -16, 20, 10, 0, "map.iaf.delete_waypoint"));
        controls.add(new MapControl(MapAction.RENAME_WAYPOINT, -16, 34, 0, 20, "map.iaf.rename_waypoint"));
        controls.add(new MapControl(MapAction.SHARE_WAYPOINT, -16, 48, 10, 10, "map.iaf.share_waypoint"));
        controls.add(new MapControl(MapAction.HIDE_WAYPOINT, -30, 20, 20, 0, "map.iaf.hide_waypoint"));
        controls.add(new MapControl(MapAction.UNHIDE_WAYPOINT, -30, 20, 20, 10, "map.iaf.unhide_waypoint"));

        if (!initialViewConfigured && projection != null) {
            zoom = MIN_ZOOM;
            panX = 0;
            panY = 0;
            updateMapDimensions();
            updateMapPosition();
            initialViewConfigured = true;
        }
    }

    private static void loadMap(Minecraft minecraft) {
        if (mapLoadAttempted) {
            return;
        }
        mapLoadAttempted = true;

        try {
            MapDescriptor config = MapDescriptorLoader.load(minecraft.getResourceManager(), MAP_CONFIG_ID);
            Identifier mapId = Identifier.tryParse(config.map());
            if (mapId == null) {
                throw new IOException("Invalid map identifier: " + config.map());
            }

            InputStream mapInput;
            var resource = minecraft.getResourceManager().getResource(mapId);
            if (resource.isPresent()) {
                mapInput = resource.get().open();
            } else {
                String classpathPath = "/data/" + mapId.getNamespace() + "/" + mapId.getPath();
                mapInput = FullMapScreen.class.getResourceAsStream(classpathPath);
                if (mapInput == null) {
                    throw new IOException("Map resource not found: " + mapId);
                }
            }

            NativeImage image;
            try (InputStream input = mapInput) {
                image = NativeImage.read(input);
            }

            int loadedMapWidth = image.getWidth();
            int loadedMapHeight = image.getHeight();
            MapProjection loadedProjection = new MapProjection(
                    config.blocksPerPixel(), config.originX(), config.originZ(), loadedMapWidth, loadedMapHeight);
            minecraft.getTextureManager().register(MAP_TEXTURE_ID,
                    new DynamicTexture(() -> "IAF world map", image));
            mapWidth = loadedMapWidth;
            mapHeight = loadedMapHeight;
            projection = loadedProjection;
        } catch (IOException | RuntimeException exception) {
            loadError = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        }
    }

    private void calculateMapBounds() {
        viewportWidth = Math.max(1, width - (compactView ? 128 : 16));
        viewportHeight = Math.max(1, height - (compactView ? 96 : 16));
        viewportX = (width - viewportWidth) / 2;
        viewportY = (height - viewportHeight) / 2;
        if (projection == null) {
            return;
        }
        updateMapDimensions();
        clampPan();
        updateMapPosition();
    }

    private void updateMapDimensions() {
        double fitScale = Math.min(viewportWidth / (double) mapWidth, viewportHeight / (double) mapHeight);
        double scale = fitScale * zoom;
        drawnMapWidth = Math.max(1, (int) Math.round(mapWidth * scale));
        drawnMapHeight = Math.max(1, (int) Math.round(mapHeight * scale));
    }

    private void updateMapPosition() {
        mapX = viewportX + (viewportWidth - drawnMapWidth) / 2 + (int) Math.round(panX);
        mapY = viewportY + (viewportHeight - drawnMapHeight) / 2 + (int) Math.round(panY);
    }

    private void clampPan() {
        int centeredX = viewportX + (viewportWidth - drawnMapWidth) / 2;
        int centeredY = viewportY + (viewportHeight - drawnMapHeight) / 2;
        if (drawnMapWidth <= viewportWidth) {
            panX = 0;
        } else {
            panX = Math.clamp(panX, viewportX + viewportWidth - centeredX - drawnMapWidth,
                    viewportX - centeredX);
        }
        if (drawnMapHeight <= viewportHeight) {
            panY = 0;
        } else {
            panY = Math.clamp(panY, viewportY + viewportHeight - centeredY - drawnMapHeight,
                    viewportY - centeredY);
        }
    }

    private void zoomAt(double mouseX, double mouseY, double factor) {
        if (projection == null) {
            return;
        }

        double mapPixelX = (mouseX - mapX) / (drawnMapWidth / (double) mapWidth);
        double mapPixelY = (mouseY - mapY) / (drawnMapHeight / (double) mapHeight);
        zoom = Math.clamp(zoom * factor, MIN_ZOOM, MAX_ZOOM);
        updateMapDimensions();
        int centeredX = viewportX + (viewportWidth - drawnMapWidth) / 2;
        int centeredY = viewportY + (viewportHeight - drawnMapHeight) / 2;
        panX = mouseX - centeredX - mapPixelX * (drawnMapWidth / (double) mapWidth);
        panY = mouseY - centeredY - mapPixelY * (drawnMapHeight / (double) mapHeight);
        clampPan();
        updateMapPosition();
    }

    private void centerOnPlayer() {
        var player = Minecraft.getInstance().player;
        if (player == null || projection == null) {
            return;
        }

        zoom = Math.max(zoom, 2.0);
        centerOnPlayerAtCurrentZoom();
    }

    private void fitMap() {
        zoom = MIN_ZOOM;
        panX = 0;
        panY = 0;
        updateMapDimensions();
        clampPan();
        updateMapPosition();
    }

    private void centerOnPlayerAtCurrentZoom() {
        var player = Minecraft.getInstance().player;
        if (player == null || projection == null) {
            return;
        }

        calculateMapBounds();
        double pixelX = (player.getX() - projection.getOriginX()) / projection.getScale();
        double pixelZ = (player.getZ() - projection.getOriginZ()) / projection.getScale();
        int centeredX = viewportX + (viewportWidth - drawnMapWidth) / 2;
        int centeredY = viewportY + (viewportHeight - drawnMapHeight) / 2;
        panX = viewportX + viewportWidth / 2.0 - centeredX
                - pixelX * (drawnMapWidth / (double) mapWidth);
        panY = viewportY + viewportHeight / 2.0 - centeredY
                - pixelZ * (drawnMapHeight / (double) mapHeight);
        clampPan();
        updateMapPosition();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        graphics.fill(0, 0, width, height, 0xFF100C08);

        if (projection == null) {
            drawMapFrame(graphics);
            graphics.centeredText(font, Component.translatable("map.iaf.load_error").getString(),
                    width / 2, height / 2 - 10, 0xFFFF8C72);
            if (loadError != null) {
                graphics.centeredText(font, loadError, width / 2, height / 2 + 4, 0xFFCCCCCC);
            }
            drawControls(graphics, mouseX, mouseY);
            return;
        }

        graphics.fill(viewportX + 2, viewportY + 2,
                viewportX + viewportWidth - 2, viewportY + viewportHeight - 2, 0xFF243B42);
        graphics.enableScissor(viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight);
        graphics.blit(RenderPipelines.GUI_TEXTURED, MAP_TEXTURE_ID, mapX, mapY,
                0.0F, 0.0F, drawnMapWidth, drawnMapHeight, mapWidth, mapHeight, mapWidth, mapHeight);

        if (hasTarget()) {
            int targetX = mapX + (int) Math.round((targetPixelX + 0.5) * drawnMapWidth / mapWidth);
            int targetY = mapY + (int) Math.round((targetPixelZ + 0.5) * drawnMapHeight / mapHeight);
            drawMapMarker(graphics, targetX, targetY, true);
        }

        var player = Minecraft.getInstance().player;
        if (player != null) {
            double pixelX = (player.getX() - projection.getOriginX()) / projection.getScale();
            double pixelZ = (player.getZ() - projection.getOriginZ()) / projection.getScale();
            boolean playerOnMap = pixelX >= 0 && pixelX < mapWidth && pixelZ >= 0 && pixelZ < mapHeight;

            if (playerOnMap && showPlayerMarker) {
                int markerX = mapX + (int) Math.round((pixelX + 0.5) * drawnMapWidth / mapWidth);
                int markerY = mapY + (int) Math.round((pixelZ + 0.5) * drawnMapHeight / mapHeight);
                drawAtlasMarker(graphics, markerX, markerY);
            }
        }

        if (showWaypoints) {
            for (int index = 0; index < waypoints.size(); index++) {
                MapWaypoint waypoint = waypoints.get(index);
                if (waypoint.hidden() && !showHiddenWaypoints) {
                    continue;
                }
                int markerX = mapX + (int) Math.round((waypoint.pixelX() + 0.5) * drawnMapWidth / mapWidth);
                int markerY = mapY + (int) Math.round((waypoint.pixelZ() + 0.5) * drawnMapHeight / mapHeight);
                boolean selected = index == selectedWaypoint;
                drawMapMarker(graphics, markerX, markerY, selected);
                if (showWaypointLabels && zoom >= 2.0) {
                    graphics.text(font, waypoint.name(), markerX + 6, markerY - 5,
                            selected ? 0xFFFFD86B : 0xFFFFFFFF);
                }
            }
        }

        if (sepiaMap) {
            graphics.fill(viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight,
                    0x35A87945);
        }

        MapCursor cursor = cursorAt(mouseX, mouseY);
        graphics.disableScissor();
        drawMapFrame(graphics);
        graphics.blit(RenderPipelines.GUI_TEXTURED, MAP_SCREEN_TEXTURE_ID,
                viewportX + viewportWidth - COMPASS_SIZE - 8,
                viewportY + viewportHeight - COMPASS_SIZE - 8,
                COMPASS_U, COMPASS_V, COMPASS_SIZE, COMPASS_SIZE,
                COMPASS_SIZE, COMPASS_SIZE, MAP_TEXTURE_SIZE, MAP_TEXTURE_SIZE);
        graphics.fill(width / 2 - font.width(title.getString()) / 2 - 4, viewportY + 4,
                width / 2 + font.width(title.getString()) / 2 + 4, viewportY + 19, 0xAA17110C);
        graphics.centeredText(font, title.getString(), width / 2, viewportY + 8, 0xFFFFE6B0);
        if (cursor != null) {
            String coordinates = Component.translatable("map.iaf.coordinates", cursor.pixelX(), cursor.pixelZ(),
                    cursor.worldX(), cursor.worldZ()).getString();
            int tooltipX = Math.clamp(mouseX + 12, viewportX + 6,
                    Math.max(viewportX + 6, viewportX + viewportWidth - font.width(coordinates) - 12));
            int tooltipY = Math.clamp(mouseY + 12, viewportY + 6,
                    Math.max(viewportY + 6, viewportY + viewportHeight - 20));
            drawPanel(graphics, tooltipX - 5, tooltipY - 4,
                    tooltipX + font.width(coordinates) + 5, tooltipY + 14);
            graphics.text(font, coordinates, tooltipX, tooltipY, 0xFFFFFFFF);
        }

        int footerY = height - 29;
        graphics.fill(viewportX + 10, footerY - 5, viewportX + viewportWidth - 10,
                height - 7, 0xB817110C);
        if (player != null) {
            double pixelX = (player.getX() - projection.getOriginX()) / projection.getScale();
            double pixelZ = (player.getZ() - projection.getOriginZ()) / projection.getScale();
            String position = Component.translatable("map.iaf.position", player.getBlockX(), player.getBlockZ()).getString();
            String pixel = pixelX >= 0 && pixelX < mapWidth && pixelZ >= 0 && pixelZ < mapHeight
                    ? Component.translatable("map.iaf.position_pixel", (int) pixelX, (int) pixelZ).getString()
                    : Component.translatable("map.iaf.outside").getString();
            graphics.text(font, position, viewportX + 18, footerY, 0xFFFFE6B0);
            graphics.text(font, pixel, viewportX + 18, footerY + 11, 0xFFD5C6AA);
        }
        String zoomText = Component.translatable("map.iaf.zoom", Math.round(zoom * 100)).getString();
        graphics.text(font, zoomText, viewportX + viewportWidth - 18 - font.width(zoomText), footerY,
                0xFFFFE6B0);
        if (hasTarget()) {
            String target = Component.translatable("map.iaf.target", targetWorldX(), targetWorldZ()).getString();
            graphics.centeredText(font, target, width / 2, footerY, 0xFFFFD86B);
        }
        String instructions = Component.translatable("map.iaf.instructions").getString();
        graphics.centeredText(font, instructions, width / 2, footerY + 11, 0xFFD5C6AA);
        drawControls(graphics, mouseX, mouseY);
    }

    private void drawControls(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        for (MapControl control : controls) {
            if (!isControlVisible(control)) {
                continue;
            }
            int x = controlX(control);
            int y = controlY(control);
            boolean hovered = isMouseOver(control, mouseX, mouseY);
            boolean enabled = isControlEnabled(control);
            int border = hovered ? 0xFFE0BA67 : 0xFF6D4A32;
            int fill = enabled ? 0xD9231710 : 0xD91B1713;
            graphics.fill(x - 1, y - 1, x + MAP_WIDGET_SIZE + 1, y + MAP_WIDGET_SIZE + 1, FRAME_COLOR);
            graphics.fill(x, y, x + MAP_WIDGET_SIZE, y + MAP_WIDGET_SIZE, border);
            graphics.fill(x + 1, y + 1, x + MAP_WIDGET_SIZE - 1, y + MAP_WIDGET_SIZE - 1, fill);
            if (control.textureU() >= 0) {
                int textureV = controlTextureV(control, enabled);
                graphics.blit(RenderPipelines.GUI_TEXTURED, MAP_SCREEN_TEXTURE_ID,
                        x, y, control.textureU(), textureV, MAP_WIDGET_SIZE, MAP_WIDGET_SIZE,
                        MAP_WIDGET_SIZE, MAP_WIDGET_SIZE, MAP_TEXTURE_SIZE, MAP_TEXTURE_SIZE);
            } else {
                drawCustomControlIcon(graphics, control.action(), x, y, enabled);
            }
            if (hovered) {
                String tooltip = Component.translatable(control.tooltipKey()).getString();
                int tooltipX = Math.clamp(x + MAP_WIDGET_SIZE + 6, 4,
                        Math.max(4, width - font.width(tooltip) - 8));
                int tooltipY = Math.clamp(y + 1, 4, Math.max(4, height - 18));
                drawPanel(graphics, tooltipX - 4, tooltipY - 3,
                        tooltipX + font.width(tooltip) + 4, tooltipY + 13);
                graphics.text(font, tooltip, tooltipX, tooltipY, 0xFFFFE6B0);
            }
        }
    }

    private void drawMapFrame(GuiGraphicsExtractor graphics) {
        int left = viewportX - 6;
        int top = viewportY - 6;
        int frameWidth = viewportWidth + 12;
        int frameHeight = viewportHeight + 12;
        int cornerWidth = Math.min(128, frameWidth / 2);
        int cornerHeight = Math.min(80, frameHeight / 2);
        int centerWidth = Math.min(44, frameWidth - cornerWidth * 2);
        int centerGap = Math.max(0, (frameWidth - cornerWidth * 2 - centerWidth) / 2);
        int middleHeight = Math.max(0, frameHeight - cornerHeight * 2);

        drawFrameSlice(graphics, left, top, cornerWidth, cornerHeight, 0, 0, 128, 80);
        drawFrameSlice(graphics, left + frameWidth - cornerWidth, top,
                cornerWidth, cornerHeight, 290, 0, 128, 80);
        drawFrameSlice(graphics, left, top + frameHeight - cornerHeight,
                cornerWidth, cornerHeight, 0, 242, 128, 80);
        drawFrameSlice(graphics, left + frameWidth - cornerWidth, top + frameHeight - cornerHeight,
                cornerWidth, cornerHeight, 290, 242, 128, 80);

        int topEdgeY = top;
        int bottomEdgeY = top + frameHeight - 18;
        drawFrameSlice(graphics, left + cornerWidth, topEdgeY, centerGap, 18, 128, 0, 58, 18);
        drawFrameSlice(graphics, left + cornerWidth + centerGap, topEdgeY, centerWidth, 18, 186, 0, 44, 18);
        drawFrameSlice(graphics, left + cornerWidth + centerGap + centerWidth,
                topEdgeY, centerGap, 18, 230, 0, 60, 18);
        drawFrameSlice(graphics, left + cornerWidth, bottomEdgeY, centerGap, 18, 128, 304, 58, 18);
        drawFrameSlice(graphics, left + cornerWidth + centerGap, bottomEdgeY,
                centerWidth, 18, 186, 304, 44, 18);
        drawFrameSlice(graphics, left + cornerWidth + centerGap + centerWidth,
                bottomEdgeY, centerGap, 18, 230, 304, 60, 18);
        drawFrameSlice(graphics, left, top + cornerHeight, 16, middleHeight, 0, 80, 16, 162);
        drawFrameSlice(graphics, left + frameWidth - 16, top + cornerHeight,
                16, middleHeight, 402, 80, 16, 162);
    }

    private void drawFrameSlice(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                                int u, int v, int sourceWidth, int sourceHeight) {
        if (width > 0 && height > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TERRUMBRA_FRAME_TEXTURE_ID,
                    x, y, (float) u, (float) v, width, height,
                    sourceWidth, sourceHeight, 512, 512);
        }
    }

    private int controlX(MapControl control) {
        return control.x() < 0
                ? viewportX + viewportWidth + control.x()
                : viewportX + control.x();
    }

    private int controlY(MapControl control) {
        return viewportY + control.y();
    }

    private boolean isMouseOver(MapControl control, double mouseX, double mouseY) {
        if (!isControlVisible(control)) {
            return false;
        }
        int x = controlX(control);
        int y = controlY(control);
        return mouseX >= x && mouseX < x + MAP_WIDGET_SIZE
                && mouseY >= y && mouseY < y + MAP_WIDGET_SIZE;
    }

    private boolean isControlEnabled(MapControl control) {
        if (control.action() == MapAction.CLOSE) {
            return true;
        }
        if (projection == null) {
            return false;
        }
        return switch (control.action()) {
            case CENTER_PLAYER, TOGGLE_PLAYER -> Minecraft.getInstance().player != null;
            case ZOOM_IN -> zoom < MAX_ZOOM;
            case ZOOM_OUT -> zoom > MIN_ZOOM;
            case ADD_WAYPOINT -> hasTarget();
            case DELETE_WAYPOINT, RENAME_WAYPOINT, SHARE_WAYPOINT, HIDE_WAYPOINT, UNHIDE_WAYPOINT ->
                    selectedWaypoint >= 0 && selectedWaypoint < waypoints.size();
            default -> true;
        };
    }

    private boolean isControlVisible(MapControl control) {
        if (control.action() == MapAction.HIDE_WAYPOINT) {
            return selectedWaypoint >= 0 && selectedWaypoint < waypoints.size()
                    && !waypoints.get(selectedWaypoint).hidden();
        }
        if (control.action() == MapAction.UNHIDE_WAYPOINT) {
            return selectedWaypoint >= 0 && selectedWaypoint < waypoints.size()
                    && waypoints.get(selectedWaypoint).hidden();
        }
        return true;
    }

    private int controlTextureV(MapControl control, boolean enabled) {
        int textureV = control.textureV();
        boolean alternateFrame = switch (control.action()) {
            case ADD_WAYPOINT, ZOOM_IN, ZOOM_OUT -> !enabled;
            case TOGGLE_PLAYER -> !showPlayerMarker;
            case TOGGLE_WAYPOINTS -> !showWaypoints;
            case TOGGLE_HIDDEN_WAYPOINTS -> showHiddenWaypoints;
            case TOGGLE_LABELS -> !showWaypointLabels;
            case TOGGLE_SEPIA -> sepiaMap;
            case TOGGLE_FULLSCREEN -> compactView;
            default -> false;
        };
        return textureV + (alternateFrame ? MAP_WIDGET_SIZE : 0);
    }

    private void drawCustomControlIcon(GuiGraphicsExtractor graphics, MapAction action,
                                       int x, int y, boolean enabled) {
        int color = enabled ? 0xFFFFE6B0 : 0xFF82776B;
        if (action == MapAction.FIT) {
            graphics.fill(x + 2, y + 2, x + 4, y + 4, color);
            graphics.fill(x + 6, y + 2, x + 8, y + 4, color);
            graphics.fill(x + 2, y + 6, x + 4, y + 8, color);
            graphics.fill(x + 6, y + 6, x + 8, y + 8, color);
        } else if (action == MapAction.CENTER_PLAYER) {
            graphics.fill(x + 4, y + 2, x + 6, y + 8, color);
            graphics.fill(x + 2, y + 4, x + 8, y + 6, color);
            graphics.fill(x + 4, y + 4, x + 6, y + 6, 0xFF17110C);
        } else if (action == MapAction.CLOSE) {
            graphics.fill(x + 2, y + 2, x + 4, y + 4, color);
            graphics.fill(x + 6, y + 2, x + 8, y + 4, color);
            graphics.fill(x + 4, y + 4, x + 6, y + 6, color);
            graphics.fill(x + 2, y + 6, x + 4, y + 8, color);
            graphics.fill(x + 6, y + 6, x + 8, y + 8, color);
        }
    }

    private static void drawPanel(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        drawFrame(graphics, left, top, right, bottom);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF302317);
    }

    private static void drawFrame(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.fill(left - 2, top - 2, right + 2, bottom + 2, FRAME_COLOR);
        graphics.fill(left - 1, top - 1, right + 1, bottom + 1, FRAME_TRIM_COLOR);
        graphics.fill(left, top, right, bottom, 0xFF21180F);
    }

    private static void drawMapMarker(GuiGraphicsExtractor graphics, int x, int y, boolean target) {
        int outer = target ? 7 : 8;
        int inner = target ? 5 : 6;
        int color = target ? 0xFFFFD15C : 0xFFB63A32;
        graphics.fill(x - outer, y - outer, x + outer + 1, y + outer + 1, 0xFF17110C);
        graphics.fill(x - inner, y - inner, x + inner + 1, y + inner + 1, color);
        graphics.fill(x - 1, y - inner - 1, x + 2, y + inner + 2, 0xFFFFFFFF);
        graphics.fill(x - inner - 1, y - 1, x + inner + 2, y + 2, 0xFFFFFFFF);
    }

    private static void drawAtlasMarker(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, MAP_SCREEN_TEXTURE_ID,
                x - 4, y - 4, PLAYER_MARKER_U, PLAYER_MARKER_V, 8, 8, 8, 8,
                MAP_TEXTURE_SIZE, MAP_TEXTURE_SIZE);
    }

    private record MapCursor(int pixelX, int pixelZ, int worldX, int worldZ) {}

    private MapCursor cursorAt(double screenX, double screenY) {
        if (projection == null || drawnMapWidth <= 0 || drawnMapHeight <= 0
                || screenX < mapX || screenX >= mapX + drawnMapWidth
                || screenY < mapY || screenY >= mapY + drawnMapHeight) {
            return null;
        }

        int pixelX = (int) Math.floor((screenX - mapX) * mapWidth / drawnMapWidth);
        int pixelZ = (int) Math.floor((screenY - mapY) * mapHeight / drawnMapHeight);
        if (!projection.isInMapBounds(pixelX, pixelZ)) {
            return null;
        }
        int worldX = projection.pixelToBlockX(pixelX) + projection.getScale() / 2;
        int worldZ = projection.pixelToBlockZ(pixelZ) + projection.getScale() / 2;
        return new MapCursor(pixelX, pixelZ, worldX, worldZ);
    }

    private void selectTarget(double screenX, double screenY) {
        MapCursor cursor = cursorAt(screenX, screenY);
        if (cursor == null) {
            targetPixelX = -1;
            targetPixelZ = -1;
            selectedWaypoint = -1;
        } else {
            targetPixelX = cursor.pixelX();
            targetPixelZ = cursor.pixelZ();
            selectedWaypoint = findWaypointAt(screenX, screenY);
            if (selectedWaypoint >= 0) {
                MapWaypoint waypoint = waypoints.get(selectedWaypoint);
                targetPixelX = waypoint.pixelX();
                targetPixelZ = waypoint.pixelZ();
            }
        }
    }

    private int findWaypointAt(double screenX, double screenY) {
        double closestDistance = 9.0;
        int closestIndex = -1;
        for (int index = 0; index < waypoints.size(); index++) {
            MapWaypoint waypoint = waypoints.get(index);
            if (!showWaypoints || waypoint.hidden() && !showHiddenWaypoints) {
                continue;
            }
            int markerX = mapX + (int) Math.round((waypoint.pixelX() + 0.5) * drawnMapWidth / mapWidth);
            int markerY = mapY + (int) Math.round((waypoint.pixelZ() + 0.5) * drawnMapHeight / mapHeight);
            double distance = Math.hypot(screenX - markerX, screenY - markerY);
            if (distance < closestDistance) {
                closestDistance = distance;
                closestIndex = index;
            }
        }
        return closestIndex;
    }

    private boolean hasTarget() {
        return projection != null && projection.isInMapBounds(targetPixelX, targetPixelZ);
    }

    private int targetWorldX() {
        return projection.pixelToBlockX(targetPixelX) + projection.getScale() / 2;
    }

    private int targetWorldZ() {
        return projection.pixelToBlockZ(targetPixelZ) + projection.getScale() / 2;
    }


    private void beginWaypointName(boolean rename) {
        if (rename && (selectedWaypoint < 0 || selectedWaypoint >= waypoints.size())) {
            return;
        }
        int waypointIndex = selectedWaypoint;
        String initialName = rename ? waypoints.get(waypointIndex).name()
                : Component.translatable("map.iaf.waypoint.default_name", waypoints.size() + 1).getString();
        minecraft.setScreen(new WaypointNameScreen(this, initialName, name -> {
            if (rename && waypointIndex >= 0 && waypointIndex < waypoints.size()) {
                waypoints.set(waypointIndex, waypoints.get(waypointIndex).withName(name));
            } else if (!rename && hasTarget()) {
                waypoints.add(new MapWaypoint(targetPixelX, targetPixelZ, name, false));
                selectedWaypoint = waypoints.size() - 1;
            }
        }));
    }

    private void deleteSelectedWaypoint() {
        if (selectedWaypoint >= 0 && selectedWaypoint < waypoints.size()) {
            waypoints.remove(selectedWaypoint);
            selectedWaypoint = -1;
        }
    }

    private void copySelectedWaypointCoordinates() {
        if (selectedWaypoint >= 0 && selectedWaypoint < waypoints.size()) {
            MapWaypoint waypoint = waypoints.get(selectedWaypoint);
            Minecraft.getInstance().keyboardHandler.setClipboard(
                    targetWorldX(waypoint.pixelX()) + ", " + targetWorldZ(waypoint.pixelZ()));
        }
    }

    private int targetWorldX(int pixelX) {
        return projection.pixelToBlockX(pixelX) + projection.getScale() / 2;
    }

    private int targetWorldZ(int pixelZ) {
        return projection.pixelToBlockZ(pixelZ) + projection.getScale() / 2;
    }

    private void setSelectedWaypointHidden(boolean hidden) {
        if (selectedWaypoint >= 0 && selectedWaypoint < waypoints.size()) {
            waypoints.set(selectedWaypoint, waypoints.get(selectedWaypoint).withHidden(hidden));
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (IgnemAdFerrumClient.OPEN_MAP_KEY.matches(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (MapControl control : controls) {
                if (isControlVisible(control) && isMouseOver(control, event.x(), event.y())) {
                    if (isControlEnabled(control)) {
                        activateControl(control.action());
                    }
                    return true;
                }
            }
        }
        if (event.button() == 0 && projection != null
                && event.x() >= viewportX && event.x() < viewportX + viewportWidth
                && event.y() >= viewportY && event.y() < viewportY + viewportHeight) {
            dragging = true;
            dragMoved = false;
            dragStartX = event.x();
            dragStartY = event.y();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void activateControl(MapAction action) {
        switch (action) {
            case ADD_WAYPOINT -> beginWaypointName(false);
            case DELETE_WAYPOINT -> deleteSelectedWaypoint();
            case RENAME_WAYPOINT -> beginWaypointName(true);
            case SHARE_WAYPOINT -> copySelectedWaypointCoordinates();
            case HIDE_WAYPOINT -> setSelectedWaypointHidden(true);
            case UNHIDE_WAYPOINT -> setSelectedWaypointHidden(false);
            case TOGGLE_PLAYER -> showPlayerMarker = !showPlayerMarker;
            case TOGGLE_WAYPOINTS -> showWaypoints = !showWaypoints;
            case TOGGLE_HIDDEN_WAYPOINTS -> showHiddenWaypoints = !showHiddenWaypoints;
            case TOGGLE_LABELS -> showWaypointLabels = !showWaypointLabels;
            case TOGGLE_SEPIA -> sepiaMap = !sepiaMap;
            case TOGGLE_FULLSCREEN -> {
                compactView = !compactView;
                calculateMapBounds();
            }
            case ZOOM_IN -> zoomAt(viewportX + viewportWidth / 2.0,
                    viewportY + viewportHeight / 2.0, 1.25);
            case ZOOM_OUT -> zoomAt(viewportX + viewportWidth / 2.0,
                    viewportY + viewportHeight / 2.0, 1.0 / 1.25);
            case FIT -> fitMap();
            case CENTER_PLAYER -> centerOnPlayer();
            case CLOSE -> onClose();
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging && event.button() == 0) {
            dragging = false;
            if (!dragMoved) {
                selectTarget(event.x(), event.y());
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (dragging && event.button() == 0) {
            if (Math.hypot(event.x() - dragStartX, event.y() - dragStartY) > 3.0) {
                dragMoved = true;
            }
            panX += deltaX;
            panY += deltaY;
            clampPan();
            updateMapPosition();
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (projection != null && scrollY != 0
                && mouseX >= viewportX && mouseX < viewportX + viewportWidth
                && mouseY >= viewportY && mouseY < viewportY + viewportHeight) {
            zoomAt(mouseX, mouseY, scrollY > 0 ? 1.25 : 1.0 / 1.25);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}