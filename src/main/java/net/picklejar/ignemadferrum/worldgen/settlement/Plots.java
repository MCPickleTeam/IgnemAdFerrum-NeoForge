package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

record Plots(SettlementType type, List<Street> streets, List<YardPlan> yards, List<Strip> strips,
             Optional<Palisade> palisade, Optional<Ruin> ruin) {
    static final int DEEPEST = 64;
    private static final double VERGE = 2.5;
    private static final double SHOULDER = 1.0;
    private static final int PUSH = 8;
    private static final int SKIP = 4;
    private static final int SAMPLES = 6;
    private static final double WHOLE = 0.7;
    private static final int WALK = 24;
    private static final int NONE = -1;
    private static final int AWAY = 12;

    static Plots of(SettlementType type, Map<BuildingType, List<Building>> saved, SettlementType.Size size, Optional<Ruin> ruin,
                    List<Street> streets, Terrain terrain, RandomSource random, int wanted) {
        IntProvider width = size.palisade().map(Palisade.Style::frontage).orElse(type.layout().frontage());
        boolean walled = size.palisade().isPresent();
        List<YardPlan> yards = new ArrayList<>();
        List<Holder<BuildingType>> missing = new ArrayList<>();
        size.required().stream().map(choices -> left(choices, ruin)).filter(choices -> !choices.isEmpty())
                .forEach(choices -> one(choices, random).ifPresent(missing::add));
        double[] cursors = new double[streets.size() * 2];
        while (yards.size() < wanted) {
            int next = NONE;
            for (int i = 0; i < cursors.length; i++) {
                if (cursors[i] < streets.get(i / 2).length() && (next == NONE || rank(streets, cursors, i) < rank(streets, cursors, next))) {
                    next = i;
                }
            }
            if (next == NONE) {
                break;
            }
            int lane = next;
            YardPlan yard = null;
            for (int turn = missing.isEmpty() ? 1 : 0; turn < 2 && yard == null; turn++) {
                Building building = turn == 0 ? Building.of(missing.getFirst(), type.houses(), saved, random)
                        : pick(type, size, ruin, saved, random);
                int wide = width.sample(random);
                int least = building.half() * 2 + SettlementType.ROOM;
                int frontage = building.common() ? least : Math.max(wide, least);
                yard = yard(type, building, streets, terrain, random, yards, lane / 2, lane % 2 * 2 - 1, cursors[lane],
                        frontage, walled);
                if (yard != null && turn == 0) {
                    missing.removeFirst();
                }
            }
            if (yard == null) {
                cursors[next] += SKIP;
                continue;
            }
            yards.add(yard);
            cursors[next] = yard.end();
            if (!walled) {
                cursors[next] += type.layout().spacing().sample(random)
                        + (random.nextFloat() < type.layout().gapChance() ? type.layout().frontage().sample(random) : 0);
            }
        }
        List<Strip> strips = walled ? List.of() : Strip.between(type, streets, yards, random);
        Optional<Palisade> palisade = size.palisade().filter(style -> !yards.isEmpty())
                .map(style -> Palisade.around(style, yards, random.nextLong()));
        for (List<SettlementType.Choice> choices : ruin.isPresent() ? List.<List<SettlementType.Choice>>of() : size.outlying()) {
            one(choices, random).map(chosen -> Building.of(chosen, type.houses(), saved, random))
                    .flatMap(building -> outlying(type, building, streets, terrain, random, yards)).ifPresent(yards::add);
        }
        forsake(type, size, ruin, yards, random);
        return new Plots(type, streets, List.copyOf(yards), strips, palisade, ruin);
    }

    private static List<SettlementType.Choice> left(List<SettlementType.Choice> choices, Optional<Ruin> ruin) {
        return ruin.isEmpty() ? choices : choices.stream().filter(choice -> choice.building().filter(ruin.get()::spares).isEmpty()).toList();
    }

    private static void forsake(SettlementType type, SettlementType.Size size, Optional<Ruin> ruin, List<YardPlan> yards,
                                RandomSource random) {
        RandomSource fate = RandomSource.create(random.nextLong());
        if (ruin.isPresent()) {
            yards.replaceAll(yard -> yard.ruined(ruin.get().decay(fate)));
        } else if (type.ruins().isPresent() && fate.nextFloat() < size.emptyHouse()) {
            List<YardPlan> homes = yards.stream().filter(yard -> !yard.outlying() && !yard.building().common() && yard.building().type()
                    .filter(home -> type.ruins().get().spares(home) || size.required().stream().flatMap(List::stream)
                            .anyMatch(choice -> choice.building().equals(Optional.of(home)))).isEmpty()).toList();
            if (!homes.isEmpty()) {
                YardPlan home = homes.get(fate.nextInt(homes.size()));
                yards.set(yards.indexOf(home), home.ruined(type.ruins().get().decay(fate)));
            }
        }
    }

    private static Optional<Holder<BuildingType>> one(List<SettlementType.Choice> choices, RandomSource random) {
        return choices.get(Building.choose(choices.stream().mapToInt(SettlementType.Choice::weight).toArray(), random)).building();
    }

    private static Optional<YardPlan> outlying(SettlementType type, Building building, List<Street> streets, Terrain terrain,
                                               RandomSource random, List<YardPlan> yards) {
        int frontage = building.half() * 2 + SettlementType.ROOM;
        int first = random.nextInt(streets.size() * 2);
        for (boolean aside : new boolean[]{false, true}) {
            for (int away = AWAY; away + frontage <= type.fields().extent(); away += SKIP) {
                for (int i = 0; i < streets.size() * 2; i++) {
                    int lane = (first + i) % (streets.size() * 2);
                    double used = used(yards, lane / 2);
                    YardPlan yard = used == 0.0 || streets.get(lane / 2).away() > 0.0 != aside ? null : yard(type, building, streets, terrain,
                            random, yards, lane / 2, lane % 2 * 2 - 1, used + away, frontage, true);
                    if (yard != null) {
                        return Optional.of(yard.apart());
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Building pick(SettlementType type, SettlementType.Size size, Optional<Ruin> ruin,
                                 Map<BuildingType, List<Building>> saved, RandomSource random) {
        List<Holder<BuildingType>> fitting = size.buildings().stream().filter(holder -> ruin.isEmpty() || !ruin.get().spares(holder)).toList();
        return fitting.isEmpty() ? Building.plain(type.houses(), random)
                : Building.of(fitting.get(Building.choose(fitting.stream()
                .mapToInt(holder -> holder.value().weight()).toArray(), random)), type.houses(), saved, random);
    }

    private static double rank(List<Street> streets, double[] cursors, int i) {
        return streets.get(i / 2).away() + cursors[i];
    }

    private static double front(SettlementType type) {
        return (type.road().width() + 1) / 2.0 + VERGE;
    }

    private static double near(SettlementType type) {
        return (type.road().width() + 1) / 2.0 + SHOULDER;
    }

    private static YardPlan yard(SettlementType type, Building building, List<Street> streets, Terrain terrain, RandomSource random,
                                 List<YardPlan> others, int street, int side, double start, int frontage, boolean walled) {
        Street along = streets.get(street);
        if (start + frontage > along.length()) {
            return null;
        }
        int at = along.at(start + frontage / 2.0);
        double[] heading = along.heading(at);
        double outX = -heading[1] * side;
        double outZ = heading[0] * side;
        Direction front = Direction.getApproximateNearest(-outX, 0.0, -outZ);
        int closest = Mth.ceil(front(type)) + building.depth() / 2 + 1;
        for (int push = 0; push <= PUSH; push++) {
            int x = Mth.floor(along.points().get(at).x() + outX * (closest + push) + 0.5);
            int z = Mth.floor(along.points().get(at).z() + outZ * (closest + push) + 0.5);
            if (!clear(type, building, streets, x, z, front)) {
                continue;
            }
            Street.Spot spot = Street.nearest(streets, x, z, DEEPEST);
            if (spot == null || spot.street() != street || spot.side() != side || spot.arc() < start || spot.arc() > start + frontage
                    || others.stream().anyMatch(other -> Math.max(Math.abs(other.x() - x), Math.abs(other.z() - z))
                    < other.building().half() + building.half() + SettlementType.ROOM)
                    || terrain.spread(x, z, building.half()) > type.layout().maxSlope()) {
                return null;
            }
            int back = Mth.ceil(spot.distance()) + building.depth() / 2 + type.layout().yard().sample(random);
            int road = along.points().get(at).y();
            int floor = Math.clamp(floor(terrain, building.half(), x, z), road - 1, road + 1);
            int beds = type.gardens().size();
            BlockPos entrance = building.door(front);
            int door = entrance.getZ() * front.getStepX() - entrance.getX() * front.getStepZ();
            int depth = walled || building.common() ? back : Math.max(back, type.layout().depth());
            return new YardPlan(street, side, start, start + frontage, back, depth, building, x, z, floor,
                    front, walk(streets, building.depth(), x - front.getStepZ() * door,
                            z + front.getStepX() * door, front), door, !walled && !building.common() && random.nextFloat() < type.yard().fenceChance()
                            && whole(streets, street, side, start, frontage, depth),
                    random.nextInt(beds), random.nextInt(beds), false, Optional.empty());
        }
        return null;
    }

    private static boolean whole(List<Street> streets, int street, int side, double start, int frontage, int depth) {
        Street along = streets.get(street);
        int kept = 0;
        for (int across = 0; across < SAMPLES; across++) {
            int at = along.at(start + frontage * (across + 0.5) / SAMPLES);
            double[] heading = along.heading(at);
            for (int row = 1; row <= SAMPLES; row++) {
                double out = (double) depth * row / SAMPLES * side;
                Street.Spot spot = Street.nearest(streets, along.points().get(at).x() - heading[1] * out,
                        along.points().get(at).z() + heading[0] * out, DEEPEST);
                if (spot != null && spot.street() == street && spot.side() == side) {
                    kept++;
                }
            }
        }
        return kept >= WHOLE * SAMPLES * SAMPLES;
    }

    private static boolean clear(SettlementType type, Building building, List<Street> streets, int x, int z, Direction front) {
        int wide = building.width() / 2 + 1;
        int deep = building.depth() / 2 + 1;
        for (int across = -1; across <= 1; across++) {
            for (int ahead = -1; ahead <= 1; ahead++) {
                int cornerX = x + front.getStepX() * deep * ahead - front.getStepZ() * wide * across;
                int cornerZ = z + front.getStepZ() * deep * ahead + front.getStepX() * wide * across;
                if (Street.paved(streets, cornerX, cornerZ, front(type))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int floor(Terrain terrain, int half, int x, int z) {
        List<Integer> heights = new ArrayList<>();
        for (int dx = -half; dx <= half; dx += 2) {
            for (int dz = -half; dz <= half; dz += 2) {
                heights.add(terrain.top(x + dx, z + dz));
            }
        }
        Collections.sort(heights);
        return heights.get(heights.size() / 2);
    }

    private static int walk(List<Street> streets, int depth, int x, int z, Direction front) {
        int step = depth / 2 + 1;
        while (step < WALK && !Street.paved(streets, x + front.getStepX() * step,
                z + front.getStepZ() * step, 1.5)) {
            step++;
        }
        return step;
    }

    int homes() {
        return (int) yards.stream().filter(yard -> !yard.outlying()).count();
    }

    boolean ripe(int street, double from, double to) {
        return yards.stream().anyMatch(yard -> yard.outlying() && yard.street() == street && yard.start() < to && yard.end() > from);
    }

    double used(int street) {
        return used(yards, street);
    }

    private static double used(List<YardPlan> yards, int street) {
        return yards.stream().filter(yard -> yard.street() == street && !yard.outlying()).mapToDouble(YardPlan::end).max()
                .stream().map(end -> end + Strip.TAIL).findFirst().orElse(0.0);
    }

    Plots beside(Street path, Building building, Terrain terrain, RandomSource random) {
        List<Street> all = new ArrayList<>(streets);
        all.add(path);
        int frontage = Math.max(type.layout().frontage().sample(random), building.half() * 2 + SettlementType.ROOM);
        int first = random.nextBoolean() ? 1 : -1;
        for (double start = path.length() - frontage - AWAY; start > AWAY; start -= SKIP) {
            for (int side : new int[]{first, -first}) {
                YardPlan yard = yard(type, building, all, terrain, random, yards, all.size() - 1, side, start, frontage, false);
                if (yard != null) {
                    List<YardPlan> more = new ArrayList<>(yards);
                    more.add(yard.apart());
                    return new Plots(type, List.copyOf(all), List.copyOf(more), strips, palisade, ruin);
                }
            }
        }
        return new Plots(type, List.copyOf(all), yards, strips, palisade, ruin);
    }

    Plots along(List<Street> cut) {
        return new Plots(type, cut, yards, strips, palisade, ruin);
    }

    double ground(int x, int z, int natural) {
        YardPlan best = null;
        double least = Double.MAX_VALUE;
        for (YardPlan yard : yards) {
            double away = yard.away(x, z);
            if (away < least) {
                least = away;
                best = yard;
            }
        }
        return best == null ? natural : best.ground(least, natural);
    }

    boolean firm(int x, int z) {
        return yards.stream().anyMatch(yard -> yard.covers(x, z));
    }

    boolean walked(int x, int z) {
        return yards.stream().anyMatch(yard -> yard.walked(x, z, 0));
    }

    boolean trodden(int x, int z) {
        return yards.stream().anyMatch(yard -> yard.covers(x, z) || yard.walked(x, z, 1));
    }

    int[] claim(Lanes lanes, BoundingBox area) {
        int[] owners = new int[lanes.size()];
        Arrays.fill(owners, NONE);
        List<Street> close = close(area);
        for (int index = 0; index < owners.length; index++) {
            Street.Spot spot = Street.nearest(close, lanes.x(index), lanes.z(index), DEEPEST);
            int owner = spot == null ? NONE : owner(spot);
            if (owner == NONE) {
                continue;
            }
            lanes.claim(index, Math.max(SHOULDER, spot.distance()));
            if (lanes.edge(lanes.x(index), lanes.z(index)) >= (owner < yards.size() ? VERGE : SHOULDER)) {
                owners[index] = owner;
            }
        }
        palisade.ifPresent(wall -> wall.claim(lanes));
        return owners;
    }

    List<Street> close(BoundingBox area) {
        BoundingBox around = area.inflatedBy(DEEPEST);
        List<Street> close = new ArrayList<>();
        for (Street street : streets) {
            close.add(street.points().stream().anyMatch(point -> around.intersects(point.x(), point.z(), point.x(),
                    point.z())) ? street : Street.none(0.0));
        }
        return close;
    }

    boolean owns(Street.Spot spot, int x, int z) {
        return owner(spot) != NONE || palisade.isPresent() && palisade.get().takes(x, z);
    }

    boolean owned(List<Street> close, int x, int z) {
        Street.Spot spot = Street.nearest(close, x, z, DEEPEST);
        return spot != null && owner(spot) != NONE || palisade.isPresent() && palisade.get().takes(x, z);
    }

    boolean takes(List<Street> close, int x, int z) {
        return firm(x, z) || Street.paved(close, x, z, near(type)) || owned(close, x, z);
    }

    private int owner(Street.Spot spot) {
        for (int i = 0; i < yards.size(); i++) {
            if (yards.get(i).holds(spot)) {
                return i;
            }
        }
        for (int i = 0; i < strips.size(); i++) {
            if (strips.get(i).holds(spot, type.layout().depth())) {
                return yards.size() + i;
            }
        }
        return NONE;
    }

    void build(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, Lanes lanes, int[] owners,
               Acres acres, BoundingBox area) {
        for (YardPlan yard : yards) {
            yard.build(level, generator, terrain, type, area);
        }
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                int owner = owners[lanes.index(x, z)];
                if (owner == NONE || terrain.wet(x, z) || trodden(x, z)) {
                    continue;
                }
                boolean bed = acres.at(x, z) == Acres.BED;
                if (owner >= yards.size()) {
                    if (!bed) {
                        lawn(level, terrain, ruin, x, z);
                        continue;
                    }
                    Strip strip = strips.get(owner - yards.size());
                    plant(level, generator, terrain, ruin, strip.bed(),
                            acrossX(streets.get(strip.street()), (strip.start() + strip.end()) / 2.0) != strip.turned() ? x : z, x, z);
                    continue;
                }
                YardPlan yard = yards.get(owner);
                Optional<Ruin> fallen = yard.decay().map(Decay::ruin);
                SettlementType.Yard look = look(fallen);
                RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 6, z));
                if (border(owners, lanes, x, z, owner)) {
                    if (yard.fenced() && random.nextFloat() >= look.gaps()) {
                        Fence.raise(level, terrain, random, look.fence(), x, z);
                    }
                    continue;
                }
                double into = lanes.depth(x, z) - yard.back();
                if (bed && into >= 0.0) {
                    boolean near = into < (yard.depth() - yard.back()) / 2.0;
                    plant(level, generator, terrain, fallen, near ? yard.nearBed() : yard.farBed(),
                            yard.front().getAxis() == Direction.Axis.X ? x : z, x, z);
                } else if (yard.shaded(x, z)) {
                    BlockPos ground = Fields.soil(level, terrain, x, z);
                    if (ground != null && look.tree().isPresent() && random.nextFloat() < look.treeChance()) {
                        look.tree().get().value().place(level, generator, random, ground.above());
                    }
                } else if (yard.beside(x, z) && random.nextFloat() < look.propChance()) {
                    BlockPos ground = Fields.soil(level, terrain, x, z);
                    if (ground != null) {
                        level.setBlock(ground.above(), look.props().getState(level, random, ground.above()), 2);
                    }
                } else {
                    lawn(level, terrain, fallen, x, z);
                }
            }
        }
        palisade.ifPresent(wall -> wall.build(level, generator, terrain, lanes, ruin.map(Ruin::gardens).orElse(type.gardens()), ruin, area));
    }

    private SettlementType.Yard look(Optional<Ruin> fallen) {
        return fallen.map(Ruin::yard).orElse(type.yard());
    }

    private void lawn(WorldGenLevel level, Terrain terrain, Optional<Ruin> fallen, int x, int z) {
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 10, z));
        BlockPos ground = random.nextFloat() < look(fallen).lawnChance() ? Fields.soil(level, terrain, x, z) : null;
        if (ground != null) {
            Fields.plant(level, random, look(fallen).lawn(), ground.above());
        }
    }

    private static boolean acrossX(Street street, double arc) {
        double[] heading = street.heading(street.at(arc));
        return Math.abs(heading[0]) <= Math.abs(heading[1]);
    }

    int bed(Street.Spot spot, int x, int z) {
        int owner = owner(spot);
        return owner == NONE || owner < yards.size() && (spot.distance() < yards.get(owner).back() || trodden(x, z))
                ? NONE : owner;
    }

    private void plant(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, Optional<Ruin> fallen, int bed, int across, int x, int z) {
        BlockPos ground = Fields.soil(level, terrain, x, z);
        if (ground != null) {
            Fields.crop(level, generator, RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 9, z)),
                    fallen.map(own -> own.garden(bed)).orElseGet(() -> type.gardens().get(bed)), ground, across);
        }
    }

    private boolean fenced(int owner) {
        return owner < yards.size() && yards.get(owner).fenced();
    }

    private boolean border(int[] owners, Lanes lanes, int x, int z, int owner) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int next = owners[lanes.index(x + dx, z + dz)];
                if (next < owner || next > owner && !fenced(next)) {
                    return true;
                }
            }
        }
        return false;
    }
}
