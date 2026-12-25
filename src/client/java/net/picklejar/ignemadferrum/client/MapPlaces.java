package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.KnownSettlements;
import net.picklejar.ignemadferrum.network.SettlementsS2C;

import java.util.LinkedHashSet;
import java.util.Set;

public final class MapPlaces {
    private static final int DASH = 4;
    private static final int GAP = 3;
    private static final int HOVER = 6;
    private static final int SPARE = 96;

    private static final Layer KNOWN = new Layer(new LinkedHashSet<>(), new LinkedHashSet<>());
    private static final Layer SURVEY = new Layer(new LinkedHashSet<>(), new LinkedHashSet<>());
    private static final Layer[] LAYERS = {SURVEY, KNOWN};
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "map_settlements");
    private static final String[] HOUSE = {
            "   #   ",
            "  ###  ",
            " ##### ",
            "#######",
            " #...# ",
            " #.#.# ",
            " #.#.# ",
            " ##### "};

    private static DynamicTexture texture;
    private static Sheet drawn;
    private static int revision;

    private record Sheet(View view, int ink, int paper, int revision) {
    }

    private record Layer(Set<KnownSettlements.Place> places, Set<KnownSettlements.Road> roads) {
        void clear() {
            places.clear();
            roads.clear();
        }
    }

    record View(double originX, double originZ, double blocksX, double blocksZ, int left, int top, int right, int bottom) {
        double x(double blockX) {
            return originX + blockX * blocksX;
        }

        double y(double blockZ) {
            return originZ + blockZ * blocksZ;
        }

        boolean holds(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }

        View spread() {
            return new View(originX, originZ, blocksX, blocksZ, left - SPARE, top - SPARE, right + SPARE, bottom + SPARE);
        }

        boolean covers(View other, double shiftX, double shiftY) {
            return blocksX == other.blocksX && blocksZ == other.blocksZ
                    && shiftX == Math.rint(shiftX) && shiftY == Math.rint(shiftY)
                    && left + shiftX <= other.left && top + shiftY <= other.top
                    && right + shiftX >= other.right && bottom + shiftY >= other.bottom;
        }
    }

    private MapPlaces() {
    }

    public static void install() {
        SettlementsS2C.clientHandler = MapPlaces::accept;
    }

    private static void accept(SettlementsS2C packet) {
        Layer layer = packet.survey() ? SURVEY : KNOWN;
        if (packet.reset()) {
            layer.clear();
        } else if (!packet.survey()) {
            for (KnownSettlements.Place place : packet.places()) {
                if (layer.places().stream().noneMatch(known -> known.x() == place.x() && known.z() == place.z())) {
                    TerritoryToast.show(Notices.SETTLEMENT, title(place).getString());
                }
            }
        }
        layer.places().addAll(packet.places());
        layer.roads().addAll(packet.roads());
        revision++;
    }

    private static Component title(KnownSettlements.Place place) {
        return place.name().orElseGet(() -> Component.translatable(place.id().toLanguageKey("settlement")));
    }

    public static void clear() {
        KNOWN.clear();
        SURVEY.clear();
        revision++;
    }

    static Component draw(GuiGraphicsExtractor graphics, View view, int ink, int paper, int mouseX, int mouseY) {
        int width = view.right() - view.left();
        int height = view.bottom() - view.top();
        if (width <= 0 || height <= 0) {
            return null;
        }
        if (drawn == null || drawn.ink() != ink || drawn.paper() != paper || drawn.revision() != revision
                || !drawn.view().covers(view, shift(view.originX(), drawn.view().originX()), shift(view.originZ(), drawn.view().originZ()))) {
            drawn = new Sheet(view.spread(), ink, paper, revision);
            paint(drawn, width + 2 * SPARE, height + 2 * SPARE);
        }
        int atX = drawn.view().left() + (int) shift(view.originX(), drawn.view().originX());
        int atY = drawn.view().top() + (int) shift(view.originZ(), drawn.view().originZ());
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, atX, atY, 0, 0, width + 2 * SPARE, height + 2 * SPARE,
                width + 2 * SPARE, height + 2 * SPARE);
        Component hovered = null;
        for (Layer layer : LAYERS) {
            for (KnownSettlements.Place place : layer.places()) {
                double x = view.x(place.x());
                double y = view.y(place.z());
                if (view.holds(x, y) && Math.abs(mouseX - x) <= HOVER && Math.abs(mouseY - y) <= HOVER) {
                    hovered = title(place);
                }
            }
        }
        return hovered;
    }

    private static double shift(double now, double then) {
        double shift = now - then;
        double whole = Math.rint(shift);
        return Math.abs(shift - whole) < 1.0E-6 ? whole : shift;
    }

    private static void paint(Sheet sheet, int width, int height) {
        if (texture == null || texture.getPixels().getWidth() != width || texture.getPixels().getHeight() != height) {
            texture = new DynamicTexture(() -> "IAF map settlements", new NativeImage(width, height, true));
            Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
        }
        NativeImage image = texture.getPixels();
        image.fillRect(0, 0, width, height, 0);
        for (Layer layer : LAYERS) {
            for (KnownSettlements.Road road : layer.roads()) {
                road(image, sheet.view(), road.line(), sheet.ink());
            }
        }
        for (Layer layer : LAYERS) {
            for (KnownSettlements.Place place : layer.places()) {
                double x = sheet.view().x(place.x());
                double y = sheet.view().y(place.z());
                if (sheet.view().holds(x, y)) {
                    house(image, (int) Math.round(x) - sheet.view().left(), (int) Math.round(y) - sheet.view().top(),
                            sheet.ink(), sheet.paper());
                }
            }
        }
        texture.upload();
    }

    private static void road(NativeImage image, View view, int[] line, int ink) {
        double walked = 0.0;
        for (int i = 0; i + 3 < line.length; i += 2) {
            double x = view.x(line[i]);
            double y = view.y(line[i + 1]);
            double dx = view.x(line[i + 2]) - x;
            double dy = view.y(line[i + 3]) - y;
            double length = Math.hypot(dx, dy);
            if (view.holds(x, y) || view.holds(x + dx, y + dy)) {
                for (double at = 0.0; at < length; at++) {
                    if ((walked + at) % (DASH + GAP) < DASH) {
                        dot(image, (int) Math.round(x + dx * at / length) - view.left(),
                                (int) Math.round(y + dy * at / length) - view.top(), ink);
                    }
                }
            }
            walked += length;
        }
    }

    private static void house(NativeImage image, int x, int y, int ink, int paper) {
        for (int row = 0; row < HOUSE.length; row++) {
            for (int column = 0; column < HOUSE[row].length(); column++) {
                char mark = HOUSE[row].charAt(column);
                if (mark != ' ') {
                    dot(image, x + column - HOUSE[row].length() / 2, y + row - HOUSE.length / 2, mark == '#' ? ink : paper);
                }
            }
        }
    }

    private static void dot(NativeImage image, int x, int y, int colour) {
        if (x >= 0 && y >= 0 && x < image.getWidth() && y < image.getHeight()) {
            image.setPixel(x, y, colour);
        }
    }
}
