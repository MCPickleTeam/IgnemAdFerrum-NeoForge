import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

public class Bows {
    static final Path ASSETS = Path.of("src/main/resources/assets/epos");
    static final int SIZE = 32;
    static final int END = SIZE - 1;
    static final String[] WOODS = {"maple", "hornbeam", "beech", "larch", "cedar", "cypress"};
    static final String[] METALS = {"bronze", "iron", "rusty_iron", "steel", "black_steel", "hartstal", "moralite", "cursed_moralite"};

    static final int[] CORD = tones("6B6350 8A816A A89E85 C4BBA2 DAD3BD F0EBDB");
    static final int[] LEATHER = tones("2B1210 451915 6A2822 7A3027 8E3B2F A85242");
    static final int[] HORN = tones("17130F 2A231B 40362A 5A4C3A 786650 9A8669");
    static final int[] BONE = tones("5E5644 8A8270 A89F88 C6BDA6 DDD5BF F2EFE2");
    static final int[] SINEW = tones("7A5A34 96744A B08E60 C8A878 DCC294 EEDCB6");
    static final int[] IRON = tones("26282B 3E4247 595E64 7A7F84 9A9EA1 BFC2C3");
    static final int[] TWINE = tones("3E3420 584B2E 74643F 8F7E54 A8966A C2B184");
    static final int[] SHAFT = tones("3A2A17 54401F 6E5630 8A6F42 A58955 BDA26C");

    static final int[] HIDE = tones("4A3320 6B4B30 8C6644 A9805A C19A72 D8B68F");
    static final int[] FIBRE = tones("4B4A22 666331 817C42 9C9657 B5AE70 CCC68D");
    static final Map<String, int[]> CORDS = ordered("cord_linen", CORD, "cord_fibre", FIBRE, "cord_sinew", SINEW, "cord_hide", HIDE);
    static final Map<String, int[]> BACKINGS = ordered("backed_sinew", SINEW, "backed_hide", HIDE, "backed_horn", HORN);

    static Map<String, int[]> ordered(Object... pairs) {
        Map<String, int[]> all = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            all.put((String) pairs[i], (int[]) pairs[i + 1]);
        }
        return all;
    }

    static Map<String, int[]> tipKinds() throws Exception {
        Map<String, int[]> all = ordered("tips_horn", HORN, "tips_bone", BONE);
        for (String metal : METALS) {
            all.put("tips_" + metal, sampled("part/large/" + metal + "_guard"));
        }
        return all;
    }

    interface Ink {
        int at(int l, int d);
    }

    static int[] tones(String text) {
        return Arrays.stream(text.split(" ")).mapToInt(hex -> 0xFF000000 | Integer.parseInt(hex, 16)).toArray();
    }

    static double light(int c) {
        return .3 * (c >> 16 & 255) + .59 * (c >> 8 & 255) + .11 * (c & 255);
    }

    static int times(int c, double by) {
        int out = 255;
        for (int shift = 16; shift >= 0; shift -= 8) {
            out = out << 8 | (int) Math.min(255, (c >> shift & 255) * by);
        }
        return out;
    }

    static int[] planks(String wood, double by) throws Exception {
        List<Integer> all = opaque(ASSETS.resolve("textures/block/" + wood + "_planks.png"));
        int middle = all.get(all.size() * 6 / 10);
        double[] steps = {.38, .55, .74, .92, 1.1, 1.26};
        return Arrays.stream(steps).mapToInt(step -> times(middle, step * by)).toArray();
    }

    static int[] sampled(String picture) throws Exception {
        List<Integer> all = opaque(ASSETS.resolve("textures/item/" + picture + ".png"));
        double[] at = {.03, .2, .42, .62, .82, .97};
        return Arrays.stream(at).mapToInt(part -> all.get((int) (part * (all.size() - 1)))).toArray();
    }

    static List<Integer> opaque(Path file) throws Exception {
        BufferedImage from = ImageIO.read(file.toFile());
        List<Integer> all = new ArrayList<>();
        for (int y = 0; y < Math.min(from.getHeight(), from.getWidth()); y++) {
            for (int x = 0; x < from.getWidth(); x++) {
                if (from.getRGB(x, y) >>> 24 > 200) {
                    all.add(from.getRGB(x, y));
                }
            }
        }
        all.sort(Comparator.comparingDouble(Bows::light));
        return all;
    }

    static BufferedImage draw(Ink ink, boolean mirrored) {
        return draw(ink, mirrored, SIZE);
    }

    static BufferedImage draw(Ink ink, boolean mirrored, int size) {
        int end = size - 1;
        BufferedImage to = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int from = mirrored ? end - x : x;
                int colour = ink.at(from + end - y, end - y - from);
                if (colour != 0) {
                    to.setRGB(x, y, colour);
                }
            }
        }
        return to;
    }

    static boolean grain(int l, int d) {
        return Math.floorMod(l * 7 + d * 3, 11) == 0;
    }


    static final int LONG = 48;
    static final double[] REACH = {29, 28, 26.5, 25, 24};
    static final double[] LONG_REACH = {39, 38, 36.5, 34.5, 40};
    static final double[] BEND = {9.5, 11.5, 13.5, 15.5, 3};
    static final double[] NOCK = {0, -6, -11, -15, 0};
    static final double BELLY = 9.5;

    static double stave(double u, int state, boolean recurved) {
        double a = Math.abs(u);
        if (!recurved) {
            return BELLY - BEND[state] * u * u;
        }
        return a < .8 ? BELLY - BEND[state] * u * u / .64 : BELLY - BEND[state] + (a - .8) * (state == 4 ? 42 : 30 - state * 4);
    }

    record Stave(int state, boolean recurved) {
        int size() {
            return recurved ? SIZE : LONG;
        }

        int middle() {
            return size() - 1;
        }

        double reach() {
            return (recurved ? REACH : LONG_REACH)[state];
        }

        BufferedImage draw(Ink ink) {
            return Bows.draw(ink, false, size());
        }

        double u(int l) {
            return (l - middle()) / reach();
        }

        double off(int l, int d) {
            return d - stave(u(l), state, recurved);
        }

        double thick(int l) {
            return (recurved ? 2.0 : 1.8) - Math.abs(u(l)) * .5;
        }

        boolean on(int l, int d) {
            return Math.abs(u(l)) <= 1 && Math.abs(off(l, d)) <= thick(l);
        }

        Ink limbs(int[] back, int[] belly) {
            return (l, d) -> {
                if (!on(l, d)) {
                    return 0;
                }
                double o = off(l, d);
                int less = grain(l, d) ? 1 : 0;
                return o > .3 ? back[(o > 1 ? 5 : 4) - less] : belly[Math.max(0, (o > -.7 ? 3 : 1) - less)];
            };
        }

        Ink tips(int[] tone) {
            return (l, d) -> on(l, d) && Math.abs(u(l)) > .89 ? tone[off(l, d) > .3 ? 5 : off(l, d) > -.6 ? 3 : 1] : 0;
        }

        Ink wrap(int[] tone) {
            return (l, d) -> !on(l, d) || Math.abs(l - middle()) > 4 ? 0
                    : tone[Math.max(0, (off(l, d) > .5 ? 4 : off(l, d) > -.5 ? 3 : 1) - (Math.floorMod(l + d * 2, 6) < 2 ? 1 : 0))];
        }

        Ink backing(int[] tone) {
            return (l, d) -> on(l, d) && off(l, d) > .3 && Math.abs(u(l)) < .9 ? tone[off(l, d) > 1 ? 5 : 4 - (Math.floorMod(l / 2, 3) == 0 ? 1 : 0)] : 0;
        }

        Ink inside(int[] tone) {
            return (l, d) -> on(l, d) && off(l, d) <= .3 && Math.abs(u(l)) < .9 ? tone[off(l, d) > -.7 ? 3 : 1] : 0;
        }

        Ink cord(int[] tone) {
            double edge = recurved ? .82 : 1;
            double reach = reach() * edge;
            double tip = stave(edge, state, recurved) - .5;
            return (l, d) -> {
                double far = Math.abs(l - middle()) / reach;
                double at = state == 0 ? tip : NOCK[state] + (tip - NOCK[state]) * far;
                return far > 1 || Math.abs(d - at) > .75 || on(l, d) ? 0 : tone[Math.floorMod(l / 2, 4) == 0 ? 2 : 4];
            };
        }

        Ink arrow() {
            return (l, d) -> {
                double along = d - NOCK[state];
                int side = Math.abs(l - middle());
                if (along < 0 || along > 29) {
                    return 0;
                }
                if (along > 24) {
                    return side <= (along < 27 ? 2 : 1) ? IRON[l > middle() ? 5 : l == middle() ? 4 : 2] : 0;
                }
                if (along >= 1 && along < 7 && side <= 2) {
                    return side == 2 ? BONE[l > middle() ? 4 : 2] : SHAFT[3];
                }
                return side <= 1 ? SHAFT[l > middle() ? 4 : l == middle() ? 3 : 1] : 0;
            };
        }
    }


    static final int NOSE = 44;
    static final int WIDE = 17;
    static final double[] CURVE = {.032, .035, .039, .043, .043};
    static final double[] DRAWN = {0, 31, 29, 26, 26};

    static Ink stock(int[] tone) {
        return (l, d) -> {
            int q = Math.abs(d);
            double half = l < 13 ? 3 : l < 17 ? 2.2 : 1.6;
            if (l < 3 || l > NOSE + 2 || q > half) {
                return 0;
            }
            if (l >= 25 && l <= 27 && q <= 1) {
                return BONE[d > 0 ? 5 : 3];
            }
            return tone[Math.max(0, (d >= half - 1 ? 4 : d <= 1 - half ? 1 : 3) - (grain(l, d) ? 1 : 0))];
        };
    }

    static Ink prod(int[] belly, int[] back, int state, double thick) {
        return (l, d) -> {
            int q = Math.abs(d);
            double o = l - (NOSE - q * q * CURVE[state]);
            return q > WIDE || Math.abs(o) > thick - q * .03 ? 0 : o > .4 ? back[o > 1 ? 5 : 4] : belly[o > -.8 ? 3 : 1];
        };
    }

    static Ink prodCord(int state, int[] tone) {
        double tip = NOSE - WIDE * WIDE * CURVE[state];
        return (l, d) -> {
            int q = Math.abs(d);
            double at = state == 0 ? tip : DRAWN[state] + (tip - DRAWN[state]) * q / WIDE;
            return q >= WIDE || Math.abs(l - at) > .75 ? 0 : tone[Math.floorMod(q / 2, 3) == 0 ? 2 : 4];
        };
    }

    static Ink lashing(int[] tone) {
        return (l, d) -> Math.abs(l - NOSE) <= 2 && Math.abs(d) <= 2 ? tone[Math.floorMod(l + d, 4) < 2 ? 1 : 4] : 0;
    }

    static Ink trigger(int[] tone) {
        return (l, d) -> d < -1 && d >= -6 && Math.abs(l - (22 + d + 2)) <= 2 ? tone[l > 22 + d + 2 ? 4 : 2] : 0;
    }

    static Ink lever(int[] tone) {
        return (l, d) -> (d == -4 || d == -5) && l >= 9 && l <= 25 || d < -1 && d > -4 && Math.abs(l - 25) <= 1 ? tone[d == -4 ? 4 : d == -5 ? 2 : 3] : 0;
    }

    static Ink stirrup(int[] tone) {
        return (l, d) -> {
            double far = Math.hypot(d, l - NOSE - 6);
            return l < NOSE + 2 || far > 4.8 || far < 2.8 ? 0 : tone[d > 1 ? 5 : d > -2 ? 4 : 2];
        };
    }

    static Ink bolt() {
        return (l, d) -> {
            int q = Math.abs(d);
            if (l < 27 || l > NOSE + 7) {
                return 0;
            }
            if (l > NOSE + 2) {
                return q <= (l < NOSE + 5 ? 2 : 1) ? IRON[d > 0 ? 5 : d == 0 ? 4 : 2] : 0;
            }
            return l < 32 && q == 2 ? BONE[d > 0 ? 4 : 2] : q <= 1 ? SHAFT[d > 0 ? 4 : d == 0 ? 3 : 1] : 0;
        };
    }


    static BufferedImage centred(BufferedImage from, int size) {
        int left = SIZE;
        int top = SIZE;
        int right = -1;
        int bottom = -1;
        for (int y = 0; y < from.getHeight(); y++) {
            for (int x = 0; x < from.getWidth(); x++) {
                if (from.getRGB(x, y) >>> 24 != 0) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        BufferedImage to = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        int dx = (size - (right - left + 1)) / 2 - left;
        int dy = (size - (bottom - top + 1)) / 2 - top;
        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                if (x + dx >= 0 && x + dx < size && y + dy >= 0 && y + dy < size) {
                    to.setRGB(x + dx, y + dy, from.getRGB(x, y));
                }
            }
        }
        return to;
    }

    static BufferedImage grid(int[] tone, String... rows) {
        BufferedImage to = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                char c = rows[y].charAt(x);
                if (c >= '0' && c <= '5') {
                    to.setRGB(x, y, tone[c - '0']);
                }
            }
        }
        return to;
    }

    static void icon(String item, BufferedImage picture) throws Exception {
        ImageIO.write(picture, "png", ASSETS.resolve("textures/item/" + item + ".png").toFile());
    }


    static final String PART = "item/part/bow/";
    static int layers;

    static String layer(String name, BufferedImage picture, String base) throws Exception {
        File file = ASSETS.resolve("textures/" + PART + name + ".png").toFile();
        file.getParentFile().mkdirs();
        ImageIO.write(picture, "png", file);
        write("models/" + PART + name + ".json", "{ \"parent\": \"epos:item/part/" + base + "\", \"textures\": { \"layer0\": \"epos:" + PART + name + "\" } }");
        layers++;
        return "{ \"type\": \"minecraft:model\", \"model\": \"epos:" + PART + name + "\" }";
    }

    static void write(String to, String text) throws Exception {
        Path file = ASSETS.resolve(to);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text + "\n", StandardCharsets.UTF_8);
    }

    static String select(String slot, Map<String, String> cases) {
        List<String> all = new ArrayList<>();
        cases.forEach((key, model) -> all.add("{ \"when\": \"" + key + "\", \"model\": " + model + " }"));
        return "{ \"type\": \"minecraft:select\", \"property\": \"epos:part\", \"slot\": \"" + slot + "\", \"cases\": [ " + String.join(", ", all)
                + " ], \"fallback\": { \"type\": \"minecraft:empty\" } }";
    }

    static String stack(List<String> models) {
        return "{ \"type\": \"minecraft:composite\", \"models\": [ " + String.join(", ", models) + " ] }";
    }

    static String states(List<String> models, double... from) {
        List<String> entries = new ArrayList<>();
        for (int i = 1; i < models.size(); i++) {
            entries.add("{ \"threshold\": " + from[i - 1] + ", \"model\": " + models.get(i) + " }");
        }
        return "{ \"type\": \"minecraft:range_dispatch\", \"property\": \"epos:draw\", \"entries\": [ " + String.join(", ", entries)
                + " ], \"fallback\": " + models.getFirst() + " }";
    }

    static Map<String, String> wraps() throws Exception {
        Map<String, String> found = new LinkedHashMap<>();
        for (String root : new String[] {"src/main/resources", "src/generated/resources"}) {
            File[] files = Path.of(root, "data/epos/smithing/modules").toFile().listFiles();
            Arrays.sort(files);
            for (File file : files) {
                String json = Files.readString(file.toPath());
                if (json.contains("\"slot\": \"wrap\"")) {
                    found.put(text(json, "key"), text(json, "item"));
                }
            }
        }
        return found;
    }

    static String text(String json, String field) {
        Matcher found = Pattern.compile("\"" + field + "\": \"([^\"]+)\"").matcher(json);
        return found.find() ? found.group(1) : "";
    }

    static String bow(boolean recurved, Map<String, int[][]> limbs) throws Exception {
        String shape = recurved ? "_bent" : "";
        String base = recurved ? "bow_base" : "longbow_base";
        List<String> states = new ArrayList<>();
        for (int state = 0; state < 5; state++) {
            Stave stave = new Stave(state, recurved);
            String end = shape + "_" + state;
            List<String> models = new ArrayList<>();
            Map<String, String> cord = new LinkedHashMap<>();
            for (var one : state == 4 ? Map.<String, int[]>of().entrySet() : CORDS.entrySet()) {
                cord.put(one.getKey(), layer(one.getKey() + end, stave.draw(stave.cord(one.getValue())), base));
            }
            if (state < 4) {
                models.add(select("string", cord));
            }
            Map<String, String> wood = new LinkedHashMap<>();
            for (var one : limbs.entrySet()) {
                wood.put(one.getKey(), layer(one.getKey() + "_" + state, stave.draw(stave.limbs(one.getValue()[0], one.getValue()[1])), base));
            }
            models.add(select("head", wood));
            Map<String, String> backings = new LinkedHashMap<>();
            for (var one : BACKINGS.entrySet()) {
                backings.put(one.getKey(), layer(one.getKey() + end, stave.draw(one.getKey().equals("backed_horn") ? stave.inside(one.getValue()) : stave.backing(one.getValue())), base));
            }
            models.add(select("backing", backings));
            Map<String, String> tips = new LinkedHashMap<>();
            for (var one : tipKinds().entrySet()) {
                tips.put(one.getKey(), layer(one.getKey() + end, stave.draw(stave.tips(one.getValue())), base));
            }
            models.add(select("tips", tips));
            Map<String, String> wraps = new LinkedHashMap<>();
            for (var wrap : wraps().entrySet()) {
                int[] tone = wrap.getKey().equals("leather") ? LEATHER : wrap.getKey().equals("string") ? CORD : sampled("part/grip/" + wrap.getKey());
                wraps.put(wrap.getKey(), layer("wrap_" + wrap.getKey() + shape, stave.draw(new Stave(0, recurved).wrap(tone)), base));
            }
            models.add(select("wrap", wraps));
            if (state > 0 && state < 4) {
                models.add(layer("arrow" + shape + "_" + state, stave.draw(stave.arrow()), base));
            }
            states.add(stack(models));
        }
        String straight = states.removeLast();
        String loose = "{ \"type\": \"minecraft:range_dispatch\", \"property\": \"epos:draw\", \"entries\": [ { \"threshold\": 0.5, \"model\": " + states.getFirst() + " } ], \"fallback\": " + straight + " }";
        return "{ \"type\": \"minecraft:select\", \"property\": \"epos:part\", \"slot\": \"string\", \"cases\": [ { \"when\": \"\", \"model\": " + loose + " } ], \"fallback\": "
                + states(states, 0, .65, .9) + " }";
    }

    static String crossbow() throws Exception {
        List<String> states = new ArrayList<>();
        for (int state = 0; state < 5; state++) {
            int bend = Math.min(state, 3);
            List<String> models = new ArrayList<>();
            Map<String, String> stocks = new LinkedHashMap<>();
            Map<String, String> triggers = new LinkedHashMap<>();
            Map<String, String> stirrups = new LinkedHashMap<>();
            Map<String, String> prods = new LinkedHashMap<>();
            for (String wood : WOODS) {
                stocks.put("stock_" + wood, layer("stock_" + wood, draw(stock(planks(wood, 1)), true), "crossbow_base"));
            }
            prods.put("crossbow_wood", layer("crossbow_wood_" + bend, draw(prod(planks("hornbeam", 1), planks("hornbeam", 1), bend, 1.7), true), "crossbow_base"));
            prods.put("crossbow_horn", layer("crossbow_horn_" + bend, draw(prod(HORN, SINEW, bend, 2.2), true), "crossbow_base"));
            for (String metal : METALS) {
                int[] tone = sampled("part/large/" + metal + "_guard");
                prods.put("crossbow_" + metal, layer("crossbow_" + metal + "_" + bend, draw(prod(tone, tone, bend, 1.7), true), "crossbow_base"));
                triggers.put("trigger_hook_" + metal, layer("trigger_hook_" + metal, draw(trigger(tone), true), "crossbow_base"));
                triggers.put("trigger_lever_" + metal, layer("trigger_lever_" + metal, draw(lever(tone), true), "crossbow_base"));
                stirrups.put("stirrup_" + metal, layer("stirrup_" + metal, draw(stirrup(tone), true), "crossbow_base"));
            }
            models.add(select("stirrup", stirrups));
            models.add(select("trigger", triggers));
            models.add(select("handle", stocks));
            Map<String, String> cords = new LinkedHashMap<>();
            for (var one : CORDS.entrySet()) {
                cords.put(one.getKey(), layer(one.getKey() + "_cross_" + bend, draw(prodCord(bend, one.getValue()), true), "crossbow_base"));
            }
            models.add(select("string", cords));
            models.add(select("head", prods));
            models.add(select("binding", Map.of("lashing", layer("lashing_cross", draw(lashing(TWINE), true), "crossbow_base"))));
            if (state == 4) {
                models.add(layer("bolt", draw(bolt(), true), "crossbow_base"));
            }
            states.add(stack(models));
        }
        return states(states, 0, .58, .95, 2);
    }

    static String display(String right, String left, String firstRight, String firstLeft) {
        return "{ \"parent\": \"minecraft:item/generated\",\n  \"display\": {\n    \"thirdperson_righthand\": " + right + ",\n    \"thirdperson_lefthand\": " + left
                + ",\n    \"firstperson_righthand\": " + firstRight + ",\n    \"firstperson_lefthand\": " + firstLeft
                + ",\n    \"fixed\": { \"rotation\": [0, 180, 0], \"scale\": [1.25, 1.25, 1.25] },\n    \"ground\": { \"translation\": [0, 2, 0], \"scale\": [0.65, 0.65, 0.65] } } }";
    }

    static String pose(String turn, String move, double size) {
        return "{ \"rotation\": [" + turn + "], \"translation\": [" + move + "], \"scale\": [" + size + ", " + size + ", " + size + "] }";
    }

    public static void main(String[] args) throws Exception {
        Map<String, int[][]> plain = new LinkedHashMap<>();
        for (String wood : WOODS) {
            plain.put("bow_" + wood, new int[][] {planks(wood, 1), planks(wood, .82)});
            icon(wood + "_bow_limbs", new Stave(4, false).draw(new Stave(4, false).limbs(planks(wood, 1), planks(wood, .82))));
            icon(wood + "_crossbow_stock", draw(stock(planks(wood, 1)), true));
        }
        Map<String, int[][]> bent = new LinkedHashMap<>();
        bent.put("bow_recurved", new int[][] {planks("maple", 1), HORN});
        icon("recurved_bow_limbs", new Stave(4, true).draw(new Stave(4, true).limbs(planks("maple", 1), HORN)));
        icon("wooden_crossbow_prod", centred(draw(prod(planks("hornbeam", 1), planks("hornbeam", 1), 0, 1.7), true), SIZE));
        icon("horn_crossbow_prod", centred(draw(prod(HORN, SINEW, 0, 2.2), true), SIZE));
        for (String metal : METALS) {
            int[] tone = sampled("part/large/" + metal + "_guard");
            icon(metal + "_crossbow_prod", centred(draw(prod(tone, tone, 0, 1.7), true), SIZE));
            icon(metal + "_crossbow_trigger", centred(draw(trigger(tone), true), 16));
            icon(metal + "_crossbow_lever", centred(draw(lever(tone), true), 16));
            icon(metal + "_crossbow_stirrup", centred(draw(stirrup(tone), true), 16));
        }
        for (var one : Map.of("bowstring", CORD, "fibre_bowstring", FIBRE, "sinew_bowstring", SINEW, "rawhide_bowstring", HIDE).entrySet()) {
        icon(one.getKey(), grid(one.getValue(),
                "................", "......3445......", "....34....43....", "...3..3443..4...", "..3..3....4..4..", "..4.3......4.3..", "..4.4......3.4..",
                "..3.4......4.4..", "..4.3......4.3..", "..4..4....3..4..", "...4..4433..3...", "....43....44....", "......4433.4....", "...........34...", "............4...", "................"));
        }
        for (var one : Map.of("rawhide_backing", HIDE, "horn_backing", HORN).entrySet()) {
            icon(one.getKey(), grid(one.getValue(),
                    "................", "............455.", "...........4445.", "..........34454.", ".........34454..", "........34454...", ".......33454....", "......33454.....",
                    ".....33454......", "....23454.......", "...23454........", "..23454.........", ".23454..........", ".2344...........", ".123............", "................"));
        }
        icon("sinew", grid(SINEW,
                "................", "............45..", "...........34.5.", "..........34.4..", ".........34.45..", "........34.34...", ".......34.345...", "......34.34.5...",
                ".....34.34.4....", "....34.34.4.....", "...34.34.45.....", "..34.34.4.......", "..3.34.4........", ".3.23.4.........", "..23.3..........", "................"));
        icon("horn", grid(HORN,
                "................", "............55..", "............54..", "...........544..", "...........543..", "..........5443..", ".........5443...", "........54432...",
                "......554432....", "...55544432.....", "..5444443321....", ".54444433211....", ".5443333211.....", ".433222211......", "..2211111.......", "................"));
        for (var tip : tipKinds().entrySet()) {
            String kind = tip.getKey().substring(5);
            icon(kind + (kind.equals("horn") || kind.equals("bone") ? "_tips" : "_bow_tips"), grid(tip.getValue(),
                    "................", "................", "...........55...", "..........54....", ".........543....", "........543.....", "........43......", "................",
                    "......55........", ".....54.........", "....543.........", "...543..........", "...43...........", "................", "................", "................"));
        }
        write("models/item/part/bow_base.json", display(pose("-80, 260, -40", "-1, -2, 2.5", 1.15), pose("-80, -280, 40", "-1, -2, 2.5", 1.15),
                pose("0, -90, 25", "1.13, 3.2, 1.13", .8), pose("0, 90, -25", "1.13, 3.2, 1.13", .8)));
        double longer = 1.0 * LONG / SIZE;
        write("models/item/part/longbow_base.json", display(pose("-80, 260, -40", "-1, -2, 2.5", 1.15 * longer), pose("-80, -280, 40", "-1, -2, 2.5", 1.15 * longer),
                pose("0, -90, 25", "1.13, 3.2, 1.13", .8 * longer), pose("0, 90, -25", "1.13, 3.2, 1.13", .8 * longer)));
        write("models/item/part/crossbow_base.json", display(pose("-90, 0, -60", "2, 0.1, -3", 1.1), pose("-90, 0, 30", "2, 0.1, -3", 1.1),
                pose("-90, 0, -55", "1.13, 3.2, 1.13", .8), pose("-90, 0, 35", "1.13, 3.2, 1.13", .8)));
        write("items/bow.json", "{ \"model\": { \"type\": \"minecraft:select\", \"property\": \"epos:part\", \"slot\": \"head\", \"cases\": [ { \"when\": \"bow_recurved\", \"model\": "
                + bow(true, bent) + " } ], \"fallback\": " + bow(false, plain) + " } }");
        write("items/crossbow.json", "{ \"model\": " + crossbow() + " }");
        System.out.println("layers written: " + layers);
    }
}
