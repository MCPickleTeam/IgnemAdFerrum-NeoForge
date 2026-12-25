package net.picklejar.ignemadferrum.common.map;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;

public final class Tributaries {
    private static final double SPACING = 1100.0;
    private static final double SHORTEST = 700.0;
    private static final double LONGEST = 2600.0;
    private static final double STEP = 28.0;
    private static final double NARROW = 3.0;
    private static final double LEAST_MOUTH = 18.0;
    private static final double MOST_MOUTH = 30.0;
    private static final double LAKE_CHANCE = 0.45;
    private static final double LEAST_LAKE = 45.0;
    private static final double MOST_LAKE = 95.0;
    private static final double LAKE_REACH = 60.0;
    private static final double MEANDER = 260.0;
    private static final double RIPPLE = 80.0;
    private static final double CLEARANCE = 90.0;
    private static final double REACH = 260.0;
    private static final double CELL = 256.0;
    private static final int LEAST_STEPS = 8;

    public interface Ground {
        boolean open(int pixelX, int pixelZ);
    }

    private Tributaries() {
    }

    public static RiverNetwork grow(RiverNetwork rivers, MapDescriptor map, int width, long seed, Ground ground) {
        MapDescriptor.Rivers style = map.rivers().orElse(null);
        if (style == null || rivers.size() == 0) {
            return RiverNetwork.EMPTY;
        }
        double scale = map.blocksPerPixel();
        double longer = Math.sqrt(map.size());
        double spacing = SPACING * Math.pow(map.size(), 0.75);
        SplittableRandom random = new SplittableRandom(seed);
        List<double[]> streams = new ArrayList<>();
        double wait = spacing * random.nextDouble();
        for (double[] line : rivers.lines()) {
            for (int at = 3; at < line.length; at += 3) {
                double dx = line[at] - line[at - 3];
                double dz = line[at + 1] - line[at - 2];
                double length = Math.hypot(dx, dz) * scale;
                double walked = 0.0;
                while (length - walked > wait) {
                    walked += wait;
                    wait = spacing * (0.5 + random.nextDouble());
                    double part = walked / length;
                    double side = random.nextBoolean() ? 1.0 : -1.0;
                    double heading = Math.atan2(dz, dx) + side * Math.PI * (0.5 + 0.18 * (random.nextDouble() * 2.0 - 1.0));
                    double[] stream = stream(rivers, style, scale, longer, random.split(), ground,
                            line[at - 3] + dx * part, line[at - 2] + dz * part, heading);
                    if (stream != null) {
                        streams.add(stream);
                    }
                }
                wait -= length - walked;
            }
        }
        double shift = style.winding() * 1.5;
        return new RiverNetwork(streams, width, REACH / scale, CELL / scale, (REACH + shift) / scale);
    }

    private static double[] stream(RiverNetwork rivers, MapDescriptor.Rivers style, double scale, double longer,
                                   SplittableRandom random, Ground ground, double startX, double startZ, double heading) {
        double mouth = LEAST_MOUTH + (MOST_MOUTH - LEAST_MOUTH) * random.nextDouble();
        double wanted = (SHORTEST + (LONGEST - SHORTEST) * Math.pow(random.nextDouble(), 1.5)) * longer;
        long bends = random.nextLong();
        List<double[]> points = new ArrayList<>();
        double x = startX;
        double z = startZ;
        double run = 0.0;
        boolean left = false;
        while (run < wanted) {
            if (!ground.open((int) Math.floor(x), (int) Math.floor(z))) {
                break;
            }
            RiverNetwork.Near near = rivers.nearest(x, z);
            double free = near == null ? Double.MAX_VALUE
                    : near.distance() * scale - style.width(near.breadth()) * 0.5;
            if (left && free < CLEARANCE) {
                break;
            }
            left |= free > CLEARANCE * 1.5;
            points.add(new double[]{x, z, run});
            double turn = 1.1 * GradientNoise.sample(bends, run / MEANDER, 0.5)
                    + 0.6 * GradientNoise.sample(bends ^ 1L, run / RIPPLE, 0.5);
            x += Math.cos(heading + turn) * STEP / scale;
            z += Math.sin(heading + turn) * STEP / scale;
            run += STEP;
        }
        if (!left || points.size() < LEAST_STEPS) {
            return null;
        }
        double whole = points.getLast()[2];
        double lake = random.nextDouble() < LAKE_CHANCE
                ? LEAST_LAKE + (MOST_LAKE - LEAST_LAKE) * random.nextDouble() : 0.0;
        double[] line = new double[points.size() * 3];
        for (int i = 0; i < points.size(); i++) {
            double[] point = points.get(i);
            double width = NARROW + (mouth - NARROW) * Math.pow(1.0 - point[2] / whole, 0.8);
            if (lake > 0.0) {
                double close = Math.clamp((point[2] - whole + LAKE_REACH + STEP) / LAKE_REACH, 0.0, 1.0);
                width = Math.max(width, 6.0) + (lake - 6.0) * close * close * (3.0 - 2.0 * close);
            }
            line[i * 3] = point[0];
            line[i * 3 + 1] = point[1];
            line[i * 3 + 2] = style.breadth(width);
        }
        return line;
    }
}
