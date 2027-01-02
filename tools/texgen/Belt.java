import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import javax.imageio.ImageIO;

public class Belt {
    static final int[] LEATHER = {0x3B2415, 0x4E311D, 0x634027, 0x785033, 0x8E6342};
    static final int[] DARK = {0x1E1613, 0x2B201B, 0x382A23, 0x47362C, 0x584437};
    static final int[] STRAW = {0x6E5527, 0x8A6C33, 0xA58643, 0xBF9F57, 0xD3B66E};
    static final int[] IRON = {0x33363B, 0x4B4F55, 0x686D74, 0x868C93, 0xA9AEB4};
    static final int[] BRASS = {0x5E4520, 0x7D5E2B, 0x9E7A3A, 0xBD974E, 0xD8B56B};
    static final int[] CORD = {0x5B4A33, 0x766243, 0x917B57, 0xAB946D, 0xC2AC84};
    static final int[] WOOD = {0x4A3520, 0x5F452A, 0x755736, 0x8B6A45, 0xA07D55};
    static final int[] LINEN = {0x6F6450, 0x877A62, 0x9F9277, 0xB5A88C, 0xC9BDA2};
    static final int[] RED = {0x3F1513, 0x571D19, 0x702822, 0x87352C, 0x9C4439};
    static final int[] FEATHER = {0x6E685E, 0x8F887B, 0xB0A898, 0xCDC5B4, 0xE2DBCB};

    static final int SHEET = 64;

    record Box(double x0, double y0, double z0, double x1, double y1, double z1, int[] ink, char kind) {
    }

    final BufferedImage sheet = new BufferedImage(SHEET, SHEET, BufferedImage.TYPE_INT_ARGB);
    final List<String> elements = new ArrayList<>();
    int x, y, row;

    static int noise(int x, int y, int seed) {
        return new Random(x * 7919L + y * 104729L + seed * 31L).nextInt(100);
    }

    String face(Box box, String side, double wide, double tall, int seed) {
        int w = Math.max(1, (int) Math.round(wide * 2));
        int h = Math.max(1, (int) Math.round(tall * 2));
        if (x + w > SHEET) {
            x = 0;
            y += row;
            row = 0;
        }
        if (y + h > SHEET) {
            throw new IllegalStateException("no room");
        }
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int tone = 2 + (noise(i / 2, j, seed) < 18 ? -1 : noise(i, j / 2, seed + 1) < 16 ? 1 : 0);
                boolean edge = i == 0 || j == 0 || i == w - 1 || j == h - 1;
                int[] ink = box.ink();
                switch (box.kind()) {
                    case 'h' -> {
                        if (edge) {
                            tone = j == h - 1 || i == w - 1 ? 0 : 1;
                        } else if (w > 5 && h > 5 && (i == 1 || i == w - 2 || j == h - 2) && (i + j) % 2 == 0) {
                            tone = 4;
                        } else if (j < h / 3) {
                            tone++;
                        }
                    }
                    case 'm' -> tone = edge ? j == h - 1 || i == w - 1 ? 1 : 4 : tone + 1;
                    case 'w' -> tone = (i / 2 + j / 2) % 2 == 0 ? 3 : 1 + (noise(i, j, seed) < 30 ? 1 : 0);
                    case 'c' -> tone = (i + j) % 3 == 0 ? 1 : 3;
                    case 'f' -> tone = (j + i) % 2 == 0 ? 3 : 2;
                    default -> tone += i == 0 ? 1 : i == w - 1 ? -1 : 0;
                }
                sheet.setRGB(x + i, y + j, 0xFF000000 | ink[Math.clamp(tone, 0, 4)]);
            }
        }
        double unit = 16.0 / SHEET;
        String uv = num(x * unit) + "," + num(y * unit) + "," + num((x + w) * unit) + "," + num((y + h) * unit);
        x += w;
        row = Math.max(row, h);
        return "\"" + side + "\":{\"uv\":[" + uv + "],\"texture\":\"#all\"}";
    }

    static String num(double value) {
        return String.format(Locale.ROOT, "%.4f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    Belt box(double x0, double y0, double z0, double x1, double y1, double z1, int[] ink, char kind) {
        Box box = new Box(x0, y0, z0, x1, y1, z1, ink, kind);
        int seed = elements.size() * 7;
        List<String> faces = List.of(face(box, "south", x1 - x0, y1 - y0, seed), face(box, "north", x1 - x0, y1 - y0, seed + 1),
                face(box, "east", z1 - z0, y1 - y0, seed + 2), face(box, "west", z1 - z0, y1 - y0, seed + 3),
                face(box, "up", x1 - x0, z1 - z0, seed + 4), face(box, "down", x1 - x0, z1 - z0, seed + 5));
        elements.add("{\"from\":[" + num(x0) + "," + num(y0) + "," + num(z0) + "],\"to\":[" + num(x1) + "," + num(y1) + "," + num(z1) + "],\"faces\":{"
                + String.join(",", faces) + "}}");
        return this;
    }

    Belt wide(double w, double y0, double y1, double z0, double z1, int[] ink, char kind) {
        return box(8 - w / 2, y0, z0, 8 + w / 2, y1, z1, ink, kind);
    }

    static Path assets = Path.of("src/main/resources/assets/epos");

    void save(String name, double low, double size) throws Exception {
        Path texture = assets.resolve("textures/item/belt/" + name + ".png");
        Path model = assets.resolve("models/item/belt/" + name + ".json");
        Files.createDirectories(texture.getParent());
        Files.createDirectories(model.getParent());
        ImageIO.write(sheet, "png", texture.toFile());
        String up = num((8 - low) * size - 8);
        Files.writeString(model, "{\"textures\":{\"all\":\"epos:item/belt/" + name + "\",\"particle\":\"epos:item/belt/" + name + "\"},\"gui_light\":\"side\",\"display\":{"
                + "\"fixed\":{\"rotation\":[0,180,0],\"translation\":[0," + up + ",0],\"scale\":[" + num(size) + "," + num(size) + "," + num(size) + "]},"
                + "\"ground\":{\"translation\":[0,3,0],\"scale\":[0.8,0.8,0.8]}},\"elements\":[" + String.join(",", elements) + "]}\n");
    }

    static final String[] FILL = {"empty", "half", "full"};

    static void pouches() throws Exception {
        for (int i = 0; i < 3; i++) {
            double deep = new double[] {1.2, 2.2, 3.4}[i];
            double low = new double[] {3.2, 2.9, 2.4}[i];
            double w = new double[] {4.6, 5, 5.4}[i];
            new Belt().wide(w, low, 7, 8, 8 + deep, LEATHER, 'h').wide(w + 0.4, 5, 7.3, 8, 8.5 + deep, LEATHER, 'h')
                    .wide(0.9, 4.1, 5.6, 8.3 + deep, 8.8 + deep, DARK, 'p').wide(1.3, 4.3, 5, 8.6 + deep, 9 + deep, BRASS, 'm')
                    .box(6.2, 6.8, 7.4, 7.1, 8.6, 8.4, DARK, 'p').box(8.9, 6.8, 7.4, 9.8, 8.6, 8.4, DARK, 'p').save("belt_pouch_" + FILL[i], low, 1.6);
            double round = new double[] {1.2, 2.4, 3.6}[i];
            double side = new double[] {3.2, 3.8, 4.4}[i];
            Belt straw = new Belt().wide(side, low, 6, 8, 8 + round, STRAW, 'w').wide(side - 0.8, low - 0.5, low, 8.3, 7.7 + round, STRAW, 'w')
                    .wide(side - 1.2, 6, 6.7, 8.2, 7.8 + round, CORD, 'c');
            (i == 2 ? straw.wide(side - 0.6, 6.7, 7.8, 8, 8 + round, STRAW, 'w') : straw.wide(side - 0.4, 6.7, 7.5, 8, 8.1 + round, STRAW, 'w'))
                    .box(7.6, 6.4, 7.4, 8.4, 8.6, 8.3, CORD, 'c').box(9, 4.6, 7.9 + round, 9.5, 6.4, 8.3 + round, CORD, 'c').save("straw_pouch_" + FILL[i], low - 0.5, 1.6);
            double bag = new double[] {1.4, 2.8, 4.2}[i];
            double bottom = new double[] {2, 1.6, 1}[i];
            new Belt().wide(7.4, bottom, 7.4, 8, 8 + bag, LINEN, 'x').wide(7.8, 3.9, 7.8, 8, 8.5 + bag, LEATHER, 'h')
                    .box(5.4, 2.9, 8.3 + bag, 6.3, 4.6, 8.8 + bag, DARK, 'p').box(9.7, 2.9, 8.3 + bag, 10.6, 4.6, 8.8 + bag, DARK, 'p')
                    .box(5.3, 3.2, 8.6 + bag, 6.4, 3.9, 9 + bag, BRASS, 'm').box(9.6, 3.2, 8.6 + bag, 10.7, 3.9, 9 + bag, BRASS, 'm')
                    .box(4, 7, 8, 4.9, 11, 8.6, DARK, 'p').box(11.1, 7, 8, 12, 11, 8.6, DARK, 'p').save("satchel_" + FILL[i], bottom, 1.35);
        }
    }

    static void quiver() throws Exception {
        for (int i = 0; i < 3; i++) {
            Belt quiver = new Belt().wide(3.4, 0, 10.4, 8, 11.2, LEATHER, 'h').wide(3.8, 9.4, 10.6, 7.8, 11.4, DARK, 'h')
                    .wide(3.8, -0.4, 0.9, 7.8, 11.4, DARK, 'h').wide(3.7, 5, 5.9, 7.9, 11.3, DARK, 'p').wide(1, 4.9, 6, 11.2, 11.6, BRASS, 'm');
            double[][] shafts = {{7, 8.8}, {9, 10.3}, {8.8, 8.7}, {7.1, 10.4}, {8, 9.6}};
            for (int a = 0; a < new int[] {0, 2, 5}[i]; a++) {
                double sx = shafts[a][0], sz = shafts[a][1], top = 13.2 + a % 3 * 0.5;
                quiver.box(sx - 0.2, 10, sz - 0.2, sx + 0.2, top, sz + 0.2, WOOD, 'p')
                        .box(sx - 0.55, top - 2, sz - 0.1, sx + 0.55, top - 0.3, sz + 0.1, a % 2 == 0 ? FEATHER : RED, 'f');
            }
            quiver.save("quiver_" + FILL[i], -0.4, 1);
        }
    }

    static final String[] SIZES = {"dagger_sheath", "sword_sheath", "long_sword_sheath"};

    static final double[] WIDE = {2, 2.2, 2.4};
    static final double[] DOWN = {7, 12, 16};
    static final double THICK = 0.55;
    static final String[] METALS = {"bronze", "iron", "rusty_iron", "steel", "black_steel", "hartstal", "moralite", "cursed_moralite"};
    static final int[][] METAL = {
        {0x573A21, 0x74491F, 0x935C2C, 0xB0713A, 0xCB8B4C}, {0x343334, 0x4B4A4B, 0x656463, 0x81807D, 0x9F9D98},
        {0x3F3632, 0x564A44, 0x6F6159, 0x8A7B70, 0xA5978A}, {0x343B45, 0x4D5763, 0x6B7782, 0x8D9AA4, 0xB2BEC5},
        {0x111317, 0x1C1D21, 0x29282C, 0x39363A, 0x534D51}, {0x272E37, 0x3B4551, 0x566371, 0x758393, 0x97A5B3},
        {0x1E1513, 0x2E1F1C, 0x402A26, 0x533632, 0x674540}, {0x161A13, 0x242A1F, 0x343C2C, 0x47513B, 0x5A6449}};

    static Belt cover(int size, int[] ink, char kind) {
        return new Belt().wide(WIDE[size], 8 - DOWN[size], 8, 8 - THICK, 8 + THICK, ink, kind);
    }

    static Belt fittings(int size, int[] ink, char kind) {
        double w = WIDE[size], down = DOWN[size], t = THICK;
        return new Belt().wide(w + 0.3, 7, 8.1, 7.85 - t, 8.15 + t, ink, kind).wide(w + 0.2, 7.6 - down, 9 - down, 7.9 - t, 8.1 + t, ink, kind)
                .wide(w - 1, 7 - down, 7.6 - down, 8.1 - t, 7.9 + t, ink, kind);
    }

    static Belt wrap(int size, int[] ink, char kind) {
        double w = WIDE[size], down = DOWN[size], t = THICK;
        Belt belt = new Belt();
        for (double at = 5; at > 10 - down; at -= 2) {
            belt.wide(w + 0.1, at - 0.35, at + 0.35, 7.95 - t, 8.05 + t, ink, kind);
        }
        return belt;
    }

    static Belt hilt(int size) {
        double grip = new double[] {3, 3.6, 5.4}[size];
        double guard = new double[] {3.6, 6, 7.4}[size];
        return new Belt().wide(guard, 8.3, 9.1, 7.5, 8.5, IRON, 'm').wide(1, 9.1, 9.1 + grip, 7.5, 8.5, DARK, 'c').wide(1.7, 9.1 + grip, 10.5 + grip, 7.3, 8.7, IRON, 'm');
    }

    interface Where {
        boolean at(double along, double length);
    }

    static final Where COVER = (along, length) -> along >= 1.9 && along <= length - 2.4;
    static final Where FITTING = (along, length) -> along < 1.9 || along > length - 2.4;
    static final Where WRAP = (along, length) -> COVER.at(along, length) && ((int) Math.floor(along - 1.9)) % 3 == 1;

    static void flat(String name, int size, int[] ink, Where where) throws Exception {
        double length = new double[] {9.5, 14, 18}[size], half = 1.45;
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        double c = Math.sqrt(0.5), mx = 8 + length / 2 * c, my = 8 - length / 2 * c;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x + 0.5 - mx, dy = y + 0.5 - my;
                double along = (-dx + dy) * c, aside = (dx + dy) * c;
                double narrow = along > length - 2 ? half - 0.4 : half;
                if (along < -0.2 || along > length || Math.abs(aside) > narrow || !where.at(along, length)) {
                    continue;
                }
                int tone = aside < -narrow + 0.8 ? 3 : aside > narrow - 0.8 ? 1 : 2;
                tone += along < 1 || along > length - 1 ? 1 : 0;
                image.setRGB(x, y, 0xFF000000 | ink[Math.min(4, tone)]);
            }
        }
        String full = SIZES[size] + "_flat_" + name;
        ImageIO.write(image, "png", assets.resolve("textures/item/belt/" + full + ".png").toFile());
        Files.writeString(assets.resolve("models/item/belt/" + full + ".json"), "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"epos:item/belt/" + full + "\"}}\n");
    }

    static void sheaths() throws Exception {
        for (int size = 0; size < 3; size++) {
            double low = 7 - DOWN[size];
            String name = SIZES[size] + "_";
            cover(size, LEATHER, 'h').save(name + "cover_plain", low, 1);
            cover(size, DARK, 'h').save(name + "cover_dark", low, 1);
            cover(size, WOOD, 'p').save(name + "cover_wood", low, 1);
            wrap(size, CORD, 'c').save(name + "wrap_cord", low, 1);
            wrap(size, RED, 'p').save(name + "wrap_red", low, 1);
            fittings(size, DARK, 'h').save(name + "fittings_plain", low, 1);
            hilt(size).save(name + "hilt", low, 1);
            flat("cover_plain", size, LEATHER, COVER);
            flat("cover_dark", size, DARK, COVER);
            flat("cover_wood", size, WOOD, COVER);
            flat("wrap_cord", size, CORD, WRAP);
            flat("wrap_red", size, RED, WRAP);
            flat("fittings_plain", size, DARK, FITTING);
            for (int i = 0; i < METALS.length; i++) {
                fittings(size, METAL[i], 'm').save(name + "fittings_" + METALS[i], low, 1);
                flat("fittings_" + METALS[i], size, METAL[i], FITTING);
            }
        }
    }

    static void icon(String name, String[] rows, int[]... inks) throws Exception {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                char at = rows[y].charAt(x);
                if (at != '.') {
                    int code = at >= 'a' ? at - 'a' + 10 : at - '0';
                    image.setRGB(x, y, 0xFF000000 | inks[code / 5][code % 5]);
                }
            }
        }
        ImageIO.write(image, "png", assets.resolve("textures/item/" + name + ".png").toFile());
    }

    public static void main(String[] args) throws Exception {
        pouches();
        quiver();
        sheaths();
        icon("quiver", new String[] {
            "..........jj.jj.", ".......ii.ijji..", ".......jii.ggii.", "........gg.g.ii.", ".......bcddcgi..", "......bcdeeddb..",
            "......a12332ca..", ".....0123321a...", ".....0123321....", "....0123321.....", "....bcddcb......", "...0123321......",
            "..01233210......", "..0122210.......", "..bcddca........", "...abba........."}, LEATHER, DARK, DARK, FEATHER);
    }
}
