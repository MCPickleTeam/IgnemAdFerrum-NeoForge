package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

/**
 * A natural bridge over a gorge: where a narrow gorge runs between two high walls, the plateau joins across it at the
 * plateau's own level, and the gorge goes on underneath through an arched opening.
 * <p>
 * The span follows the gorge at any angle: of sixteen directions it takes the one where the walls are closest. Seen
 * from above the bridge is waisted, narrow over the middle and widening into the walls, with wavy edges; seen along
 * the gorge its edges are rounded and, near the walls, its lower part reaches further out than the upper, so the end
 * faces lean back into the walls. It is built of the walls' own beds and topped with the plateau's surface block.
 */
public final class NaturalBridgeFeature extends Feature<RockFormationConfiguration> {
    private static final int MAX_HALF_GAP = 12;
    private static final int MIN_WALL = 28;
    private static final int DIRECTIONS = 16;
    /** Furthest the bridge reaches from its origin, so it stays inside the area a feature may write. */
    private static final int RADIUS = 15;

    public NaturalBridgeFeature(Codec<RockFormationConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<RockFormationConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        int floor = origin.getY();

        // the span direction: the narrowest crossing between two high walls
        double bestCos = 0.0;
        double bestSin = 0.0;
        int bestPlus = -1;
        int bestMinus = -1;
        for (int i = 0; i < DIRECTIONS; i++) {
            double angle = Math.PI * i / DIRECTIONS;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            int plus = wallDistance(level, origin, floor, cos, sin);
            int minus = wallDistance(level, origin, floor, -cos, -sin);
            if (plus < 0 || minus < 0) {
                continue;
            }
            if (bestPlus < 0 || plus + minus < bestPlus + bestMinus) {
                bestCos = cos;
                bestSin = sin;
                bestPlus = plus;
                bestMinus = minus;
            }
        }
        if (bestPlus < 0 || bestPlus + bestMinus < 8) {
            return false;
        }
        double cos = bestCos;
        double sin = bestSin;
        // the gorge goes on under the bridge, both ways along it
        for (int side = -1; side <= 1; side += 2) {
            if (heightAt(level, origin, -sin * side * 10, cos * side * 10) > floor + 8) {
                return false;
            }
        }
        int top = Math.min(heightAt(level, origin, cos * (bestPlus + 4), sin * (bestPlus + 4)),
                heightAt(level, origin, -cos * (bestMinus + 4), -sin * (bestMinus + 4)));
        if (top - floor < MIN_WALL) {
            return false;
        }

        double centre = (bestPlus - bestMinus) / 2.0;
        double halfGap = (bestPlus + bestMinus) / 2.0;
        int thickness = 5 + random.nextInt(4);
        int clearance = top - floor - thickness;
        double halfLength = 4.5 + random.nextDouble() * 3.5;
        double uMin = -bestMinus - 3;
        double uMax = bestPlus + 3;
        int samples = (int) Math.ceil(uMax - uMin) + 1;
        double[] wobblePlus = smoothNoise(random, samples);
        double[] wobbleMinus = smoothNoise(random, samples);
        double[] faceNoise = smoothNoise(random, 64);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                double u = dx * cos + dz * sin;          // along the span
                double w = -dx * sin + dz * cos;         // along the gorge
                if (u < uMin || u > uMax) {
                    continue;
                }
                double across = Math.min(1.0, Math.abs(u - centre) / halfGap);
                int underside = top - thickness - (int) Math.round(clearance * 0.85 * across * across * across);
                int sample = (int) Math.round(u - uMin);
                // waisted in plan: narrow over the middle, widening into the walls; wavy edges
                double waist = 0.6 + 0.4 * across * across;
                double base = halfLength * waist * (0.85 + 0.3 * (w >= 0 ? wobblePlus[sample] : wobbleMinus[sample]));
                int noiseShift = w >= 0 ? 0 : 29;
                for (int y = underside; y <= top; y++) {
                    double reach = endReach(base, y, top, underside, floor, across, faceNoise[(y - floor + noiseShift) & 63]);
                    if (Math.abs(w) > reach) {
                        continue;
                    }
                    pos.set(origin.getX() + dx, y, origin.getZ() + dz);
                    if (!level.getBlockState(pos).isAir()) {
                        continue;
                    }
                    // the part that leans into a wall (beyond the bridge's own length, or past the wall line) is
                    // only rock that fills in against the wall: it needs the wall right next to it, or it would
                    // stand out of a wall that curves away as a flat slab
                    boolean leaning = Math.abs(w) > endReach(base, y, top, underside, top, 0.0,
                            faceNoise[(y - floor + noiseShift) & 63]) || Math.abs(u - centre) > halfGap;
                    if (leaning && !wallBeside(level, pos, u - centre >= 0 ? cos : -cos, u - centre >= 0 ? sin : -sin)) {
                        continue;
                    }
                    double above = endReach(base, y + 1, top, underside, floor, across,
                            faceNoise[(y + 1 - floor + noiseShift) & 63]);
                    boolean exposedTop = y == top || Math.abs(w) > above;
                    level.setBlock(pos, exposedTop ? config(context).top() : config(context).layerAt(y), 2);
                }
            }
        }
        return true;
    }

    private static RockFormationConfiguration config(FeaturePlaceContext<RockFormationConfiguration> context) {
        return context.config();
    }

    /**
     * How far (along the gorge) the bridge reaches at height y: its base length, the top and bottom edges rounded off
     * over about three blocks, uneven faces, and, near the walls, the lower part reaching further out than the upper,
     * so the end face leans back into the wall instead of standing as a flat cut.
     */
    private static double endReach(double base, int y, int top, int underside, int floor, double across,
                                   double face) {
        if (y > top) {
            return -1.0;
        }
        double reach = base + (face - 0.5) * 2.0;
        double fromTop = top - y;
        if (fromTop < 3.0) {
            reach -= (3.0 - fromTop) * (3.0 - fromTop) * 0.45;      // rounded upper edge
        }
        double fromBottom = y - underside;
        if (fromBottom < 3.0) {
            reach -= (3.0 - fromBottom) * (3.0 - fromBottom) * 0.45; // rounded lower edge
        }
        double depth = (top - y) / (double) Math.max(1, top - floor);
        reach += 9.0 * depth * across * across;                     // leaning back into the wall
        return Math.min(RADIUS, reach);
    }

    /** Whether rock stands within two blocks of pos towards the nearer wall (along the span, at the same height). */
    private static boolean wallBeside(WorldGenLevel level, BlockPos pos, double cos, double sin) {
        for (int step = 1; step <= 2; step++) {
            BlockPos next = BlockPos.containing(pos.getX() + 0.5 + cos * step, pos.getY(), pos.getZ() + 0.5 + sin * step);
            if (!level.getBlockState(next).isAir() && level.getFluidState(next).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Values in [0, 1] that change gently from one entry to the next (random points, blurred three times). */
    private static double[] smoothNoise(RandomSource random, int length) {
        double[] values = new double[length];
        for (int i = 0; i < length; i++) {
            values[i] = random.nextDouble();
        }
        for (int pass = 0; pass < 3; pass++) {
            double[] blurred = new double[length];
            for (int i = 0; i < length; i++) {
                double a = values[Math.max(0, i - 1)];
                double b = values[Math.min(length - 1, i + 1)];
                blurred[i] = (a + 2.0 * values[i] + b) / 4.0;
            }
            values = blurred;
        }
        double min = 1.0;
        double max = 0.0;
        for (double value : values) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        for (int i = 0; i < length; i++) {
            values[i] = max > min ? (values[i] - min) / (max - min) : 0.5;
        }
        return values;
    }

    /** Distance along (cos, sin) to the first column that rises to a wall, or -1 if none is near. */
    private static int wallDistance(WorldGenLevel level, BlockPos origin, int floor, double cos, double sin) {
        for (int d = 2; d <= MAX_HALF_GAP; d++) {
            if (heightAt(level, origin, cos * d, sin * d) >= floor + MIN_WALL) {
                return d;
            }
        }
        return -1;
    }

    private static int heightAt(WorldGenLevel level, BlockPos origin, double dx, double dz) {
        int x = origin.getX() + (int) Math.round(dx);
        int z = origin.getZ() + (int) Math.round(dz);
        return level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
    }
}
