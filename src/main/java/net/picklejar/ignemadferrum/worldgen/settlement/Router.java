package net.picklejar.ignemadferrum.worldgen.settlement;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

final class Router {
    private static final double NOISE_SCALE = 56.0;
    private static final double GRADE_COST = 60.0;
    private static final double WATER_COST = 14.0;
    private static final int MAX_NODES = 24_000;
    private static final double SWAY = 0.45;
    private static final int SMOOTH = 7;
    private static final int SAMPLE = 4;
    private static final int STRAIGHTENING = 2;
    private static final int PIER = 4;
    private static final int CURVE = 10;
    private static final int MAX_FILL = 3;
    private static final int CLIMB = 6;
    private static final int LOOKS = 32;
    private static final double GORGE_DEPTH = 5.0;
    private static final double RIM = 4.0;
    private static final double SWAY_CLIMB = 1.3;

    interface Land {
        int top(int x, int z);

        boolean wet(int x, int z);
    }

    record Point(int x, int y, int z) {
        Point at(int height) {
            return new Point(x, height, z);
        }
    }

    private record Node(long key, double estimate) {
    }

    private Router() {
    }

    static List<Point> route(Land land, long seed, int fromX, int fromZ, int toX, int toZ, int step, double winding,
                             int maxBridge, int deckY) {
        List<double[]> corners = search(land, seed, fromX, fromZ, toX, toZ, step, winding, maxBridge, deckY);
        if (corners == null) {
            return null;
        }
        List<int[]> columns = columns(soften(soften(sway(land, corners, seed, step * SWAY * winding, maxBridge, deckY))));
        List<Point> points = profile(land, columns, maxBridge, deckY);
        for (int pass = 0; pass < STRAIGHTENING; pass++) {
            List<int[]> straight = straighten(land, points, maxBridge);
            if (straight == null) {
                break;
            }
            points = profile(land, straight, maxBridge, deckY);
        }
        int wet = 0;
        for (int i = 0; i < points.size(); i += SAMPLE) {
            wet = land.wet(points.get(i).x(), points.get(i).z()) ? wet + SAMPLE : 0;
            if (wet > maxBridge) {
                return null;
            }
        }
        return points;
    }

    static double margin(double distance) {
        return distance * 0.35 + 32.0;
    }

    private static List<double[]> search(Land land, long seed, int fromX, int fromZ, int toX, int toZ, int step,
                                         double winding, int maxBridge, int deckY) {
        Grid grid = new Grid(land, seed, fromX, fromZ, step, winding, deckY);
        List<double[]> best = null;
        double least = Double.MAX_VALUE;
        for (int look = 0; look < LOOKS; look++) {
            Walk walk = walk(grid, toX, toZ, maxBridge);
            if (walk == null) {
                break;
            }
            double cost = walk.cost();
            boolean surprised = false;
            for (int i = 1; i < walk.nodes().length; i++) {
                long a = walk.nodes()[i - 1];
                long b = walk.nodes()[i];
                if (grid.climbs.containsKey(edge(a, b))) {
                    continue;
                }
                double real = climb(land, grid.x(a), grid.z(a), grid.x(b), grid.z(b), maxBridge, deckY);
                double guess = grid.guess(a, b);
                grid.climbs.put(edge(a, b), real);
                cost += real - guess;
                surprised |= real > guess + step;
            }
            if (cost < least) {
                least = cost;
                best = walk.line(grid, toX, toZ);
            }
            if (!surprised) {
                break;
            }
        }
        return best;
    }

    private record Walk(long[] nodes, double cost) {
        List<double[]> line(Grid grid, int toX, int toZ) {
            List<double[]> line = new ArrayList<>();
            for (long node : nodes) {
                line.add(new double[]{grid.x(node), grid.z(node)});
            }
            line.add(new double[]{toX, toZ});
            return line;
        }
    }

    private static long edge(long a, long b) {
        return (a >> 32 & 0xFFFFL) << 48 | (a & 0xFFFFL) << 32 | (b >> 32 & 0xFFFFL) << 16 | b & 0xFFFFL;
    }

    private static final class Grid {
        private final Land land;
        private final long seed;
        private final int fromX;
        private final int fromZ;
        private final int step;
        private final double winding;
        private final int deckY;
        private final Long2DoubleOpenHashMap levels = new Long2DoubleOpenHashMap();
        private final Long2DoubleOpenHashMap rates = new Long2DoubleOpenHashMap();
        private final Long2DoubleOpenHashMap climbs = new Long2DoubleOpenHashMap();

        private Grid(Land land, long seed, int fromX, int fromZ, int step, double winding, int deckY) {
            this.land = land;
            this.seed = seed;
            this.fromX = fromX;
            this.fromZ = fromZ;
            this.step = step;
            this.winding = winding;
            this.deckY = deckY;
            levels.defaultReturnValue(Double.NaN);
            rates.defaultReturnValue(Double.NaN);
            climbs.defaultReturnValue(Double.NaN);
        }

        private int x(long node) {
            return fromX + (int) (node >> 32) * step;
        }

        private int z(long node) {
            return fromZ + (int) node * step;
        }

        private double level(long node) {
            double level = levels.get(node);
            if (Double.isNaN(level)) {
                level = Router.level(land, x(node), z(node), deckY);
                levels.put(node, level);
            }
            return level;
        }

        private double rate(long node) {
            double rate = rates.get(node);
            if (Double.isNaN(rate)) {
                rate = 1.0 + winding * (1.0 + GradientNoise.sample(seed, x(node) / NOISE_SCALE, z(node) / NOISE_SCALE))
                        + (land.wet(x(node), z(node)) ? WATER_COST : 0.0);
                rates.put(node, rate);
            }
            return rate;
        }

        private double guess(long a, long b) {
            int spanI = (int) (b >> 32) - (int) (a >> 32);
            int spanJ = (int) b - (int) a;
            double length = Math.hypot(spanI, spanJ) * step;
            int leap = Math.max(Math.abs(spanI), Math.abs(spanJ));
            double rise = level(b) - level(a);
            return GRADE_COST * rise * rise / length + WATER_COST * length * (leap - 1) / leap;
        }

        private double climb(long a, long b) {
            double known = climbs.isEmpty() ? Double.NaN : climbs.get(edge(a, b));
            return Double.isNaN(known) ? guess(a, b) : known;
        }
    }

    private static Walk walk(Grid grid, int toX, int toZ, int maxBridge) {
        int fromX = grid.fromX;
        int fromZ = grid.fromZ;
        int step = grid.step;
        double winding = grid.winding;
        double margin = margin(Math.hypot(toX - fromX, toZ - fromZ));
        double minX = Math.min(fromX, toX) - margin;
        double maxX = Math.max(fromX, toX) + margin;
        double minZ = Math.min(fromZ, toZ) - margin;
        double maxZ = Math.max(fromZ, toZ) + margin;
        Long2DoubleOpenHashMap costs = new Long2DoubleOpenHashMap();
        costs.defaultReturnValue(Double.MAX_VALUE);
        Long2LongOpenHashMap parents = new Long2LongOpenHashMap();
        LongOpenHashSet closed = new LongOpenHashSet();
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> a.estimate() != b.estimate()
                ? Double.compare(a.estimate(), b.estimate()) : Long.compare(a.key(), b.key()));
        long start = key(0, 0);
        costs.put(start, 0.0);
        open.add(new Node(start, 0.0));
        while (!open.isEmpty() && closed.size() < MAX_NODES) {
            long current = open.poll().key();
            if (!closed.add(current)) {
                continue;
            }
            int i = (int) (current >> 32);
            int j = (int) current;
            int x = fromX + i * step;
            int z = fromZ + j * step;
            if (Math.hypot(toX - x, toZ - z) <= step) {
                LongArrayList nodes = new LongArrayList();
                for (long at = current; at != start; at = parents.get(at)) {
                    nodes.add(at);
                }
                nodes.add(start);
                LongArrays.reverse(nodes.elements(), 0, nodes.size());
                return new Walk(nodes.toLongArray(), costs.get(current));
            }
            for (int di = -1; di <= 1; di++) {
                for (int dj = -1; dj <= 1; dj++) {
                    long next = key(i + di, j + dj);
                    int nx = x + di * step;
                    int nz = z + dj * step;
                    if (closed.contains(next) || nx < minX || nx > maxX || nz < minZ || nz > maxZ) {
                        continue;
                    }
                    double length = Math.hypot(di, dj) * step;
                    double cost = costs.get(current) + length * grid.rate(next) + grid.climb(current, next);
                    if (cost < costs.get(next)) {
                        costs.put(next, cost);
                        parents.put(next, current);
                        open.add(new Node(next, cost + Math.hypot(toX - nx, toZ - nz) * (1.0 + winding)));
                    }
                    if (grid.level(next) > grid.level(current) - GORGE_DEPTH) {
                        continue;
                    }
                    for (int leap = 2; (leap - 1) * length <= maxBridge; leap++) {
                        int farX = x + di * step * leap;
                        int farZ = z + dj * step * leap;
                        if (farX < minX || farX > maxX || farZ < minZ || farZ > maxZ) {
                            break;
                        }
                        long far = key(i + di * leap, j + dj * leap);
                        if (grid.land.wet(farX, farZ) || Math.abs(grid.level(far) - grid.level(current)) > RIM) {
                            continue;
                        }
                        double over = costs.get(current) + length * leap * (1.0 + winding)
                                + grid.climb(current, far);
                        if (!closed.contains(far) && over < costs.get(far)) {
                            costs.put(far, over);
                            parents.put(far, current);
                            open.add(new Node(far, over + Math.hypot(toX - farX, toZ - farZ) * (1.0 + winding)));
                        }
                        break;
                    }
                }
            }
        }
        return null;
    }

    private static double climb(Land land, double fromX, double fromZ, double toX, double toZ, int maxBridge, int deckY) {
        double length = Math.hypot(toX - fromX, toZ - fromZ);
        if (length == 0.0) {
            return 0.0;
        }
        int parts = Math.max(1, (int) Math.round(length / CLIMB));
        double spacing = length / parts;
        double[] levels = new double[parts + 1];
        for (int part = 0; part <= parts; part++) {
            double t = part / (double) parts;
            levels[part] = level(land, (int) Math.round(fromX + (toX - fromX) * t), (int) Math.round(fromZ + (toZ - fromZ) * t), deckY);
        }
        double cost = lift(levels, spacing, maxBridge) * spacing * WATER_COST;
        for (int part = 1; part <= parts; part++) {
            double rise = levels[part] - levels[part - 1];
            cost += GRADE_COST * rise * rise / spacing;
        }
        return cost;
    }

    private static int lift(double[] levels, double spacing, int maxBridge) {
        int brink = Math.max(1, (int) Math.round(CLIMB / spacing));
        int lifted = 0;
        for (int from = 0; from < levels.length; from++) {
            if (levels[from] - lowest(levels, from + 1, from + brink) < GORGE_DEPTH) {
                continue;
            }
            int to = from + 2;
            while (to < levels.length && levels[to] < levels[from] - RIM) {
                to++;
            }
            while (to + 1 < levels.length && levels[to + 1] > levels[to] && levels[to + 1] <= levels[from] + RIM) {
                to++;
            }
            if (to >= levels.length || (to - from) * spacing > maxBridge || levels[to] > levels[from] + RIM
                    || levels[to] - lowest(levels, to - brink, to - 1) < GORGE_DEPTH) {
                continue;
            }
            for (int at = from + 1; at < to; at++) {
                levels[at] = levels[from] + (levels[to] - levels[from]) * (at - from) / (to - from);
            }
            lifted += to - from - 1;
            from = to - 1;
        }
        return lifted;
    }

    private static double lowest(double[] levels, int from, int to) {
        double lowest = Double.MAX_VALUE;
        for (int at = Math.max(0, from); at <= Math.min(levels.length - 1, to); at++) {
            lowest = Math.min(lowest, levels[at]);
        }
        return lowest;
    }

    static boolean spans(Land land, Point point) {
        return land.wet(point.x(), point.z()) || point.y() - land.top(point.x(), point.z()) > MAX_FILL;
    }

    private static List<int[]> straighten(Land land, List<Point> points, int maxBridge) {
        List<int[]> runs = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            if (!spans(land, points.get(i))) {
                continue;
            }
            if (!runs.isEmpty() && i - runs.getLast()[1] <= PIER * 2) {
                runs.getLast()[1] = i;
            } else {
                runs.add(new int[]{i, i});
            }
        }
        if (runs.isEmpty()) {
            return null;
        }
        List<double[]> line = new ArrayList<>();
        int done = 0;
        for (int run = 0; run < runs.size(); run++) {
            int first = Math.max(done, runs.get(run)[0] - PIER);
            int room = run + 1 < runs.size() ? runs.get(run + 1)[0] - PIER : points.size() - 1;
            int last = Math.min(Math.max(first, room), runs.get(run)[1] + PIER);
            double[][] deck = deck(land, points.get(first), points.get(last), maxBridge);
            int before = first;
            int after = last;
            if (deck != null) {
                before = first - approach(points.get(first), deck[0]);
                after = last + approach(points.get(last), deck[1]);
            }
            if (deck == null || before < done || after > room
                    || !dry(land, bend(points.get(before), deck[0], deck[1]))
                    || !dry(land, bend(points.get(after), deck[1], deck[0]))) {
                deck = new double[][]{{points.get(first).x(), points.get(first).z()}, {points.get(last).x(), points.get(last).z()}};
                before = first;
                after = last;
            }
            for (int i = done; i < before; i++) {
                line.add(new double[]{points.get(i).x(), points.get(i).z()});
            }
            line.addAll(bend(points.get(before), deck[0], deck[1]));
            line.addAll(bend(points.get(after), deck[1], deck[0]).reversed());
            done = after + 1;
        }
        for (int i = done; i < points.size(); i++) {
            line.add(new double[]{points.get(i).x(), points.get(i).z()});
        }
        return columns(line);
    }

    private static int approach(Point from, double[] deck) {
        return PIER + (int) Math.ceil(Math.hypot(from.x() - deck[0], from.z() - deck[1]) * 1.5);
    }

    private static double[][] deck(Land land, Point from, Point to, int maxBridge) {
        boolean alongX = Math.abs(to.x() - from.x()) >= Math.abs(to.z() - from.z());
        int way = Integer.signum(alongX ? to.x() - from.x() : to.z() - from.z());
        if (way == 0) {
            return null;
        }
        int x = Math.floorDiv(from.x() + to.x(), 2);
        int z = Math.floorDiv(from.z() + to.z(), 2);
        int back = shore(land, x, z, alongX ? -way : 0, alongX ? 0 : -way, from.y(), maxBridge);
        int ahead = shore(land, x, z, alongX ? way : 0, alongX ? 0 : way, to.y(), maxBridge);
        if (back < 0 || ahead < 0 || back + ahead > maxBridge + PIER * 2) {
            return null;
        }
        return alongX ? new double[][]{{x - way * back, z}, {x + way * ahead, z}}
                : new double[][]{{x, z - way * back}, {x, z + way * ahead}};
    }

    private static int shore(Land land, int x, int z, int stepX, int stepZ, int level, int most) {
        int firm = 0;
        for (int away = 0; away <= most + PIER; away++) {
            firm = spans(land, new Point(x + stepX * away, level, z + stepZ * away)) ? 0 : firm + 1;
            if (firm > PIER) {
                return away;
            }
        }
        return -1;
    }

    private static List<double[]> bend(Point from, double[] deck, double[] beyond) {
        double length = Math.hypot(deck[0] - beyond[0], deck[1] - beyond[1]);
        double pull = length == 0.0 ? 0.0 : Math.hypot(from.x() - deck[0], from.z() - deck[1]) * 0.5 / length;
        double midX = deck[0] + (deck[0] - beyond[0]) * pull;
        double midZ = deck[1] + (deck[1] - beyond[1]) * pull;
        List<double[]> curve = new ArrayList<>();
        for (int i = 0; i <= CURVE; i++) {
            double t = i / (double) CURVE;
            double a = (1.0 - t) * (1.0 - t);
            double b = 2.0 * t * (1.0 - t);
            curve.add(new double[]{a * from.x() + b * midX + t * t * deck[0], a * from.z() + b * midZ + t * t * deck[1]});
        }
        return curve;
    }

    private static boolean dry(Land land, List<double[]> line) {
        return columns(line).stream().noneMatch(column -> land.wet(column[0], column[1]));
    }

    private static List<double[]> sway(Land land, List<double[]> line, long seed, double reach, int maxBridge, int deckY) {
        List<double[]> result = new ArrayList<>(line);
        for (int i = 1; i + 1 < line.size(); i++) {
            double[] at = line.get(i);
            double scale = reach * 4.0;
            double[] moved = {at[0] + reach * GradientNoise.sample(seed ^ 1L, at[0] / scale, at[1] / scale),
                    at[1] + reach * GradientNoise.sample(seed ^ 2L, at[0] / scale, at[1] / scale)};
            double[] before = result.get(i - 1);
            double[] after = line.get(i + 1);
            if (climb(land, before[0], before[1], moved[0], moved[1], maxBridge, deckY) + climb(land, moved[0], moved[1], after[0], after[1], maxBridge, deckY)
                    <= SWAY_CLIMB * (climb(land, before[0], before[1], at[0], at[1], maxBridge, deckY) + climb(land, at[0], at[1], after[0], after[1], maxBridge, deckY)) + reach) {
                result.set(i, moved);
            }
        }
        return result;
    }

    private static List<double[]> soften(List<double[]> line) {
        List<double[]> result = new ArrayList<>();
        result.add(line.getFirst());
        for (int i = 0; i + 1 < line.size(); i++) {
            double[] a = line.get(i);
            double[] b = line.get(i + 1);
            result.add(new double[]{a[0] * 0.75 + b[0] * 0.25, a[1] * 0.75 + b[1] * 0.25});
            result.add(new double[]{a[0] * 0.25 + b[0] * 0.75, a[1] * 0.25 + b[1] * 0.75});
        }
        result.add(line.getLast());
        return result;
    }

    private static List<int[]> columns(List<double[]> line) {
        List<int[]> result = new ArrayList<>();
        int[] last = null;
        for (int i = 0; i + 1 < line.size(); i++) {
            double[] a = line.get(i);
            double[] b = line.get(i + 1);
            int parts = Math.max(1, (int) Math.ceil(Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]))));
            for (int part = 0; part <= parts; part++) {
                double t = part / (double) parts;
                int x = (int) Math.round(a[0] + (b[0] - a[0]) * t);
                int z = (int) Math.round(a[1] + (b[1] - a[1]) * t);
                if (last == null || last[0] != x || last[1] != z) {
                    last = new int[]{x, z};
                    result.add(last);
                }
            }
        }
        return result;
    }

    private static List<Point> profile(Land land, List<int[]> columns, int maxBridge, int deckY) {
        int size = columns.size();
        double[] levels = new double[size];
        levels[0] = level(land, columns.getFirst()[0], columns.getFirst()[1], deckY);
        for (int known = 0; known < size - 1; ) {
            int next = Math.min(size - 1, known + SAMPLE);
            levels[next] = level(land, columns.get(next)[0], columns.get(next)[1], deckY);
            for (int i = known + 1; i < next; i++) {
                levels[i] = levels[known] + (levels[next] - levels[known]) * (i - known) / (next - known);
            }
            known = next;
        }
        lift(levels, 1.0, maxBridge);
        double[] sums = new double[size + 1];
        for (int i = 0; i < size; i++) {
            sums[i + 1] = sums[i] + levels[i];
        }
        List<Point> points = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            int reach = Math.min(SMOOTH, Math.min(i, size - 1 - i));
            int y = (int) Math.round((sums[i + reach + 1] - sums[i - reach]) / (reach * 2 + 1));
            int[] column = columns.get(i);
            points.add(new Point(column[0], Math.max(deckY - 1, y), column[1]));
        }
        return points;
    }

    private static double level(Land land, int x, int z, int deckY) {
        return land.wet(x, z) ? deckY : land.top(x, z);
    }

    private static long key(int i, int j) {
        return (long) i << 32 | j & 0xFFFFFFFFL;
    }
}
