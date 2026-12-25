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
import net.picklejar.ignemadferrum.common.map.RiverNetwork;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.map.MapDescriptorLoader;
import net.picklejar.ignemadferrum.network.MapTeleportC2S;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;

public class FullMapScreen extends Screen {
    private static final Identifier MAP_CONFIG_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "maps/terral_map");
    private static final Identifier MAP_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "dynamic/world_map");
    private static final Identifier TABLE_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "textures/gui/map/table.png");
    private static final Identifier ICONS_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "textures/gui/map/icons.png");
    private static final Identifier COMPASS_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "textures/gui/map/compass.png");
    private static final Identifier MARKERS_TEXTURE_ID = Identifier.fromNamespaceAndPath(
            IgnemAdFerrum.MODID, "textures/gui/map/markers.png");

    private static boolean mapLoadAttempted;
    private static MapProjection projection;
    private static MapDescriptor descriptor;
    private static int size = 1;
    private static int mapWidth;
    private static int mapHeight;
    private static String loadError;
    private static short[] pixelPack;
    private static String[] packNames = new String[0];
    private static int[] packCentreX = new int[0];
    private static int[] packCentreZ = new int[0];
    private static final double PACK_LABEL_MIN_ZOOM = 1.0;
    private static int[] mapPixels;
    private static DynamicTexture mapTexture;
    private static int paintedFogVersion = Integer.MIN_VALUE;
    private static long lastFogPaint;
    private static final int NO_FOG = Integer.MIN_VALUE + 1;
    private static final long FOG_REPAINT_INTERVAL_MS = 2000;

    private static final double BASE_SCALE_OF_WHOLE_MAP = 3.0;
    private static final double MIN_ZOOM = 1.0;
    private static final double MAX_ZOOM = 20.0;
    private static final int MAP_WIDGET_SIZE = 10;
    private static final int CONTROL_STEP = 13;
    private static final int COMPASS_SIZE = 32;
    private static final int TABLE_TILE = 64;
    private static final int MARKER_SIZE = 12;
    private static final int MARKER_PLAYER = 0;
    private static final int MARKER_FLAG = 1;
    private static final int MARKER_TARGET = 2;
    private static final int MARGIN_SIDE = 26;
    private static final int MARGIN_TOP = 22;
    private static final int MARGIN_BOTTOM = 28;
    private static final int SHEET_INSET = 8;
    private static final List<MapWaypoint> waypoints = new ArrayList<>();

    private final Screen parent;
    private final List<MapControl> controls = new ArrayList<>();
    private int sheetLeft;
    private int sheetTop;
    private int sheetRight;
    private int sheetBottom;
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
    private int lastMouseX;
    private int lastMouseY;

    private enum MapAction {
        ADD_WAYPOINT, DELETE_WAYPOINT, RENAME_WAYPOINT, SHARE_WAYPOINT, HIDE_WAYPOINT,
        UNHIDE_WAYPOINT, TOGGLE_PLAYER, TOGGLE_WAYPOINTS, TOGGLE_HIDDEN_WAYPOINTS,
        TOGGLE_LABELS, TOGGLE_SEPIA, TOGGLE_FULLSCREEN, ZOOM_IN, ZOOM_OUT, FIT,
        CENTER_PLAYER, CLOSE, CYCLE_FOG_THEME
    }

    private record MapControl(MapAction action, int column, int row, int icon, String tooltipKey) {}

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
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(net.picklejar.ignemadferrum.network.OpenedC2S.MAP);
    }

    @Override
    protected void init() {
        ClientSettings.load();
        loadMap(minecraft);
        calculateMapBounds();
        controls.clear();
        controls.add(new MapControl(MapAction.ZOOM_IN, -1, 0, 0, "map.iaf.zoom_in"));
        controls.add(new MapControl(MapAction.ZOOM_OUT, -1, 1, 1, "map.iaf.zoom_out"));
        controls.add(new MapControl(MapAction.FIT, -1, 2, 2, "map.iaf.fit"));
        controls.add(new MapControl(MapAction.CENTER_PLAYER, -1, 3, 3, "map.iaf.center_player"));
        controls.add(new MapControl(MapAction.TOGGLE_FULLSCREEN, -1, 4, 5, "map.iaf.fullscreen"));
        controls.add(new MapControl(MapAction.TOGGLE_SEPIA, -1, 5, 6, "map.iaf.sepia"));
        controls.add(new MapControl(MapAction.CYCLE_FOG_THEME, -1, 6, 16, "map.iaf.fog_theme"));
        controls.add(new MapControl(MapAction.CLOSE, -1, 7, 4, "map.iaf.back"));
        controls.add(new MapControl(MapAction.TOGGLE_LABELS, 1, 0, 7, "map.iaf.toggle_labels"));
        controls.add(new MapControl(MapAction.TOGGLE_WAYPOINTS, 1, 1, 8, "map.iaf.toggle_waypoints"));
        controls.add(new MapControl(MapAction.TOGGLE_PLAYER, 1, 2, 9, "map.iaf.toggle_player"));
        controls.add(new MapControl(MapAction.TOGGLE_HIDDEN_WAYPOINTS, 1, 3, 10, "map.iaf.toggle_hidden_waypoints"));
        controls.add(new MapControl(MapAction.ADD_WAYPOINT, 1, 4, 11, "map.iaf.add_waypoint"));
        controls.add(new MapControl(MapAction.DELETE_WAYPOINT, 1, 5, 12, "map.iaf.delete_waypoint"));
        controls.add(new MapControl(MapAction.RENAME_WAYPOINT, 1, 6, 13, "map.iaf.rename_waypoint"));
        controls.add(new MapControl(MapAction.SHARE_WAYPOINT, 1, 7, 14, "map.iaf.share_waypoint"));
        controls.add(new MapControl(MapAction.HIDE_WAYPOINT, 1, 8, 15, "map.iaf.hide_waypoint"));
        controls.add(new MapControl(MapAction.UNHIDE_WAYPOINT, 1, 8, 10, "map.iaf.unhide_waypoint"));

        if (!initialViewConfigured && projection != null) {
            zoom = MIN_ZOOM;
            panX = 0;
            panY = 0;
            updateMapDimensions();
            updateMapPosition();
            centerOnPlayerAtCurrentZoom();
            initialViewConfigured = true;
        }
    }

    private record Loaded(NativeImage image, MapDescriptor descriptor) {
    }

    private static final java.util.concurrent.ExecutorService WORKER = java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "IAF map");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private static java.util.concurrent.CompletableFuture<Loaded> loading;
    private static java.util.concurrent.CompletableFuture<Integer> painting;

    public static void preload(Minecraft minecraft) {
        if (loading == null && !mapLoadAttempted) {
            loading = java.util.concurrent.CompletableFuture.supplyAsync(() -> read(minecraft), WORKER);
        }
    }

    private static void loadMap(Minecraft minecraft) {
        if (mapLoadAttempted) {
            return;
        }
        preload(minecraft);
        Loaded loaded = loading.join();
        mapLoadAttempted = true;
        loading = null;
        if (loaded == null) {
            return;
        }
        mapPixels = loaded.image().getPixels();
        mapTexture = new DynamicTexture(() -> "IAF world map", loaded.image());
        minecraft.getTextureManager().register(MAP_TEXTURE_ID, mapTexture);
        mapWidth = loaded.image().getWidth();
        mapHeight = loaded.image().getHeight();
        descriptor = loaded.descriptor();
        project();
        refreshFog();
    }

    static void resize(int times) {
        size = times;
        if (descriptor != null) {
            project();
        }
    }

    private static void project() {
        MapDescriptor sized = descriptor.enlarged(size);
        projection = new MapProjection(sized.blocksPerPixel(), sized.originX(), sized.originZ(), mapWidth, mapHeight);
    }

    private static Loaded read(Minecraft minecraft) {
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
            readPackNames(minecraft, config, image, loadedMapWidth, loadedMapHeight);
            return new Loaded(image, config);
        } catch (IOException | RuntimeException exception) {
            loadError = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            IgnemAdFerrum.LOGGER.warn("[IAF map] The map could not be read: " + loadError);
            return null;
        }
    }

    private static void readPackNames(Minecraft minecraft, MapDescriptor config, NativeImage image, int width, int height) {
        try {
            var resource = minecraft.getResourceManager().getResource(
                    Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "maps/terral_map.json"));
            if (resource.isEmpty()) {
                return;
            }
            JsonObject names;
            try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                names = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("color_names");
            }
            if (names == null) {
                return;
            }
            Map<Integer, Integer> indexByColor = new HashMap<>();
            List<String> list = new ArrayList<>();
            for (var entry : names.entrySet()) {
                indexByColor.put(Integer.parseInt(entry.getKey().substring(1), 16), list.size());
                list.add(entry.getValue().getAsString());
            }
            int[] land = config.rivers().map(rivers -> RiverNetwork.fill(image.getPixels(), width, height, rivers::drawn))
                    .orElseGet(image::getPixels);
            short[] packs = new short[width * height];
            long[] sumX = new long[list.size()];
            long[] sumZ = new long[list.size()];
            long[] count = new long[list.size()];
            int lastArgb = 0;
            int lastPack = -1;
            boolean any = false;
            for (int z = 0; z < height; z++) {
                for (int x = 0; x < width; x++) {
                    int argb = land[z * width + x];
                    int pack;
                    if (any && argb == lastArgb) {
                        pack = lastPack;
                    } else {
                        Integer index = indexByColor.get(argb & 0xFFFFFF);
                        if (index == null) {
                            int abgr = (argb & 0xFF00FF00) | ((argb & 0xFF) << 16) | ((argb >> 16) & 0xFF);
                            index = indexByColor.get(abgr & 0xFFFFFF);
                        }
                        pack = index == null ? -1 : index;
                        lastArgb = argb;
                        lastPack = pack;
                        any = true;
                    }
                    packs[z * width + x] = (short) pack;
                    if (pack >= 0) {
                        sumX[pack] += x;
                        sumZ[pack] += z;
                        count[pack]++;
                    }
                }
            }
            int[] centreX = new int[list.size()];
            int[] centreZ = new int[list.size()];
            for (int i = 0; i < list.size(); i++) {
                centreX[i] = count[i] == 0 ? -1 : (int) (sumX[i] / count[i]);
                centreZ[i] = count[i] == 0 ? -1 : (int) (sumZ[i] / count[i]);
            }
            pixelPack = packs;
            packNames = list.toArray(new String[0]);
            packCentreX = centreX;
            packCentreZ = centreZ;
        } catch (IOException | RuntimeException exception) {
            pixelPack = null;
        }
    }

    private static String packNameAt(int pixelX, int pixelZ) {
        if (pixelPack == null || pixelX < 0 || pixelZ < 0 || pixelX >= mapWidth || pixelZ >= mapHeight) {
            return null;
        }
        int pack = pixelPack[pixelZ * mapWidth + pixelX];
        return pack < 0 || !CloudyClouds.packSeen(pack) ? null : packNames[pack];
    }

    private static boolean fogReady() {
        return paintedFogVersion != Integer.MIN_VALUE;
    }

    private static void refreshFog() {
        if (mapTexture == null || mapPixels == null) {
            return;
        }
        if (painting != null) {
            if (!painting.isDone()) {
                return;
            }
            paintedFogVersion = painting.join();
            painting = null;
            mapTexture.upload();
        }
        boolean fog = CloudyClouds.active();
        int version = fog ? CloudyClouds.version() : NO_FOG;
        long now = System.currentTimeMillis();
        if (version == paintedFogVersion || fog && paintedFogVersion != NO_FOG && fogReady()
                && now - lastFogPaint < FOG_REPAINT_INTERVAL_MS) {
            return;
        }
        lastFogPaint = now;
        NativeImage image = mapTexture.getPixels();
        int[] source = mapPixels;
        int width = mapWidth;
        int height = mapHeight;
        if (!fog) {
            painting = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                copy(image, source, width, height);
                return NO_FOG;
            }, WORKER);
            return;
        }
        CloudyClouds.Painter painter = CloudyClouds.painter();
        short[] packs = pixelPack;
        String[] names = packNames;
        painting = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            int[] fogged = new int[source.length];
            painter.paint(source, fogged, packs, names, width, height);
            copy(image, fogged, width, height);
            return version;
        }, WORKER);
    }

    private static void copy(NativeImage image, int[] pixels, int width, int height) {
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                image.setPixel(x, z, pixels[z * width + x]);
            }
        }
    }

    private void calculateMapBounds() {
        int insetX = compactView ? Math.max(SHEET_INSET, width / 8) : SHEET_INSET;
        int insetY = compactView ? Math.max(SHEET_INSET, height / 10) : SHEET_INSET;
        sheetLeft = insetX;
        sheetTop = insetY;
        sheetRight = width - insetX;
        sheetBottom = height - insetY;
        viewportX = sheetLeft + MARGIN_SIDE;
        viewportY = sheetTop + MARGIN_TOP;
        viewportWidth = Math.max(1, sheetRight - MARGIN_SIDE - viewportX);
        viewportHeight = Math.max(1, sheetBottom - MARGIN_BOTTOM - viewportY);
        if (projection == null) {
            return;
        }
        updateMapDimensions();
        clampPan();
        updateMapPosition();
    }

    private void updateMapDimensions() {
        double whole = Math.min(viewportWidth / (double) mapWidth, viewportHeight / (double) mapHeight);
        double cover = Math.max(viewportWidth / (double) mapWidth, viewportHeight / (double) mapHeight);
        double fitScale = Math.max(whole * BASE_SCALE_OF_WHOLE_MAP, cover);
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

        zoom = Math.max(zoom, 1.5);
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
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        CloudyClouds.Theme style = CloudyClouds.theme();
        int ink = 0xFF000000 | style.ink;
        int accent = 0xFF000000 | style.accent;

        drawTable(graphics);
        drawSheet(graphics, style);

        if (projection == null) {
            graphics.centeredText(font, Component.translatable("map.iaf.load_error").getString(),
                    width / 2, height / 2 - 10, accent);
            if (loadError != null) {
                graphics.centeredText(font, loadError, width / 2, height / 2 + 4, ink);
            }
            drawControls(graphics, mouseX, mouseY, style);
            return;
        }

        graphics.fill(viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight,
                0xFF000000 | style.paper);
        graphics.enableScissor(viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight);
        refreshFog();
        if (fogReady()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, MAP_TEXTURE_ID, mapX, mapY,
                    0.0F, 0.0F, drawnMapWidth, drawnMapHeight, mapWidth, mapHeight, mapWidth, mapHeight);
        }
        if (CloudyClouds.active() && fogReady()) {
            CloudyClouds.drawClouds(graphics, mapX, mapY, drawnMapWidth / (double) mapWidth,
                    viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight);
        }

        double pixelWidth = drawnMapWidth / (double) mapWidth;
        double pixelHeight = drawnMapHeight / (double) mapHeight;
        Component place = MapPlaces.draw(graphics, new MapPlaces.View(
                mapX + (0.5 - projection.getOriginX() / (double) projection.getScale()) * pixelWidth,
                mapY + (0.5 - projection.getOriginZ() / (double) projection.getScale()) * pixelHeight,
                pixelWidth / projection.getScale(), pixelHeight / projection.getScale(),
                viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight),
                ink, 0xFF000000 | style.paper, mouseX, mouseY);

        if (ClientSettings.showLabels && zoom >= PACK_LABEL_MIN_ZOOM && pixelPack != null) {
            for (int pack = 0; pack < packNames.length; pack++) {
                if (packCentreX[pack] < 0 || !CloudyClouds.packSeen(pack)) {
                    continue;
                }
                int labelX = mapX + (int) Math.round((packCentreX[pack] + 0.5) * drawnMapWidth / mapWidth);
                int labelY = mapY + (int) Math.round((packCentreZ[pack] + 0.5) * drawnMapHeight / mapHeight);
                if (labelX < viewportX - 100 || labelX > viewportX + viewportWidth + 100
                        || labelY < viewportY - 10 || labelY > viewportY + viewportHeight + 10) {
                    continue;
                }
                String name = packNames[pack];
                inkText(graphics, name, labelX - font.width(name) / 2, labelY - 4, ink, style);
            }
        }

        if (place != null) {
            inkText(graphics, place.getString(), mouseX + 8, mouseY - 9, accent, style);
        }

        if (hasTarget()) {
            int targetX = mapX + (int) Math.round((targetPixelX + 0.5) * drawnMapWidth / mapWidth);
            int targetY = mapY + (int) Math.round((targetPixelZ + 0.5) * drawnMapHeight / mapHeight);
            drawMarker(graphics, MARKER_TARGET, targetX, targetY, ink, accent);
        }

        var player = Minecraft.getInstance().player;
        if (player != null) {
            double pixelX = (player.getX() - projection.getOriginX()) / projection.getScale();
            double pixelZ = (player.getZ() - projection.getOriginZ()) / projection.getScale();
            boolean playerOnMap = pixelX >= 0 && pixelX < mapWidth && pixelZ >= 0 && pixelZ < mapHeight;
            if (playerOnMap && ClientSettings.showPlayerMarker) {
                int markerX = mapX + (int) Math.round((pixelX + 0.5) * drawnMapWidth / mapWidth);
                int markerY = mapY + (int) Math.round((pixelZ + 0.5) * drawnMapHeight / mapHeight);
                drawMarker(graphics, MARKER_PLAYER, markerX, markerY - 4, ink, accent);
            }
        }

        if (ClientSettings.showWaypoints) {
            for (int index = 0; index < waypoints.size(); index++) {
                MapWaypoint waypoint = waypoints.get(index);
                if (waypoint.hidden() && !ClientSettings.showHiddenWaypoints) {
                    continue;
                }
                int markerX = mapX + (int) Math.round((waypoint.pixelX() + 0.5) * drawnMapWidth / mapWidth);
                int markerY = mapY + (int) Math.round((waypoint.pixelZ() + 0.5) * drawnMapHeight / mapHeight);
                boolean selected = index == selectedWaypoint;
                drawMarker(graphics, MARKER_FLAG, markerX + 3, markerY - 5, ink,
                        selected ? accent : 0xFF000000 | style.paper);
                if (ClientSettings.showLabels) {
                    inkText(graphics, waypoint.name(), markerX + 8, markerY - 9, selected ? accent : ink, style);
                }
            }
        }

        if (ClientSettings.sepiaMap) {
            graphics.fill(viewportX, viewportY, viewportX + viewportWidth, viewportY + viewportHeight,
                    0x35A87945);
        }
        int compassX = viewportX + viewportWidth - COMPASS_SIZE - 6;
        int compassY = viewportY + viewportHeight - COMPASS_SIZE - 6;
        graphics.blit(RenderPipelines.GUI_TEXTURED, COMPASS_TEXTURE_ID, compassX, compassY, 0, 0,
                COMPASS_SIZE, COMPASS_SIZE, COMPASS_SIZE, COMPASS_SIZE, 64, 32, ink);
        graphics.blit(RenderPipelines.GUI_TEXTURED, COMPASS_TEXTURE_ID, compassX, compassY, COMPASS_SIZE, 0,
                COMPASS_SIZE, COMPASS_SIZE, COMPASS_SIZE, COMPASS_SIZE, 64, 32, accent);
        graphics.disableScissor();

        drawMapRule(graphics, style);
        drawTitle(graphics, style);

        MapCursor cursor = cursorAt(mouseX, mouseY);
        int footerY = viewportY + viewportHeight + 8;
        if (player != null) {
            double pixelX = (player.getX() - projection.getOriginX()) / projection.getScale();
            double pixelZ = (player.getZ() - projection.getOriginZ()) / projection.getScale();
            String position = Component.translatable("map.iaf.position", player.getBlockX(), player.getBlockZ()).getString();
            String pixel = pixelX >= 0 && pixelX < mapWidth && pixelZ >= 0 && pixelZ < mapHeight
                    ? Component.translatable("map.iaf.position_pixel", (int) pixelX, (int) pixelZ).getString()
                    : Component.translatable("map.iaf.outside").getString();
            graphics.text(font, position + "  " + pixel, viewportX, footerY, ink, false);
        }
        String zoomText = Component.translatable("map.iaf.zoom", Math.round(zoom * 100)).getString();
        graphics.text(font, zoomText, viewportX + viewportWidth - font.width(zoomText), footerY, ink, false);
        String note = Component.translatable("map.iaf.instructions").getString();
        if (hasTarget()) {
            note = Component.translatable("map.iaf.target", targetWorldX(), targetWorldZ()).getString();
        }
        graphics.text(font, note, width / 2 - font.width(note) / 2, footerY + 10,
                hasTarget() ? accent : fade(ink, 0xA0), false);

        if (cursor != null) {
            String coordinates = Component.translatable("map.iaf.coordinates", cursor.pixelX(), cursor.pixelZ(),
                    cursor.worldX(), cursor.worldZ()).getString();
            String teleport = canTeleport() ? Component.translatable("map.iaf.teleport",
                    KeyNames.of(IgnemAdFerrumClient.MAP_TELEPORT_KEY)).getString() : null;
            String pack = packNameAt(cursor.pixelX(), cursor.pixelZ());
            int textWidth = Math.max(font.width(coordinates), teleport == null ? 0 : font.width(teleport));
            if (pack != null) {
                textWidth = Math.max(textWidth, font.width(pack));
            }
            int textHeight = 10 + (teleport == null ? 0 : 11) + (pack == null ? 0 : 11);
            int tooltipX = Math.clamp(mouseX + 12, viewportX + 6,
                    Math.max(viewportX + 6, viewportX + viewportWidth - textWidth - 12));
            int tooltipY = Math.clamp(mouseY + 12, viewportY + 6,
                    Math.max(viewportY + 6, viewportY + viewportHeight - textHeight - 10));
            drawNote(graphics, tooltipX - 4, tooltipY - 3, tooltipX + textWidth + 4, tooltipY + textHeight + 1, style);
            int line = tooltipY;
            if (pack != null) {
                graphics.text(font, pack, tooltipX, line, accent, false);
                line += 11;
            }
            graphics.text(font, coordinates, tooltipX, line, ink, false);
            if (teleport != null) {
                graphics.text(font, teleport, tooltipX, line + 11, accent, false);
            }
        }
        drawControls(graphics, mouseX, mouseY, style);
    }

    private void drawTable(GuiGraphicsExtractor graphics) {
        for (int y = 0; y < height; y += TABLE_TILE) {
            for (int x = 0; x < width; x += TABLE_TILE) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, TABLE_TEXTURE_ID, x, y, 0, 0,
                        TABLE_TILE, TABLE_TILE, TABLE_TILE, TABLE_TILE);
            }
        }
    }

    private void drawSheet(GuiGraphicsExtractor graphics, CloudyClouds.Theme style) {
        PaperUi.sheet(graphics, "map", sheetLeft, sheetTop, sheetRight, sheetBottom);
    }

    private void drawMapRule(GuiGraphicsExtractor graphics, CloudyClouds.Theme style) {
        int ink = 0xFF000000 | style.ink;
        int left = viewportX - 2;
        int top = viewportY - 2;
        int right = viewportX + viewportWidth + 1;
        int bottom = viewportY + viewportHeight + 1;
        graphics.outline(left, top, right - left + 1, bottom - top + 1, ink);
        graphics.outline(left - 2, top - 2, right - left + 5, bottom - top + 5, fade(ink, 0x80));
        int[][] corners = {{left - 1, top - 1}, {right + 1, top - 1}, {left - 1, bottom + 1}, {right + 1, bottom + 1}};
        for (int[] corner : corners) {
            for (int d = -3; d <= 3; d++) {
                int half = 3 - Math.abs(d);
                graphics.fill(corner[0] - half, corner[1] + d, corner[0] + half + 1, corner[1] + d + 1, ink);
            }
        }
    }

    private void drawTitle(GuiGraphicsExtractor graphics, CloudyClouds.Theme style) {
        String text = title.getString();
        int textWidth = font.width(text);
        int y = viewportY - 15;
        int ruleY = y + 4;
        int ink = 0xFF000000 | style.ink;
        graphics.text(font, text, width / 2 - textWidth / 2, y, 0xFF000000 | style.accent, false);
        graphics.fill(viewportX + 12, ruleY, width / 2 - textWidth / 2 - 8, ruleY + 1, ink);
        graphics.fill(width / 2 + textWidth / 2 + 8, ruleY, viewportX + viewportWidth - 12, ruleY + 1, ink);
    }

    private static void drawNote(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom,
                                 CloudyClouds.Theme style) {
        graphics.fill(left + 2, top + 2, right + 2, bottom + 2, 0x50000000);
        graphics.fill(left, top, right, bottom, 0xFF000000 | lighten(style.paper, 0.35));
        graphics.outline(left, top, right - left, bottom - top, 0xFF000000 | style.ink);
    }

    private void inkText(GuiGraphicsExtractor graphics, String text, int x, int y, int colour, CloudyClouds.Theme style) {
        int halo = 0xFF000000 | lighten(style.paper, 0.2);
        graphics.text(font, text, x - 1, y, halo, false);
        graphics.text(font, text, x + 1, y, halo, false);
        graphics.text(font, text, x, y - 1, halo, false);
        graphics.text(font, text, x, y + 1, halo, false);
        graphics.text(font, text, x, y, colour, false);
    }

    private static void drawMarker(GuiGraphicsExtractor graphics, int marker, int x, int y, int outline, int fill) {
        int u = marker * MARKER_SIZE * 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, MARKERS_TEXTURE_ID, x - MARKER_SIZE / 2, y - MARKER_SIZE / 2,
                u + MARKER_SIZE, 0, MARKER_SIZE, MARKER_SIZE, MARKER_SIZE, MARKER_SIZE, 72, MARKER_SIZE, fill);
        graphics.blit(RenderPipelines.GUI_TEXTURED, MARKERS_TEXTURE_ID, x - MARKER_SIZE / 2, y - MARKER_SIZE / 2,
                u, 0, MARKER_SIZE, MARKER_SIZE, MARKER_SIZE, MARKER_SIZE, 72, MARKER_SIZE, outline);
    }

    private static int fade(int argb, int alpha) {
        return (alpha << 24) | (argb & 0xFFFFFF);
    }

    private static int lighten(int rgb, double t) {
        int r = (int) (((rgb >> 16) & 0xFF) + (255 - ((rgb >> 16) & 0xFF)) * t);
        int g = (int) (((rgb >> 8) & 0xFF) + (255 - ((rgb >> 8) & 0xFF)) * t);
        int b = (int) ((rgb & 0xFF) + (255 - (rgb & 0xFF)) * t);
        return (r << 16) | (g << 8) | b;
    }

    private void drawControls(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CloudyClouds.Theme style) {
        int ink = 0xFF000000 | style.ink;
        MapControl hoveredControl = null;
        for (MapControl control : controls) {
            if (!isControlVisible(control)) {
                continue;
            }
            int x = controlX(control);
            int y = controlY(control);
            boolean hovered = isMouseOver(control, mouseX, mouseY);
            boolean enabled = isControlEnabled(control);
            int colour = !enabled ? fade(ink, 0x45)
                    : hovered ? 0xFF000000 | style.accent
                    : controlOff(control) ? fade(ink, 0x70) : ink;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS_TEXTURE_ID, x, y, control.icon() * MAP_WIDGET_SIZE, 0,
                    MAP_WIDGET_SIZE, MAP_WIDGET_SIZE, MAP_WIDGET_SIZE, MAP_WIDGET_SIZE, 256, 16, colour);
            if (hovered) {
                hoveredControl = control;
            }
        }
        if (hoveredControl != null) {
            String tooltip = Component.translatable(hoveredControl.tooltipKey()).getString();
            int x = controlX(hoveredControl);
            int tooltipX = hoveredControl.column() < 0 ? x + MAP_WIDGET_SIZE + 8 : x - font.width(tooltip) - 8;
            tooltipX = Math.clamp(tooltipX, 4, Math.max(4, width - font.width(tooltip) - 8));
            int tooltipY = Math.clamp(controlY(hoveredControl) + 1, 4, Math.max(4, height - 18));
            drawNote(graphics, tooltipX - 4, tooltipY - 3, tooltipX + font.width(tooltip) + 4, tooltipY + 11, style);
            graphics.text(font, tooltip, tooltipX, tooltipY, ink, false);
        }
    }

    private int controlX(MapControl control) {
        return control.column() < 0
                ? viewportX - MARGIN_SIDE / 2 - MAP_WIDGET_SIZE / 2 - 2
                : viewportX + viewportWidth + MARGIN_SIDE / 2 - MAP_WIDGET_SIZE / 2 + 2;
    }

    private int controlY(MapControl control) {
        return viewportY + 2 + control.row() * CONTROL_STEP;
    }

    private boolean isMouseOver(MapControl control, double mouseX, double mouseY) {
        if (!isControlVisible(control)) {
            return false;
        }
        int x = controlX(control);
        int y = controlY(control);
        return mouseX >= x - 1 && mouseX < x + MAP_WIDGET_SIZE + 1
                && mouseY >= y - 1 && mouseY < y + MAP_WIDGET_SIZE + 1;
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
            return !(selectedWaypoint >= 0 && selectedWaypoint < waypoints.size()
                    && waypoints.get(selectedWaypoint).hidden());
        }
        if (control.action() == MapAction.UNHIDE_WAYPOINT) {
            return selectedWaypoint >= 0 && selectedWaypoint < waypoints.size()
                    && waypoints.get(selectedWaypoint).hidden();
        }
        return true;
    }

    private boolean controlOff(MapControl control) {
        return switch (control.action()) {
            case TOGGLE_PLAYER -> !ClientSettings.showPlayerMarker;
            case TOGGLE_WAYPOINTS -> !ClientSettings.showWaypoints;
            case TOGGLE_HIDDEN_WAYPOINTS -> !ClientSettings.showHiddenWaypoints;
            case TOGGLE_LABELS -> !ClientSettings.showLabels;
            case TOGGLE_SEPIA -> !ClientSettings.sepiaMap;
            default -> false;
        };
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
            if (!ClientSettings.showWaypoints || waypoint.hidden() && !ClientSettings.showHiddenWaypoints) {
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
        if (IgnemAdFerrumClient.MAP_TELEPORT_KEY.matches(event) && canTeleport()) {
            MapCursor cursor = cursorAt(lastMouseX, lastMouseY);
            if (cursor != null) {
                ClientPacketDistributor.sendToServer(new MapTeleportC2S(cursor.worldX(), cursor.worldZ()));
                minecraft.setScreen(null);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private static boolean canTeleport() {
        var player = Minecraft.getInstance().player;
        return projection != null && player != null
                && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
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
        activate(action);
        ClientSettings.save();
    }

    private void activate(MapAction action) {
        switch (action) {
            case ADD_WAYPOINT -> beginWaypointName(false);
            case DELETE_WAYPOINT -> deleteSelectedWaypoint();
            case RENAME_WAYPOINT -> beginWaypointName(true);
            case SHARE_WAYPOINT -> copySelectedWaypointCoordinates();
            case HIDE_WAYPOINT -> setSelectedWaypointHidden(true);
            case UNHIDE_WAYPOINT -> setSelectedWaypointHidden(false);
            case TOGGLE_PLAYER -> ClientSettings.showPlayerMarker = !ClientSettings.showPlayerMarker;
            case TOGGLE_WAYPOINTS -> ClientSettings.showWaypoints = !ClientSettings.showWaypoints;
            case TOGGLE_HIDDEN_WAYPOINTS -> ClientSettings.showHiddenWaypoints = !ClientSettings.showHiddenWaypoints;
            case TOGGLE_LABELS -> ClientSettings.showLabels = !ClientSettings.showLabels;
            case TOGGLE_SEPIA -> ClientSettings.sepiaMap = !ClientSettings.sepiaMap;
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
            case CYCLE_FOG_THEME -> {
                CloudyClouds.cycleTheme();
                paintedFogVersion = Integer.MIN_VALUE;
            }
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