package net.picklejar.ignemadferrum.common.worldgen;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SplittableRandom;

public record Brook(int x, int z, long seed, Map<Cell, Water> water, Map<Cell, Integer> banks) {
    public static final int REACH = 180;

    private static final int NEAREST = 50;
    private static final int FARTHEST = 80;
    private static final int LEAST_FALL = 4;
    private static final int DEEPEST_CUT = 4;
    private static final int LONGEST = 520;
    private static final int LOOK = 6;
    private static final double STEP = 0.5;
    private static final double BEND = 16.0;
    private static final double WIGGLE = 5.0;

    public record Cell(int x, int z) {
        private Cell to(int dx, int dz) {
            return new Cell(x + dx, z + dz);
        }
    }

    public record Water(int level, int from, boolean pond) {
    }

    public interface Land {
        int top(int x, int z);

        double shore(int x, int z);
    }

    public static boolean springs(Land land, int riverTop, int x, int z) {
        double shore = land.shore(x, z);
        return shore >= NEAREST && shore <= FARTHEST && land.top(x, z) >= riverTop + LEAST_FALL;
    }

    public static Brook flow(Land land, int riverTop, long seed, int x, int z) {
        SplittableRandom random = new SplittableRandom(seed);
        Map<Cell, Water> water = new LinkedHashMap<>();
        int level = Integer.MIN_VALUE;
        for (double size = 1.0; size > 0.2 && level == Integer.MIN_VALUE; size -= 0.3) {
            level = pond(land, random, x, z, size, water);
        }
        if (level <= riverTop) {
            return null;
        }
        double atX = x + 0.5;
        double atZ = z + 0.5;
        Cell last = new Cell(x, z);
        for (int step = 0; step < LONGEST; step++) {
            double downX = land.shore((int) atX - LOOK, (int) atZ) - land.shore((int) atX + LOOK, (int) atZ);
            double downZ = land.shore((int) atX, (int) atZ - LOOK) - land.shore((int) atX, (int) atZ + LOOK);
            double heading = Math.atan2(downZ, downX) + 1.3 * GradientNoise.sample(seed, step * STEP / BEND, 0.5)
                    + 0.7 * GradientNoise.sample(~seed, step * STEP / WIGGLE, 0.5);
            atX += Math.cos(heading) * STEP;
            atZ += Math.sin(heading) * STEP;
            Cell next = new Cell((int) Math.floor(atX), (int) Math.floor(atZ));
            if (next.equals(last)) {
                continue;
            }
            if (Math.abs(next.x() - x) > REACH || Math.abs(next.z() - z) > REACH) {
                return null;
            }
            if (next.x() != last.x() && next.z() != last.z()) {
                level = add(land, riverTop, water, new Cell(next.x(), last.z()), level);
            }
            level = level == Integer.MIN_VALUE ? level : add(land, riverTop, water, next, level);
            if (level == Integer.MIN_VALUE) {
                return null;
            }
            last = next;
            if (land.shore(next.x(), next.z()) < -1.0) {
                return new Brook(x, z, seed, water, banks(land, water));
            }
        }
        return null;
    }

    private static int pond(Land land, SplittableRandom random, int x, int z, double size,
                            Map<Cell, Water> water) {
        double wide = size * (2.2 + random.nextDouble() * 1.4);
        double tall = size * (1.8 + random.nextDouble() * 1.2);
        int reach = 5;
        int level = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        Map<Cell, Boolean> pond = new HashMap<>();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double far = Math.hypot(dx / wide, dz / tall);
                if (far <= 1.0) {
                    pond.put(new Cell(x + dx, z + dz), true);
                }
            }
        }
        for (Cell cell : pond.keySet()) {
            level = Math.min(level, rim(land, cell));
            highest = Math.max(highest, land.top(cell.x(), cell.z()));
        }
        if (highest - level > DEEPEST_CUT) {
            return Integer.MIN_VALUE;
        }
        for (Cell cell : pond.keySet()) {
            water.put(cell, new Water(level, level, true));
        }
        return level;
    }

    private static int rim(Land land, Cell cell) {
        int least = land.top(cell.x(), cell.z());
        for (int side = 0; side < 4; side++) {
            Cell near = near(cell, side);
            least = Math.min(least, land.top(near.x(), near.z()));
        }
        return least;
    }

    private static Cell near(Cell cell, int side) {
        return cell.to(side == 0 ? 1 : side == 1 ? -1 : 0, side == 2 ? 1 : side == 3 ? -1 : 0);
    }

    private static int add(Land land, int riverTop, Map<Cell, Water> water, Cell cell, int from) {
        Water there = water.get(cell);
        if (there != null) {
            return there.pond() ? from : Math.min(from, there.level());
        }
        int level = Math.max(riverTop, Math.min(from, rim(land, cell)));
        if (land.top(cell.x(), cell.z()) - level > DEEPEST_CUT) {
            return Integer.MIN_VALUE;
        }
        water.put(cell, new Water(level, from, false));
        return level;
    }

    private static Map<Cell, Integer> banks(Land land, Map<Cell, Water> water) {
        Map<Cell, Integer> banks = new LinkedHashMap<>();
        for (Map.Entry<Cell, Water> entry : water.entrySet()) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Cell cell = entry.getKey().to(dx, dz);
                    int away = Math.max(Math.abs(dx), Math.abs(dz));
                    if (away > 0 && !water.containsKey(cell) && land.shore(cell.x(), cell.z()) > 0.0) {
                        banks.merge(cell, away, Math::min);
                    }
                }
            }
        }
        return banks;
    }
}
