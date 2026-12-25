package net.picklejar.ignemadferrum.common.worldgen;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;

public final class TreeGrowth {
    public static final int LEAF_REACH = 6;
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
    private static final double STEP = 0.5;
    private static final double YOUTH = 2.5;
    private static final double ROOT_CHANCE = 0.35;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    public enum Grain { X, Y, Z }

    public record Cell(int x, int y, int z) {
        public Cell beside(int[] side) {
            return new Cell(x + side[0], y + side[1], z + side[2]);
        }
    }

    public record Trunk(int least, int most, double thickness, double bend, double bare, double youngest) {
        public double size(DoubleSupplier random) {
            return youngest + (1.0 - youngest) * Math.pow(random.getAsDouble(), YOUTH);
        }
    }

    public record Crown(double spread, List<Double> outline, int limbs, double pitch, double droop, boolean wood) {
        public Crown {
            outline = List.copyOf(outline);
            if (outline.isEmpty()) {
                throw new IllegalArgumentException("A crown needs an outline");
            }
        }

        double reach(double height) {
            double at = Math.clamp(height, 0.0, 1.0) * (outline.size() - 1);
            int from = Math.min((int) at, Math.max(0, outline.size() - 2));
            double next = outline.get(Math.min(from + 1, outline.size() - 1));
            return spread * (outline.get(from) + (next - outline.get(from)) * (at - from));
        }
    }

    public record Foliage(double width, double height, double from, double gaps, int curtain, double curtainChance) {
    }

    private final Trunk trunk;
    private final Crown crown;
    private final Foliage foliage;
    private final DoubleSupplier random;
    private final double size;
    private final double thickness;
    private final int height;
    private final double leanX;
    private final double leanZ;
    private final double swayX;
    private final double swayZ;
    private final Map<Cell, Grain> wood = new LinkedHashMap<>();
    private final Map<Cell, Integer> leaves = new LinkedHashMap<>();

    private TreeGrowth(Trunk trunk, Crown crown, Foliage foliage, double size, DoubleSupplier random) {
        this.trunk = trunk;
        this.crown = crown;
        this.foliage = foliage;
        this.random = random;
        this.size = size;
        this.thickness = Math.max(0.5, trunk.thickness() * size);
        this.height = Math.max(3, (int) Math.round(size * (trunk.least() + random.getAsDouble() * (trunk.most() - trunk.least()))));
        double lean = random.getAsDouble() * Math.PI * 2.0;
        double sway = random.getAsDouble() * Math.PI * 2.0;
        double bend = trunk.bend() * height;
        this.leanX = Math.cos(lean) * bend;
        this.leanZ = Math.sin(lean) * bend;
        this.swayX = Math.cos(sway) * bend * 0.5;
        this.swayZ = Math.sin(sway) * bend * 0.5;
    }

    public static TreeGrowth grow(Trunk trunk, Crown crown, Foliage foliage, double size, DoubleSupplier random) {
        TreeGrowth tree = new TreeGrowth(trunk, crown, foliage, size, random);
        tree.trunk();
        tree.limbs();
        tree.curtains();
        tree.settleLeaves();
        return tree;
    }

    public int height() {
        return height;
    }

    public Map<Cell, Grain> wood() {
        return wood;
    }

    public Map<Cell, Integer> leaves() {
        return leaves;
    }

    private double trunkX(double y) {
        double part = y / height;
        return leanX * part * part + swayX * Math.sin(Math.PI * part);
    }

    private double trunkZ(double y) {
        double part = y / height;
        return leanZ * part * part + swayZ * Math.sin(Math.PI * part);
    }

    private void trunk() {
        for (int y = 0; y < height; y++) {
            disc(trunkX(y), y, trunkZ(y), thickness * (1.0 - 0.6 * y / height));
        }
        if (thickness >= 0.75) {
            for (Cell log : List.copyOf(wood.keySet())) {
                for (int[] side : SIDES) {
                    if (log.y() == 0 && side[1] == 0 && random.getAsDouble() < ROOT_CHANCE) {
                        wood.putIfAbsent(log.beside(side), Grain.Y);
                    }
                }
            }
        }
    }

    private void disc(double x, int y, double z, double thickness) {
        int width = Math.max(1, (int) Math.round(thickness * 2.0));
        double middle = (width - 1) * 0.5;
        int fromX = (int) Math.round(x - middle);
        int fromZ = (int) Math.round(z - middle);
        for (int dx = 0; dx < width; dx++) {
            for (int dz = 0; dz < width; dz++) {
                double offX = dx - middle;
                double offZ = dz - middle;
                if (offX * offX + offZ * offZ <= width * width * 0.25 + 0.01) {
                    wood.put(new Cell(fromX + dx, y, fromZ + dz), Grain.Y);
                }
            }
        }
    }

    private void limbs() {
        double turn = random.getAsDouble() * Math.PI * 2.0;
        int limbs = Math.max(4, (int) Math.round(crown.limbs() * size));
        for (int i = 0; i < limbs; i++) {
            double part = (i + random.getAsDouble() * 0.7) / limbs;
            double y = (height - 1) * (trunk.bare() + (1.0 - trunk.bare()) * part);
            limb(y, turn + i * GOLDEN_ANGLE + (random.getAsDouble() - 0.5) * 0.7,
                    crown.reach(part) * size * (0.8 + random.getAsDouble() * 0.4));
        }
        clump(trunkX(height), height - 0.5, trunkZ(height), 0.9);
        for (Cell log : List.copyOf(wood.keySet())) {
            if (log.y() == height - 1) {
                leaves.putIfAbsent(new Cell(log.x(), height, log.z()), 0);
                leaves.putIfAbsent(new Cell(log.x(), height + 1, log.z()), 0);
            }
        }
    }

    private void limb(double from, double angle, double reach) {
        double rise = Math.tan(Math.toRadians(crown.pitch()));
        double startX = trunkX(from);
        double startZ = trunkZ(from);
        double sinceClump = foliage.width();
        for (double out = 0.0; out <= reach; out += STEP) {
            double x = startX + Math.cos(angle) * out;
            double z = startZ + Math.sin(angle) * out;
            double y = from + out * rise - crown.droop() * out * out / Math.max(1.0, reach);
            if (crown.wood()) {
                Grain grain = Math.abs(rise) > 1.0 ? Grain.Y
                        : Math.abs(Math.cos(angle)) > Math.abs(Math.sin(angle)) ? Grain.X : Grain.Z;
                wood.putIfAbsent(cell(x, y, z), grain);
            }
            sinceClump += STEP;
            if (out >= reach * foliage.from() && sinceClump >= foliage.width() * 0.9 || out + STEP > reach) {
                clump(x, y, z, 0.8 + random.getAsDouble() * 0.35);
                sinceClump = 0.0;
            }
        }
    }

    private void clump(double x, double y, double z, double scale) {
        double wide = Math.max(1.0, foliage.width() * scale * (0.5 + 0.5 * size));
        double tall = Math.max(0.6, foliage.height() * scale * (0.5 + 0.5 * size));
        Cell centre = cell(x, y, z);
        int across = (int) Math.ceil(wide);
        int up = (int) Math.ceil(tall);
        for (int dx = -across; dx <= across; dx++) {
            for (int dy = -up; dy <= up; dy++) {
                for (int dz = -across; dz <= across; dz++) {
                    double far = (dx * dx + dz * dz) / (wide * wide) + dy * dy / (tall * tall);
                    if (far <= 1.0 && (far < 0.55 || random.getAsDouble() >= foliage.gaps())) {
                        leaves.putIfAbsent(new Cell(centre.x() + dx, centre.y() + dy, centre.z() + dz), 0);
                    }
                }
            }
        }
    }

    private void curtains() {
        if (foliage.curtain() == 0) {
            return;
        }
        for (Cell leaf : List.copyOf(leaves.keySet())) {
            if (leaves.containsKey(new Cell(leaf.x(), leaf.y() - 1, leaf.z())) || random.getAsDouble() >= foliage.curtainChance()) {
                continue;
            }
            int length = 1 + (int) (random.getAsDouble() * foliage.curtain());
            for (int down = 1; down <= length && leaf.y() - down > 1; down++) {
                leaves.putIfAbsent(new Cell(leaf.x(), leaf.y() - down, leaf.z()), 0);
            }
        }
    }

    private void settleLeaves() {
        leaves.keySet().removeAll(wood.keySet());
        Map<Cell, Integer> reached = distances(wood.keySet(), leaves.keySet());
        leaves.keySet().retainAll(reached.keySet());
        leaves.putAll(reached);
    }

    public static Map<Cell, Integer> distances(Iterable<Cell> wood, Set<Cell> leaves) {
        Map<Cell, Integer> reached = new HashMap<>();
        ArrayDeque<Cell> open = new ArrayDeque<>();
        for (Cell log : wood) {
            for (int[] side : SIDES) {
                Cell next = log.beside(side);
                if (leaves.contains(next) && reached.putIfAbsent(next, 1) == null) {
                    open.add(next);
                }
            }
        }
        while (!open.isEmpty()) {
            Cell at = open.poll();
            int distance = reached.get(at) + 1;
            if (distance > LEAF_REACH) {
                continue;
            }
            for (int[] side : SIDES) {
                Cell next = at.beside(side);
                if (leaves.contains(next) && reached.putIfAbsent(next, distance) == null) {
                    open.add(next);
                }
            }
        }
        return reached;
    }

    private static Cell cell(double x, double y, double z) {
        return new Cell((int) Math.round(x), (int) Math.round(y), (int) Math.round(z));
    }
}
