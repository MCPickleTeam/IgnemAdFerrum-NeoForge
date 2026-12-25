package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

record Palisade(Style style, List<double[]> hull, double middleX, double middleZ, int beds, long seed) {
    private static final double BREACH = 5.0;
    private static final double GATE = 0.8;
    private static final double POST = 2.2;
    private static final int DITCH = 2;
    private static final int BED = 16;
    private static final double BED_GAP = 0.8;
    private static final double ROAD_GAP = 1.3;

    static Palisade around(Style style, List<YardPlan> yards, long seed) {
        List<double[]> corners = new ArrayList<>();
        for (YardPlan yard : yards) {
            int half = yard.building().half() + 1;
            for (int side = 0; side < 4; side++) {
                corners.add(new double[]{yard.x() + (side % 2 * 2 - 1) * half, yard.z() + (side / 2 * 2 - 1) * half});
            }
        }
        List<double[]> hull = hull(corners);
        double perimeter = 0.0;
        for (int i = 0; i < hull.size(); i++) {
            double[] next = hull.get((i + 1) % hull.size());
            perimeter += Math.hypot(next[0] - hull.get(i)[0], next[1] - hull.get(i)[1]);
        }
        return new Palisade(style, hull, hull.stream().mapToDouble(at -> at[0]).average().orElse(0.0),
                hull.stream().mapToDouble(at -> at[1]).average().orElse(0.0),
                Math.max(4, (int) ((perimeter + style.margin() * Mth.TWO_PI) / BED)), seed);
    }

    private static List<double[]> hull(List<double[]> points) {
        List<double[]> sorted = new ArrayList<>(points);
        sorted.sort(Comparator.<double[]>comparingDouble(at -> at[0]).thenComparingDouble(at -> at[1]));
        List<double[]> hull = new ArrayList<>();
        for (int pass = 0; pass < 2; pass++) {
            int base = hull.size();
            for (double[] at : pass == 0 ? sorted : sorted.reversed()) {
                while (hull.size() >= base + 2 && turn(hull.get(hull.size() - 2), hull.getLast(), at) <= 0.0) {
                    hull.removeLast();
                }
                hull.add(at);
            }
            hull.removeLast();
        }
        return hull;
    }

    private static double turn(double[] a, double[] b, double[] c) {
        return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
    }

    private double out(int x, int z) {
        double[] at = {x, z};
        double best = Double.MAX_VALUE;
        boolean inside = true;
        for (int i = 0; i < hull.size(); i++) {
            double[] a = hull.get(i);
            double[] b = hull.get((i + 1) % hull.size());
            inside &= turn(a, b, at) >= 0.0;
            double dx = b[0] - a[0];
            double dz = b[1] - a[1];
            double t = Math.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / Math.max(1.0E-6, dx * dx + dz * dz), 0.0, 1.0);
            best = Math.min(best, Math.hypot(a[0] + dx * t - x, a[1] + dz * t - z));
        }
        return inside ? 0.0 : best;
    }

    private boolean rim(int x, int z) {
        if (out(x, z) > style.margin()) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (out(x + dx, z + dz) > style.margin()) {
                    return true;
                }
            }
        }
        return false;
    }

    private double bed(int x, int z) {
        return (Math.atan2(z - middleZ, x - middleX) / (Math.PI * 2.0) + 0.5) * beds;
    }

    private RandomSource random(int bed) {
        return RandomSource.create(seed ^ Mth.getSeed(bed, 7, beds));
    }

    private boolean sown(int x, int z, double out) {
        return out > style.margin() + DITCH && out <= style.margin() + DITCH + style.garden()
                && random(Mth.floor(bed(x, z)) % beds).nextFloat() < style.gardenChance();
    }

    int skirt() {
        return style.margin() + DITCH + style.garden();
    }

    boolean takes(int x, int z) {
        double out = out(x, z);
        return out <= style.margin() + DITCH || sown(x, z, out);
    }

    void claim(Lanes lanes) {
        for (int index = 0; index < lanes.size(); index++) {
            if (takes(lanes.x(index), lanes.z(index))) {
                lanes.claim(index, Math.max(1.0, lanes.depth(lanes.x(index), lanes.z(index))));
            }
        }
    }

    void build(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, Lanes lanes, List<Fields.Crop> gardens,
               Optional<Ruin> ruin, BoundingBox area) {
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                if (terrain.wet(x, z)) {
                    continue;
                }
                RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 8, z));
                double out = out(x, z);
                if (rim(x, z)) {
                    wall(level, terrain, random, ruin, x, z, lanes.edge(x, z));
                } else if (lanes.edge(x, z) >= ROAD_GAP && sown(x, z, out)) {
                    garden(level, generator, terrain, random, gardens, x, z);
                }
            }
        }
    }

    private void wall(WorldGenLevel level, Terrain terrain, RandomSource random, Optional<Ruin> ruin, int x, int z,
                      double road) {
        if (ruin.isPresent() && road <= GATE) {
            return;
        }
        double wear = ruin.isEmpty() ? 1.0 : Ruin.wear(level.getSeed(), x / BREACH, z / BREACH);
        double breach = ruin.map(Ruin::breach).orElse(0.0F);
        int lost = ruin.isEmpty() ? 0 : wear < breach ? style.height() - random.nextInt(2) : random.nextInt(2);
        int ground = terrain.found(level, x, z);
        int top = ground + style.height() - lost + (road <= POST ? 1 : 0);
        for (int y = road <= GATE ? top : ground + 1; y <= top; y++) {
            BlockPos pos = new BlockPos(x, y, z);
            level.setBlock(pos, style.wall().getState(level, random, pos), 2);
        }
    }

    private void garden(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, RandomSource random,
                        List<Fields.Crop> gardens, int x, int z) {
        double at = bed(x, z);
        double share = at - Math.floor(at);
        double width = Math.hypot(x - middleX, z - middleZ) * Math.PI * 2.0 / beds;
        BlockPos ground = Fields.soil(level, terrain, x, z);
        if (ground == null || Math.min(share, 1.0 - share) * width < BED_GAP) {
            return;
        }
        RandomSource own = random(Mth.floor(at) % beds);
        own.nextFloat();
        Fields.crop(level, generator, random, gardens.get(own.nextInt(gardens.size())), ground,
                Mth.floor(own.nextBoolean() ? at * width : out(x, z)));
    }

    public record Style(IntProvider frontage, int margin, int height, BlockStateProvider wall, int garden,
                        float gardenChance) {
        static final Codec<Style> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                IntProviders.codec(8, 128).fieldOf("frontage").forGetter(Style::frontage),
                Codec.intRange(2, 16).fieldOf("margin").forGetter(Style::margin),
                Codec.intRange(1, 8).fieldOf("height").forGetter(Style::height),
                BlockStateProvider.CODEC.fieldOf("wall").forGetter(Style::wall),
                Codec.intRange(0, 32).fieldOf("garden").forGetter(Style::garden),
                Codec.floatRange(0.0F, 1.0F).fieldOf("garden_chance").forGetter(Style::gardenChance)
        ).apply(instance, Style::new));
    }
}
