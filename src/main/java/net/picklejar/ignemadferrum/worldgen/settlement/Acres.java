package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

record Acres(BoundingBox box, short[] ground, List<Parcel> parcels) {
    static final int NONE = 0;
    static final int TRACK = 1;
    static final int HEDGE = 2;
    static final int BLOOM = 3;
    static final int BED = 4;
    static final int FIRST = 5;
    private static final int PLOT = -1;
    private static final int WILD = 0;
    private static final double SIDE = 1.0;
    private static final double DIAGONAL = 1.41;
    private static final double CORNER = 5.0;
    private static final double NARROW = 7.0;
    private static final double NARROW_BED = 3.5;
    private static final int LEAST_BED = 80;
    private static final double VERGE = 0.8;
    private static final int PROBE = 12;
    private static final double WAVE = 26.0;

    record Parcel(int crop, boolean acrossX) {
    }

    private record Key(int street, int side, boolean behind, int index) {
    }

    int at(int x, int z) {
        return box.minX() <= x && x <= box.maxX() && box.minZ() <= z && z <= box.maxZ()
                ? ground[(x - box.minX()) * box.getZSpan() + z - box.minZ()] : NONE;
    }

    static Acres survey(SettlementType type, long seed, Plots plots, Terrain terrain) {
        Fields.Style style = type.fields();
        double[] used = new double[plots.streets().size()];
        double beyond = plots.palisade().map(Palisade::skirt).orElse(0);
        BoundingBox box = null;
        for (int i = 0; i < used.length; i++) {
            Street street = plots.streets().get(i);
            used[i] = plots.used(i) == 0.0 ? 0.0 : Math.min(street.length(), plots.used(i));
            for (Router.Point point : used[i] == 0.0 ? List.<Router.Point>of() : street.points()) {
                BoundingBox here = new BoundingBox(point.x(), 0, point.z(), point.x(), 0, point.z());
                box = box == null ? here : BoundingBox.encapsulating(box, here);
            }
        }
        if (box == null) {
            return new Acres(new BoundingBox(0, 0, 0, 0, 0, 0), new short[1], List.of());
        }
        box = box.inflatedBy(style.reach() + 2);
        int sizeZ = box.getZSpan();
        int[] land = new int[box.getXSpan() * sizeZ];
        int[] beds = new int[land.length];
        boolean[] road = road(type, plots, box);
        Map<Key, Integer> keys = new HashMap<>();
        List<Parcel> parcels = new ArrayList<>();
        for (int i = 0; i < land.length; i++) {
            int x = box.minX() + i / sizeZ;
            int z = box.minZ() + i % sizeZ;
            Street.Spot spot = road[i] ? null : Street.nearest(plots.streets(), x, z, style.reach());
            if (spot == null) {
                continue;
            }
            if (plots.owns(spot, x, z)) {
                land[i] = PLOT;
                beds[i] = plots.bed(spot, x, z) + 1;
                continue;
            }
            double end = used[spot.street()];
            double length = plots.streets().get(spot.street()).length();
            double sway = style.sway() * GradientNoise.sample(seed, x / WAVE, z / WAVE);
            boolean behind = spot.arc() < end && beyond == 0.0;
            double from = behind ? 0.0 : beyond == 0.0 ? end : 0.0;
            double to = behind ? end : Math.min(length, end + beyond + style.extent());
            if (end == 0.0 || spot.arc() >= Math.min(to + (behind ? 0.0 : sway), length - 0.01) || behind != spot.distance() > type.layout().depth()
                    || spot.distance() > type.layout().depth() + (behind ? style.depth() : 0) + sway) {
                continue;
            }
            int count = Math.max(1, (int) Math.round((to - from) / style.width()));
            int index = Mth.clamp((int) Math.floor((spot.arc() + sway - from) / (to - from) * count), 0, count - 1);
            land[i] = keys.computeIfAbsent(new Key(spot.street(), spot.side(), behind, index), key -> {
                parcels.add(parcel(style, seed, plots, terrain, key, from + (to - from) * (index + 0.5) / count,
                        type.layout().depth(), !key.behind() && plots.ripe(key.street(), from + (to - from) * index / count,
                        from + (to - from) * (index + 1) / count)));
                return parcels.size();
            });
        }
        merge(land, sizeZ, parcels, style.smallest());
        trim(land, sizeZ, NARROW, style.smallest() / 2);
        trim(beds, sizeZ, NARROW_BED, LEAST_BED);
        short[] ground = outline(land, road, sizeZ, style);
        for (int i = 0; i < ground.length; i++) {
            ground[i] = beds[i] > WILD ? BED : ground[i];
        }
        return new Acres(box, ground, List.copyOf(parcels));
    }

    private static boolean[] road(SettlementType type, Plots plots, BoundingBox box) {
        boolean[] road = new boolean[box.getXSpan() * box.getZSpan()];
        double half = (type.road().width() + 1) / 2.0 + VERGE;
        int reach = Mth.ceil(half);
        for (Street street : plots.streets()) {
            for (Router.Point point : street.points()) {
                for (int dx = -reach; dx <= reach; dx++) {
                    for (int dz = -reach; dz <= reach; dz++) {
                        int x = point.x() + dx;
                        int z = point.z() + dz;
                        if (Math.hypot(dx, dz) <= half && x >= box.minX() && x <= box.maxX() && z >= box.minZ()
                                && z <= box.maxZ()) {
                            road[(x - box.minX()) * box.getZSpan() + z - box.minZ()] = true;
                        }
                    }
                }
            }
        }
        return road;
    }

    private static Parcel parcel(Fields.Style style, long seed, Plots plots, Terrain terrain, Key key, double arc,
                                 int depth, boolean ripe) {
        RandomSource random = RandomSource.create(seed ^ Mth.getSeed(key.street() * 2 + (key.side() + 1) / 2, key.index(),
                key.behind() ? 1 : 0));
        Street street = plots.streets().get(key.street());
        int at = street.at(arc);
        double[] heading = street.heading(at);
        double out = key.behind() ? depth + style.depth() / 2.0 : depth / 2.0;
        int x = Mth.floor(street.points().get(at).x() - heading[1] * key.side() * out);
        int z = Mth.floor(street.points().get(at).z() + heading[0] * key.side() * out);
        boolean sown = (random.nextFloat() < style.chance() || ripe) && terrain.spread(x, z, PROBE) <= style.maxSlope();
        List<Fields.Crop> fit = style.crops().stream().filter(crop -> ripe ? crop.grain() : key.behind() || crop.tree().isEmpty()).toList();
        int choice = random.nextInt(fit.stream().mapToInt(Fields.Crop::weight).sum());
        int next = 0;
        while (choice >= fit.get(next).weight()) {
            choice -= fit.get(next).weight();
            next++;
        }
        int crop = style.crops().indexOf(fit.get(next));
        return new Parcel(sown ? crop : -1, Math.abs(heading[0]) > Math.abs(heading[1]) == random.nextBoolean());
    }

    private static List<int[]> pieces(int[] land, int[] part, int sizeZ) {
        Arrays.fill(part, -1);
        List<int[]> found = new ArrayList<>();
        int[] queue = new int[land.length];
        for (int start = 0; start < land.length; start++) {
            if (land[start] <= WILD || part[start] >= 0) {
                continue;
            }
            int count = 0;
            queue[count++] = start;
            part[start] = found.size();
            for (int next = 0; next < count; next++) {
                for (Direction way : Direction.Plane.HORIZONTAL) {
                    int beside = beside(land.length, sizeZ, queue[next], way.getStepX(), way.getStepZ());
                    if (beside >= 0 && part[beside] < 0 && land[beside] == land[start]) {
                        part[beside] = found.size();
                        queue[count++] = beside;
                    }
                }
            }
            found.add(Arrays.copyOf(queue, count));
        }
        return found;
    }

    private static void merge(int[] land, int sizeZ, List<Parcel> parcels, int smallest) {
        int[] part = new int[land.length];
        List<int[]> found = pieces(land, part, sizeZ);
        int[] label = new int[found.size()];
        for (int i = 0; i < label.length; i++) {
            int parcel = land[found.get(i)[0]];
            label[i] = found.get(i).length >= smallest && parcels.get(parcel - 1).crop() >= 0 ? parcel : WILD;
        }
        int[] joined = label.clone();
        for (int i = 0; i < label.length; i++) {
            if (found.get(i).length >= smallest) {
                continue;
            }
            Map<Integer, Integer> touching = new TreeMap<>();
            for (int cell : found.get(i)) {
                for (Direction way : Direction.Plane.HORIZONTAL) {
                    int beside = beside(land.length, sizeZ, cell, way.getStepX(), way.getStepZ());
                    if (beside >= 0 && part[beside] >= 0 && label[part[beside]] != WILD) {
                        touching.merge(label[part[beside]], 1, Integer::sum);
                    }
                }
            }
            joined[i] = touching.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(WILD);
        }
        for (int i = 0; i < land.length; i++) {
            land[i] = part[i] >= 0 ? joined[part[i]] : land[i];
        }
    }

    private static void trim(int[] land, int sizeZ, double radius, int least) {
        double[] edge = new double[land.length];
        Arrays.fill(edge, Double.MAX_VALUE);
        for (int i = 0; i < land.length; i++) {
            for (Direction way : Direction.Plane.HORIZONTAL) {
                int beside = beside(land.length, sizeZ, i, way.getStepX(), way.getStepZ());
                if (beside < 0 || land[beside] != land[i]) {
                    edge[i] = SIDE;
                }
            }
        }
        spread(edge, land, sizeZ);
        double[] core = new double[land.length];
        for (int i = 0; i < land.length; i++) {
            core[i] = land[i] > WILD && edge[i] >= radius ? 0.0 : Double.MAX_VALUE;
        }
        spread(core, land, sizeZ);
        for (int i = 0; i < land.length; i++) {
            land[i] = land[i] > WILD && core[i] >= radius ? WILD : land[i];
        }
        for (int[] piece : pieces(land, new int[land.length], sizeZ)) {
            for (int cell : piece.length < least ? piece : new int[0]) {
                land[cell] = WILD;
            }
        }
    }

    private static int beside(int size, int sizeZ, int cell, int dx, int dz) {
        int z = cell % sizeZ + dz;
        int beside = cell + dx * sizeZ + dz;
        return z < 0 || z >= sizeZ || beside < 0 || beside >= size ? -1 : beside;
    }

    private static short[] outline(int[] land, boolean[] road, int sizeZ, Fields.Style style) {
        double[] track = new double[land.length];
        double[] hedge = new double[land.length];
        Arrays.fill(track, Double.MAX_VALUE);
        Arrays.fill(hedge, Double.MAX_VALUE);
        for (int i = 0; i < land.length; i++) {
            if (land[i] <= WILD) {
                continue;
            }
            for (Direction way : Direction.Plane.HORIZONTAL) {
                int beside = beside(land.length, sizeZ, i, way.getStepX(), way.getStepZ());
                if (beside < 0 || land[beside] == WILD || road[beside]) {
                    hedge[i] = SIDE;
                } else if (land[beside] != land[i]) {
                    track[i] = SIDE;
                }
            }
        }
        spread(track, land, sizeZ);
        spread(hedge, land, sizeZ);
        double[] edge = new double[land.length];
        for (int i = 0; i < land.length; i++) {
            boolean inner = land[i] > WILD && track[i] > style.trackWidth() / 2.0 && hedge[i] > style.hedge().width();
            edge[i] = inner ? Double.MAX_VALUE : 0.0;
        }
        spread(edge, null, sizeZ);
        double[] core = new double[land.length];
        for (int i = 0; i < land.length; i++) {
            core[i] = edge[i] > CORNER && edge[i] < Double.MAX_VALUE ? 0.0 : Double.MAX_VALUE;
        }
        spread(core, null, sizeZ);
        short[] ground = new short[land.length];
        for (int i = 0; i < land.length; i++) {
            if (land[i] <= WILD) {
                continue;
            }
            if (edge[i] > 0.0) {
                ground[i] = (short) (core[i] < CORNER ? FIRST + land[i] - 1 : NONE);
            } else {
                ground[i] = (short) (hedge[i] > style.hedge().width() ? TRACK : hedge[i] < DIAGONAL + SIDE ? HEDGE : BLOOM);
            }
        }
        return ground;
    }

    private static void spread(double[] distance, int[] land, int sizeZ) {
        for (int pass = 0; pass < 2; pass++) {
            int way = pass == 0 ? -1 : 1;
            for (int step = 0; step < distance.length; step++) {
                int i = pass == 0 ? step : distance.length - 1 - step;
                reach(distance, land, sizeZ, i, 0, way, SIDE);
                reach(distance, land, sizeZ, i, way, 0, SIDE);
                reach(distance, land, sizeZ, i, way, -1, DIAGONAL);
                reach(distance, land, sizeZ, i, way, 1, DIAGONAL);
            }
        }
    }

    private static void reach(double[] distance, int[] land, int sizeZ, int cell, int dx, int dz, double step) {
        int from = beside(distance.length, sizeZ, cell, dx, dz);
        if (from >= 0 && distance[from] < Double.MAX_VALUE && (land == null || land[from] == land[cell])) {
            distance[cell] = Math.min(distance[cell], distance[from] + step);
        }
    }
}
