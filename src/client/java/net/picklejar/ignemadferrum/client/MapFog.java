package net.picklejar.ignemadferrum.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.MapCells;
import net.picklejar.ignemadferrum.map.MapPackInfo;
import net.picklejar.ignemadferrum.network.MapExploredS2C;
import net.picklejar.ignemadferrum.settings.Features;

/**
 * Fog of war over the world map, in the manner of a hand-drawn campaign map: the places the player has walked are
 * drawn in full; the rest of a region they have set foot in shows only its outline, faintly; the unknown is bare
 * paper with a torn, inked edge and clouds drifting over it. The paper and clouds come in three styles the player
 * picks (parchment, ash, blood).
 */
public final class MapFog {
    public enum Theme {
        PARCHMENT("parchment", 0xE0D3B8, 0x3A2A22, 0x7A1E1A),
        ASH("ash", 0x6E6468, 0x120C0E, 0xB8402E),
        BLOOD("blood", 0x872923, 0x1A0706, 0xE8D5B0),
        COZY("cozy", 0xF0E2C4, 0x4A3322, 0x8A3A22),
        MOSS("moss", 0xB4BD96, 0x3B2A1C, 0x6A2A1A);

        final String id;
        final int paper;
        final int ink;
        // headings, selected and hovered: oxblood (bone on blood paper)
        final int accent;
        final Identifier clouds;

        Theme(String id, int paper, int ink, int accent) {
            this.id = id;
            this.paper = paper;
            this.ink = ink;
            this.accent = accent;
            this.clouds = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/map/clouds_" + id + ".png");
        }

        Theme next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    // cloud sprite 0 big 1 mid 2 small
    private record Sprite(int u, int v, int width, int height, int kind) {}

    private record Cloud(int pixelX, int pixelZ, Sprite sprite, double scale, double phase) {}

    private static final int CLOUD_TEXTURE_WIDTH = 256;
    private static final int CLOUD_TEXTURE_HEIGHT = 137;
    // cloud grid, map px
    private static final int GRID = 16;
    // walk this share and the whole region opens
    private static final double COMPLETE_SHARE = 0.75;

    private static final IntOpenHashSet explored = new IntOpenHashSet();
    private static final Set<String> charted = new HashSet<>();
    // in order found (for the chronicle)
    private static final List<String> discovered = new ArrayList<>();
    private static boolean received;
    private static int version;
    private static Theme theme;
    private static List<Sprite> sprites;
    private static List<Cloud> clouds = List.of();
    private static boolean[] seenPacks = new boolean[0];

    private MapFog() {
    }

    public static void install() {
        MapExploredS2C.clientHandler = MapFog::accept;
    }

    private static void accept(MapExploredS2C packet) {
        if (packet.reset()) {
            explored.clear();
            charted.clear();
            discovered.clear();
        }
        for (int cell : packet.cells()) {
            explored.add(cell);
        }
        charted.addAll(Arrays.asList(packet.charted()));
        for (String territory : packet.discovered()) {
            if (!discovered.contains(territory)) {
                discovered.add(territory);
                if (!packet.reset()) {
                    TerritoryToast.show(territory);
                }
            }
        }
        received = true;
        version++;
    }

    public static void clear() {
        explored.clear();
        charted.clear();
        discovered.clear();
        received = false;
        version++;
    }

    public static List<String> discovered() {
        return List.copyOf(discovered);
    }

    // always true without fog
    public static boolean packSeen(int pack) {
        return !received || (pack >= 0 && pack < seenPacks.length && seenPacks[pack]);
    }

    // only after the server told us what's explored (server without the mod = whole map)
    public static boolean active() {
        return received && Features.on(Features.Feature.MAP_FOG);  // fog off on server
    }

    public static int version() {
        return version + theme().ordinal() * 1_000_003;
    }

    public static Theme theme() {
        if (theme == null) {
            ClientSettings.load();
            theme = Theme.PARCHMENT;
            for (Theme candidate : Theme.values()) {
                if (candidate.id.equals(ClientSettings.fogTheme)) {
                    theme = candidate;
                }
            }
        }
        return theme;
    }

    public static void cycleTheme() {
        setTheme(theme().next());
    }

    public static void setTheme(Theme next) {
        theme = next;
        ClientSettings.fogTheme = next.id;
        ClientSettings.save();
    }

    // fogged map from the clean one: explored px as is with a torn ink rim, rest of a visited region faint outline,
    // everything else paper. clouds over the unknown
    public static void paint(int[] source, int[] target, short[] pixelPack, String[] packNames, int width, int height) {
        Theme style = theme();
        int cellsWide = (width + MapCells.CELL_PIXELS - 1) / MapCells.CELL_PIXELS;
        int cellsHigh = (height + MapCells.CELL_PIXELS - 1) / MapCells.CELL_PIXELS;
        boolean[] cellKnown = new boolean[cellsWide * cellsHigh];
        for (int key : explored) {
            int cx = MapCells.x(key);
            int cz = MapCells.z(key);
            if (cx < cellsWide && cz < cellsHigh) {
                cellKnown[cz * cellsWide + cx] = true;
            }
        }

        // known px: cell under it nudged by noise so the edge looks torn
        int packCount = packNames == null ? 0 : packNames.length;
        boolean[] known = new boolean[width * height];
        int[] packPixels = new int[Math.max(1, packCount)];
        int[] packKnown = new int[Math.max(1, packCount)];
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                int cell = cellAt(cellKnown, cellsWide, width, height, x, z);
                boolean k;
                // noise only near the edge (both kinds within 2px), saves time
                if (cell == cellAt(cellKnown, cellsWide, width, height, x - 2, z - 2)
                        && cell == cellAt(cellKnown, cellsWide, width, height, x + 2, z - 2)
                        && cell == cellAt(cellKnown, cellsWide, width, height, x - 2, z + 2)
                        && cell == cellAt(cellKnown, cellsWide, width, height, x + 2, z + 2)) {
                    k = cell == 1;
                } else {
                    int jx = (int) Math.round((valueNoise(x, z, 5, 11) - 0.5) * 3.2);
                    int jz = (int) Math.round((valueNoise(x, z, 5, 23) - 0.5) * 3.2);
                    k = cellAt(cellKnown, cellsWide, width, height, x + jx, z + jz) == 1;
                }
                known[z * width + x] = k;
                if (pixelPack != null) {
                    int pack = pixelPack[z * width + x];
                    if (pack >= 0 && pack < packCount) {
                        packPixels[pack]++;
                        if (k) {
                            packKnown[pack]++;
                        }
                    }
                }
            }
        }

        // 3/4 walked = whole region. land region visited or charted from a scroll shows outline (water only where you went)
        boolean[] complete = new boolean[Math.max(1, packCount)];
        boolean[] packSeen = new boolean[Math.max(1, packCount)];
        boolean[] packCharted = new boolean[Math.max(1, packCount)];
        boolean anyComplete = false;
        for (int pack = 0; pack < packCount; pack++) {
            MapPackInfo.Pack info = MapPackInfo.get(packNames[pack]);
            boolean water = info != null && info.water();
            complete[pack] = packPixels[pack] > 0 && packKnown[pack] >= packPixels[pack] * COMPLETE_SHARE;
            packCharted[pack] = charted.contains(packNames[pack]);
            packSeen[pack] = complete[pack] || packCharted[pack] || (!water && packKnown[pack] > 0);
            anyComplete |= complete[pack];
        }
        if (anyComplete) {
            for (int i = 0; i < known.length; i++) {
                int pack = pixelPack[i];
                if (pack >= 0 && pack < packCount && complete[pack]) {
                    known[i] = true;
                }
            }
        }

        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                int i = z * width + x;
                int colour;
                if (known[i]) {
                    int edge = distanceToUnknown(known, width, height, x, z);
                    colour = edge == 1 ? 0xFF000000 | style.ink
                            : edge == 2 ? shade(source[i], 0.72) : source[i];
                } else {
                    int grain = (int) ((hash(x, z, 7) & 7) - 3);
                    int paper = 0xFF000000 | addRgb(style.paper, grain);
                    int pack = pixelPack == null ? -1 : pixelPack[i];
                    if (pack >= 0 && pack < packSeen.length && packSeen[pack]) {
                        colour = packBorder(pixelPack, width, height, x, z, pack)
                                ? mix(paper, 0xFF000000 | style.ink, 0.55)
                                : mix(paper, source[i], 0.22);
                    } else {
                        colour = paper;
                    }
                    if (nearKnown(known, width, height, x, z)) {
                        colour = shade(colour, 0.86);
                    }
                }
                target[i] = colour;
            }
        }
        seenPacks = packSeen;
        clouds = scatterClouds(known, width, height, pixelPack, packCharted);
    }

    // 1 explored 0 not (clamped)
    private static int cellAt(boolean[] cellKnown, int cellsWide, int width, int height, int x, int z) {
        int cx = Math.clamp(x, 0, width - 1) / MapCells.CELL_PIXELS;
        int cz = Math.clamp(z, 0, height - 1) / MapCells.CELL_PIXELS;
        return cellKnown[cz * cellsWide + cx] ? 1 : 0;
    }

    // 1 if a 4-neighbour unknown, 2 if 2px away, else 0
    private static int distanceToUnknown(boolean[] known, int width, int height, int x, int z) {
        for (int d = 1; d <= 2; d++) {
            if (!knownAt(known, width, height, x - d, z) || !knownAt(known, width, height, x + d, z)
                    || !knownAt(known, width, height, x, z - d) || !knownAt(known, width, height, x, z + d)) {
                return d;
            }
        }
        return 0;
    }

    private static boolean nearKnown(boolean[] known, int width, int height, int x, int z) {
        return knownAt(known, width, height, x - 1, z) || knownAt(known, width, height, x + 1, z)
                || knownAt(known, width, height, x, z - 1) || knownAt(known, width, height, x, z + 1);
    }

    private static boolean knownAt(boolean[] known, int width, int height, int x, int z) {
        return x < 0 || z < 0 || x >= width || z >= height || known[z * width + x];
    }

    private static boolean packBorder(short[] pixelPack, int width, int height, int x, int z, int pack) {
        return (x > 0 && pixelPack[z * width + x - 1] != pack) || (z > 0 && pixelPack[(z - 1) * width + x] != pack);
    }

    // clouds over the unknown, 3 passes on a coarse grid: big everywhere, mid toward explored, small at the edge.
    // core never on explored/charted land, rim can lap over
    private static List<Cloud> scatterClouds(boolean[] known, int width, int height, short[] pixelPack,
                                             boolean[] packCharted) {
        List<Sprite> all = sprites();
        if (all.isEmpty()) {
            return List.of();
        }
        int gw = (width + GRID - 1) / GRID;
        int gh = (height + GRID - 1) / GRID;
        boolean[] blocked = new boolean[gw * gh];
        int[] distance = new int[gw * gh];
        Arrays.fill(distance, Integer.MAX_VALUE);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                if (known[z * width + x]) {
                    int c = (z / GRID) * gw + x / GRID;
                    if (!blocked[c]) {
                        blocked[c] = true;
                        distance[c] = 0;
                        queue.add(c);
                    }
                }
            }
        }
        // grid distance from explored, keeps small ones near the edge
        while (!queue.isEmpty()) {
            int c = queue.poll();
            int cx = c % gw;
            int cz = c / gw;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = cx + dx;
                    int nz = cz + dz;
                    if (nx >= 0 && nz >= 0 && nx < gw && nz < gh && distance[nz * gw + nx] > distance[c] + 1) {
                        distance[nz * gw + nx] = distance[c] + 1;
                        queue.add(nz * gw + nx);
                    }
                }
            }
        }
        if (pixelPack != null) {
            for (int c = 0; c < gw * gh; c++) {
                int px = Math.min(width - 1, (c % gw) * GRID + GRID / 2);
                int pz = Math.min(height - 1, (c / gw) * GRID + GRID / 2);
                int pack = pixelPack[pz * width + px];
                if (pack >= 0 && pack < packCharted.length && packCharted[pack]) {
                    blocked[c] = true;  // scroll cleared it
                }
            }
        }
        // rows of overlapping clouds, staggered so no paper peeks through
        int[] cover = new int[gw * gh];
        List<Cloud> result = new ArrayList<>();
        int[][] passes = {
                // kind, spacing x, spacing y (px), max dist from explored (cells, 0 any)
                {0, 230, 120, 0},
                {1, 120, 66, 30},
                {2, 52, 32, 7}};
        double[] mapScale = {4.0, 2.2, 1.3};
        for (int[] pass : passes) {
            int kind = pass[0];
            int stepX = pass[1];
            int stepZ = pass[2];
            List<Sprite> kindSprites = all.stream().filter(sprite -> sprite.kind() == kind).toList();
            if (kindSprites.isEmpty()) {
                continue;
            }
            for (int gz = -1; gz * stepZ < height + stepZ; gz++) {
                for (int gx = -1; gx * stepX < width + stepX; gx++) {
                    long h = hash(gx, gz, 101 + kind * 31);
                    int x = gx * stepX + ((gz & 1) == 0 ? 0 : stepX / 2)
                            + (int) ((h % stepX) - stepX / 2) * 2 / 5;
                    int z = gz * stepZ + (int) (((h >>> 12) % stepZ) - stepZ / 2) * 2 / 5;
                    int cx = Math.clamp(x, 0, width - 1) / GRID;
                    int cz = Math.clamp(z, 0, height - 1) / GRID;
                    int centre = cz * gw + cx;
                    if (pass[3] > 0 && distance[centre] > pass[3]) {
                        continue;
                    }
                    if (kind > 0 && cover[centre] >= 2) {
                        continue;  // big ones cover it already
                    }
                    Sprite sprite = kindSprites.get((int) ((h >>> 30) % kindSprites.size()));
                    int halfW = (int) (sprite.width() * mapScale[kind] / 2);
                    int halfH = (int) (sprite.height() * mapScale[kind] / 2);
                    // core off explored, rim may lap
                    if (!clear(blocked, gw, gh, x, z, (int) (halfW * 0.62), (int) (halfH * 0.62))) {
                        continue;
                    }
                    mark(cover, gw, gh, x, z, (int) (halfW * 0.8), (int) (halfH * 0.7));
                    result.add(new Cloud(x, z, sprite, mapScale[kind], ((h >>> 40) % 628) / 100.0));
                }
            }
        }
        // top down so lower ones lie over
        result.sort(Comparator.comparingInt(Cloud::pixelZ));
        return result;
    }

    private static boolean clear(boolean[] blocked, int gw, int gh, int x, int z, int halfW, int halfH) {
        for (int cz = Math.max(0, (z - halfH) / GRID); cz <= Math.min(gh - 1, Math.max(0, z + halfH) / GRID); cz++) {
            for (int cx = Math.max(0, (x - halfW) / GRID); cx <= Math.min(gw - 1, Math.max(0, x + halfW) / GRID); cx++) {
                if (blocked[cz * gw + cx]) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void mark(int[] cover, int gw, int gh, int x, int z, int halfW, int halfH) {
        for (int cz = Math.max(0, (z - halfH) / GRID); cz <= Math.min(gh - 1, Math.max(0, z + halfH) / GRID); cz++) {
            for (int cx = Math.max(0, (x - halfW) / GRID); cx <= Math.min(gw - 1, Math.max(0, x + halfW) / GRID); cx++) {
                cover[cz * gw + cx]++;
            }
        }
    }

    // drifting a bit. scale = screen px per map px
    public static void drawClouds(GuiGraphicsExtractor graphics, int mapX, int mapY, double scale,
                                  int clipLeft, int clipTop, int clipRight, int clipBottom) {
        double time = (System.currentTimeMillis() % 3_600_000L) / 1000.0;
        Identifier texture = theme().clouds;
        // in real screen px, each sprite px a whole number (1..14) of them, finer than gui and never uneven
        float gui = (float) Minecraft.getInstance().getWindow().getGuiScale();
        graphics.pose().pushMatrix();
        graphics.pose().scale(1.0F / gui, 1.0F / gui);
        for (Cloud cloud : clouds) {
            int texel = (int) Math.clamp(Math.round(cloud.scale() * scale * gui), 1, 14);
            int w = cloud.sprite().width() * texel;
            int h = cloud.sprite().height() * texel;
            int drift = (int) Math.round(Math.sin(time * 0.15 + cloud.phase()) * 3.0 * gui);
            int x = (int) Math.round((mapX + cloud.pixelX() * scale) * gui) - w / 2 + drift;
            int y = (int) Math.round((mapY + cloud.pixelZ() * scale) * gui) - h / 2;
            if (x + w < clipLeft * gui || y + h < clipTop * gui || x > clipRight * gui || y > clipBottom * gui) {
                continue;
            }
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, cloud.sprite().u(), cloud.sprite().v(),
                    w, h, cloud.sprite().width(), cloud.sprite().height(), CLOUD_TEXTURE_WIDTH, CLOUD_TEXTURE_HEIGHT);
        }
        graphics.pose().popMatrix();
    }

    private static List<Sprite> sprites() {
        if (sprites == null) {
            sprites = new ArrayList<>();
            try {
                var resource = Minecraft.getInstance().getResourceManager().getResource(
                        Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "maps/clouds.json"));
                if (resource.isPresent()) {
                    try (Reader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                            var rect = entry.getValue().getAsJsonArray();
                            sprites.add(new Sprite(rect.get(0).getAsInt(), rect.get(1).getAsInt(),
                                    rect.get(2).getAsInt(), rect.get(3).getAsInt(),
                                    entry.getKey().startsWith("large") ? 0 : entry.getKey().startsWith("med") ? 1 : 2));
                        }
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                // no clouds
            }
        }
        return sprites;
    }

    private static long hash(int x, int z, int salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return h & Long.MAX_VALUE;
    }

    // value noise 0..1 on a cell grid
    private static double valueNoise(int x, int z, int cell, int salt) {
        int x0 = Math.floorDiv(x, cell);
        int z0 = Math.floorDiv(z, cell);
        double tx = smooth((x - x0 * cell) / (double) cell);
        double tz = smooth((z - z0 * cell) / (double) cell);
        double a = unit(x0, z0, salt);
        double b = unit(x0 + 1, z0, salt);
        double c = unit(x0, z0 + 1, salt);
        double d = unit(x0 + 1, z0 + 1, salt);
        return (a + (b - a) * tx) * (1 - tz) + (c + (d - c) * tx) * tz;
    }

    private static double unit(int x, int z, int salt) {
        return (hash(x, z, salt) & 0xFFFF) / 65536.0;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static int shade(int argb, double factor) {
        int r = (int) (((argb >> 16) & 0xFF) * factor);
        int g = (int) (((argb >> 8) & 0xFF) * factor);
        int b = (int) ((argb & 0xFF) * factor);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int addRgb(int rgb, int delta) {
        int r = Math.clamp(((rgb >> 16) & 0xFF) + delta, 0, 255);
        int g = Math.clamp(((rgb >> 8) & 0xFF) + delta, 0, 255);
        int b = Math.clamp((rgb & 0xFF) + delta, 0, 255);
        return (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, double t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
