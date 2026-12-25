package net.picklejar.ignemadferrum.common.map;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

public final class RiverNetwork {
    private static final double CELL = 4.0;
    public static final RiverNetwork EMPTY = new RiverNetwork(List.of(), 1, 1.0, CELL, 1.0);

    private static final int SMOOTHING = 5;
    private static final int ROUNDING = 1;
    private static final int MOUTH = 8;
    private static final double SEAWARD = 2.0;
    private static final int WIDEST = 16;
    private static final int[] AROUND_X = {0, 1, 1, 1, 0, -1, -1, -1};
    private static final int[] AROUND_Z = {-1, -1, 0, 1, 1, 1, 0, -1};

    private final List<double[]> lines;
    private final int columns;
    private final int rough;
    private final double cell;
    private final double reach;
    private final Set<Integer> neighbourhood = new HashSet<>();
    private final double[] pieces;
    private final Map<Integer, int[]> cells = new HashMap<>();

    RiverNetwork(List<double[]> lines, int width, double reach, double cell, double margin) {
        this.lines = List.copyOf(lines);
        this.cell = cell;
        this.columns = (int) (width / cell) + 2;
        this.rough = (int) (width / CELL) + 2;
        this.reach = reach;
        int size = lines.stream().mapToInt(line -> Math.max(0, line.length / 3 - 1)).sum();
        this.pieces = new double[size * 6];
        Map<Integer, List<Integer>> building = new HashMap<>();
        int piece = 0;
        for (double[] line : lines) {
            for (int at = 3; at < line.length; at += 3, piece++) {
                System.arraycopy(line, at - 3, pieces, piece * 6, 6);
                int minX = cell(Math.min(line[at - 3], line[at]) - reach, cell);
                int maxX = cell(Math.max(line[at - 3], line[at]) + reach, cell);
                int minZ = cell(Math.min(line[at - 2], line[at + 1]) - reach, cell);
                int maxZ = cell(Math.max(line[at - 2], line[at + 1]) + reach, cell);
                for (int z = cell(line[at + 1] - margin, CELL); z <= cell(line[at + 1] + margin, CELL); z++) {
                    for (int x = cell(line[at] - margin, CELL); x <= cell(line[at] + margin, CELL); x++) {
                        neighbourhood.add(z * rough + x);
                    }
                }
                for (int z = minZ; z <= maxZ; z++) {
                    for (int x = minX; x <= maxX; x++) {
                        building.computeIfAbsent(z * columns + x, ignored -> new ArrayList<>()).add(piece);
                    }
                }
            }
        }
        building.forEach((key, found) -> cells.put(key, found.stream().mapToInt(Integer::intValue).toArray()));
    }

    private static int cell(double pixel, double size) {
        return Math.max(0, (int) Math.floor(pixel / size));
    }

    public static int[] fill(int[] pixels, int width, int height, IntPredicate river) {
        int[] filled = pixels.clone();
        boolean[] known = new boolean[pixels.length];
        ArrayDeque<Integer> open = new ArrayDeque<>();
        for (int i = 0; i < pixels.length; i++) {
            known[i] = !river.test(pixels[i]);
        }
        for (int i = 0; i < pixels.length; i++) {
            if (!known[i] && touches(known, width, height, i)) {
                open.add(i);
            }
        }
        while (!open.isEmpty()) {
            List<Integer> ring = new ArrayList<>();
            for (int left = open.size(); left > 0; left--) {
                int at = open.poll();
                if (known[at]) {
                    continue;
                }
                for (int side = 0; side < 8; side++) {
                    int next = beside(width, height, at, (side * 2 + side / 4) % 8);
                    if (next >= 0 && known[next]) {
                        filled[at] = filled[next];
                        ring.add(at);
                        break;
                    }
                }
            }
            ring.forEach(at -> known[at] = true);
            for (int at : ring) {
                for (int side = 0; side < 8; side++) {
                    int next = beside(width, height, at, side);
                    if (next >= 0 && !known[next]) {
                        open.add(next);
                    }
                }
            }
        }
        return filled;
    }

    private static boolean touches(boolean[] mask, int width, int height, int at) {
        for (int side = 0; side < 8; side++) {
            int next = beside(width, height, at, side);
            if (next >= 0 && mask[next]) {
                return true;
            }
        }
        return false;
    }

    private static int beside(int width, int height, int at, int side) {
        int x = at % width + AROUND_X[side];
        int z = at / width + AROUND_Z[side];
        return x < 0 || z < 0 || x >= width || z >= height ? -1 : z * width + x;
    }

    public static RiverNetwork trace(boolean[] river, boolean[] water, int width, int height, double reach) {
        int[] drawn = IntStream.range(0, river.length).filter(i -> river[i]).toArray();
        if (drawn.length == 0) {
            return EMPTY;
        }
        Map<Integer, Double> breadth = new HashMap<>();
        for (int at : drawn) {
            breadth.put(at, breadth(river, width, height, at));
        }
        boolean[] thin = thin(river, drawn, width, height);
        int[] spine = Arrays.stream(drawn).filter(i -> thin[i]).toArray();
        Map<Integer, List<Integer>> links = new HashMap<>();
        for (int at : spine) {
            links.put(at, links(thin, width, height, at));
        }

        List<double[]> lines = new ArrayList<>();
        Set<Long> walked = new HashSet<>();
        for (boolean knots : new boolean[]{true, false}) {
            for (int start : spine) {
                if (knots == (links.get(start).size() == 2)) {
                    continue;
                }
                for (int next : links.get(start)) {
                    if (walked.contains(link(start, next))) {
                        continue;
                    }
                    List<Integer> path = walk(links, walked, start, next);
                    int last = path.getLast();
                    boolean loose = links.get(start).size() == 1 || links.get(last).size() == 1;
                    boolean joined = links.get(start).size() > 2 || links.get(last).size() > 2;
                    if (loose && joined && path.size() <= breadth.get(links.get(start).size() > 2 ? start : last)) {
                        continue;
                    }
                    lines.add(line(path, breadth, links, water, width, height));
                }
            }
        }
        return new RiverNetwork(lines, width, reach, CELL, reach);
    }

    private static double breadth(boolean[] river, int width, int height, int at) {
        double least = WIDEST;
        for (int side = 0; side < 4; side++) {
            int run = 1 + run(river, width, height, at, side) + run(river, width, height, at, side + 4);
            least = Math.min(least, run * Math.hypot(AROUND_X[side], AROUND_Z[side]));
        }
        return least;
    }

    private static int run(boolean[] river, int width, int height, int at, int side) {
        int length = 0;
        for (int next = beside(width, height, at, side); length < WIDEST && next >= 0 && river[next];
                next = beside(width, height, next, side)) {
            length++;
        }
        return length;
    }

    private static boolean[] thin(boolean[] river, int[] drawn, int width, int height) {
        boolean[] left = river.clone();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int pass = 0; pass < 2; pass++) {
                List<Integer> gone = new ArrayList<>();
                for (int at : drawn) {
                    if (left[at] && spare(left, width, height, at, pass)) {
                        gone.add(at);
                    }
                }
                for (int at : gone) {
                    if (spare(left, width, height, at, -1)) {
                        left[at] = false;
                        changed = true;
                    }
                }
            }
        }
        return left;
    }

    private static boolean spare(boolean[] left, int width, int height, int at, int pass) {
        boolean[] side = new boolean[8];
        int count = 0;
        for (int i = 0; i < 8; i++) {
            int next = beside(width, height, at, i);
            side[i] = next >= 0 && left[next];
            count += side[i] ? 1 : 0;
        }
        int turns = 0;
        for (int i = 0; i < 8; i++) {
            turns += !side[i] && side[(i + 1) % 8] ? 1 : 0;
        }
        if (count < 2 || count > 6 || turns != 1) {
            return false;
        }
        return switch (pass) {
            case 0 -> !(side[0] && side[2] && side[4]) && !(side[2] && side[4] && side[6]);
            case 1 -> !(side[0] && side[2] && side[6]) && !(side[0] && side[4] && side[6]);
            default -> true;
        };
    }

    private static List<Integer> links(boolean[] thin, int width, int height, int at) {
        List<Integer> found = new ArrayList<>();
        for (int side = 0; side < 8; side++) {
            int next = beside(width, height, at, side);
            if (next < 0 || !thin[next]) {
                continue;
            }
            if (side % 2 == 1) {
                int before = beside(width, height, at, side - 1);
                int after = beside(width, height, at, (side + 1) % 8);
                if (before >= 0 && thin[before] || after >= 0 && thin[after]) {
                    continue;
                }
            }
            found.add(next);
        }
        return found;
    }

    private static long link(int a, int b) {
        return (long) Math.min(a, b) << 32 | Math.max(a, b);
    }

    private static List<Integer> walk(Map<Integer, List<Integer>> links, Set<Long> walked, int start, int next) {
        List<Integer> path = new ArrayList<>(List.of(start));
        int from = start;
        int at = next;
        while (walked.add(link(from, at))) {
            path.add(at);
            List<Integer> on = links.get(at);
            if (on.size() != 2) {
                break;
            }
            int ahead = on.get(0) == from ? on.get(1) : on.get(0);
            from = at;
            at = ahead;
        }
        return path;
    }

    private static double[] line(List<Integer> path, Map<Integer, Double> breadth, Map<Integer, List<Integer>> links,
                                 boolean[] water, int width, int height) {
        List<double[]> points = new ArrayList<>();
        for (int at : path) {
            points.add(new double[]{at % width + 0.5, at / width + 0.5, breadth.get(at)});
        }
        if (links.get(path.getFirst()).size() == 1) {
            mouth(points.getFirst(), water, width, height).ifPresent(point -> points.addFirst(point));
        }
        if (links.get(path.getLast()).size() == 1) {
            mouth(points.getLast(), water, width, height).ifPresent(point -> points.addLast(point));
        }
        for (int pass = 0; pass < SMOOTHING; pass++) {
            List<double[]> before = points.stream().map(double[]::clone).toList();
            for (int i = 1; i < points.size() - 1; i++) {
                for (int axis = 0; axis < 3; axis++) {
                    points.get(i)[axis] = before.get(i - 1)[axis] * 0.25 + before.get(i)[axis] * 0.5
                            + before.get(i + 1)[axis] * 0.25;
                }
            }
        }
        List<double[]> round = points;
        for (int pass = 0; pass < ROUNDING; pass++) {
            List<double[]> cut = new ArrayList<>(List.of(round.getFirst()));
            for (int i = 1; i < round.size(); i++) {
                cut.add(between(round.get(i - 1), round.get(i), 0.25));
                cut.add(between(round.get(i - 1), round.get(i), 0.75));
            }
            cut.add(round.getLast());
            round = cut;
        }
        return round.stream().flatMapToDouble(Arrays::stream).toArray();
    }

    private static double[] between(double[] a, double[] b, double part) {
        return new double[]{a[0] + (b[0] - a[0]) * part, a[1] + (b[1] - a[1]) * part, a[2] + (b[2] - a[2]) * part};
    }

    private static Optional<double[]> mouth(double[] end, boolean[] water, int width, int height) {
        double nearest = MOUTH + 0.5;
        double[] found = null;
        for (int dz = -MOUTH; dz <= MOUTH; dz++) {
            for (int dx = -MOUTH; dx <= MOUTH; dx++) {
                int x = (int) end[0] + dx;
                int z = (int) end[1] + dz;
                double distance = Math.hypot(dx, dz);
                if (distance < nearest && x >= 0 && z >= 0 && x < width && z < height && water[z * width + x]) {
                    nearest = distance;
                    found = new double[]{x + 0.5, z + 0.5, end[2]};
                }
            }
        }
        if (found != null && nearest > 0.0) {
            found[0] += (found[0] - end[0]) / nearest * SEAWARD;
            found[1] += (found[1] - end[1]) / nearest * SEAWARD;
        }
        return Optional.ofNullable(found);
    }

    public Near nearest(double x, double z) {
        int[] around = x < 0 || z < 0 ? null : cells.get(cell(z, cell) * columns + cell(x, cell));
        if (around == null) {
            return null;
        }
        Near best = null;
        double least = reach;
        for (int piece : around) {
            int at = piece * 6;
            double dx = pieces[at + 3] - pieces[at];
            double dz = pieces[at + 4] - pieces[at + 1];
            double length = dx * dx + dz * dz;
            double part = length == 0.0 ? 0.0
                    : Math.clamp(((x - pieces[at]) * dx + (z - pieces[at + 1]) * dz) / length, 0.0, 1.0);
            double nearX = pieces[at] + dx * part;
            double nearZ = pieces[at + 1] + dz * part;
            double distance = Math.hypot(x - nearX, z - nearZ);
            if (distance < least) {
                least = distance;
                best = new Near(nearX, nearZ, x - nearX, z - nearZ, distance, pieces[at + 2] + (pieces[at + 5] - pieces[at + 2]) * part);
            }
        }
        return best;
    }

    public boolean around(double x, double z) {
        return x >= 0 && z >= 0 && neighbourhood.contains(cell(z, CELL) * rough + cell(x, CELL));
    }

    List<double[]> lines() {
        return lines;
    }

    public int size() {
        return pieces.length / 6;
    }

    public record Near(double x, double z, double awayX, double awayZ, double distance, double breadth) {
    }
}
