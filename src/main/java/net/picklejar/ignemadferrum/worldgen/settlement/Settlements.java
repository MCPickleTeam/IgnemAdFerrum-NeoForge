package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapData;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapRuntime;
import net.picklejar.ignemadferrum.worldgen.TerrumbraSurfaceChunkGenerator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

public final class Settlements {
    private static final Map<RandomState, Settlements> WORLDS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int ROAD_STEP = 16;
    private static final int BRIDGE_GROWTH = 3;
    private static final int KEEP = 6;
    private static final int LANE_STEP = 8;
    private static final int LANE_TRIES = 24;
    private static final double LANE_WAIT = 0.3;
    private static final int LANE_LEAST = 45;
    private static final int LANE_ROOM = 44;
    private static final double LANE_TURN = 0.45;
    private static final int CACHE = 512;
    private static final int VERGE = 2;
    private static final int NAMESAKES = 8000;
    private static final int TURNS = 8;

    private final ChunkGenerator generator;
    private final RandomState randomState;
    private static final int JETTY_STEP = 8;

    private final long seed;
    private final Terrain terrain;
    private final Map<BuildingType, List<Building>> buildings = new IdentityHashMap<>();
    private final Map<Identifier, SettlementType> types;
    private final int reach;
    private final int widest;
    private final int crowd;
    private final int sown;
    private final Map<Cell, Optional<Site>> candidates = cache(CACHE * 32);
    private final Map<BlockPos, Boolean> settled = cache(CACHE * 8);
    private final Map<Link, Optional<Trail>> roads = cache(CACHE);
    private final Map<Link, List<Camp>> camps = cache(CACHE);
    private final Map<BlockPos, Boolean> apart = cache(CACHE);
    private final Map<BlockPos, Plan> plans = cache(CACHE);
    private final Map<BlockPos, List<String>> titles = cache(CACHE);

    public record Site(SettlementType type, SettlementType.Size size, BlockPos centre, long rank, boolean abandoned) {
        private static final String ABANDONED = "_abandoned";

        public Identifier name() {
            return abandoned ? size.name().withSuffix(ABANDONED) : size.name();
        }

        Optional<Ruin> ruin() {
            return abandoned ? type.ruins() : Optional.empty();
        }

        double distance(Site other) {
            return distance(other.centre.getX(), other.centre.getZ());
        }

        public double distance(int x, int z) {
            return Math.hypot(centre.getX() - x, centre.getZ() - z);
        }

        private boolean yields(Site other) {
            return rank < other.rank && distance(other) < size.radius() + other.size.radius()
                    + Math.max(type.placement().gap(), other.type.placement().gap());
        }
    }

    public record Road(Site from, Site to, Trail trail) {
        private static final int LINE_STEP = 24;

        public int[] line() {
            List<Router.Point> points = trail.points();
            int parts = Math.max(1, points.size() / LINE_STEP);
            int[] line = new int[(parts + 1) * 2];
            for (int i = 0; i <= parts; i++) {
                Router.Point point = points.get((points.size() - 1) * i / parts);
                line[i * 2] = point.x();
                line[i * 2 + 1] = point.z();
            }
            return line;
        }

        public boolean crosses(Predicate<ChunkPos> chunks) {
            ChunkPos last = null;
            for (Router.Point point : trail.points()) {
                ChunkPos chunk = new ChunkPos(point.x() >> 4, point.z() >> 4);
                if (!chunk.equals(last) && chunks.test(chunk)) {
                    return true;
                }
                last = chunk;
            }
            return false;
        }
    }

    record Plan(List<Trail> paths, Plots plots, Fields fields, List<Signs.Post> posts, List<Jetty> jetties) {
    }

    private record Cell(Identifier type, int x, int z) {
    }

    private record Link(BlockPos from, BlockPos to) {
    }

    private Settlements(StructureTemplateManager templates, RegistryAccess registries, ChunkGenerator generator,
                                  RandomState randomState, long seed) {
        this.generator = generator;
        this.randomState = randomState;
        this.seed = seed;
        this.terrain = new Terrain(randomState, generator.getSeaLevel());
        Map<Identifier, SettlementType> found = new TreeMap<>();
        if (generator instanceof TerrumbraSurfaceChunkGenerator) {
            registries.lookupOrThrow(SettlementType.REGISTRY).entrySet()
                    .forEach(entry -> found.put(entry.getKey().identifier(), entry.getValue()));
        }
        this.types = found;
        registries.lookupOrThrow(BuildingType.REGISTRY).listElements()
                .forEach(holder -> buildings.put(holder.value(), Building.load(holder, templates)));
        this.reach = found.values().stream().mapToInt(SettlementType::roadReach).max().orElse(0);
        this.sown = found.values().stream().mapToInt(type -> type.outskirts()).max().orElse(0);
        this.widest = found.values().stream().mapToInt(SettlementType::widest).max().orElse(0);
        this.crowd = widest * 2 + found.values().stream().mapToInt(type -> type.placement().gap()).max().orElse(0);
    }

    private static <K, V> Map<K, V> cache(int limit) {
        return Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > limit;
            }
        });
    }

    private static <K, V> V remember(Map<K, V> cache, K key, Supplier<V> value) {
        V known = cache.get(key);
        if (known == null) {
            known = value.get();
            cache.put(key, known);
        }
        return known;
    }

    public static Settlements of(ServerLevel level) {
        return of(level.getServer().getStructureManager(), level.registryAccess(), level.getChunkSource().getGenerator(),
                level.getChunkSource().randomState(), level.getSeed());
    }

    static Settlements of(StructureTemplateManager templates, RegistryAccess registries, ChunkGenerator generator,
                                  RandomState randomState, long seed) {
        return WORLDS.computeIfAbsent(randomState, state -> new Settlements(templates, registries, generator, state, seed));
    }

    public Terrain terrain() {
        return terrain;
    }

    private Optional<Site> candidate(Identifier id, SettlementType type, int cellX, int cellZ) {
        return remember(candidates, new Cell(id, cellX, cellZ), () -> {
            RandomSource random = RandomSource.create(seed ^ Mth.getSeed(cellX, id.toString().hashCode(), cellZ));
            int spacing = type.placement().spacing();
            int x = cellX * spacing + random.nextInt(spacing);
            int z = cellZ * spacing + random.nextInt(spacing);
            if (random.nextFloat() >= type.placement().chance() || !type.biomes().contains(
                    generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                            QuartPos.fromBlock(generator.getSeaLevel()), QuartPos.fromBlock(z), randomState.sampler()))) {
                return Optional.empty();
            }
            SettlementType.Size size = size(type, random);
            return terrain.spread(x, z, size.radius() / 3) > type.layout().maxSlope() * 3 ? Optional.empty()
                    : Optional.of(new Site(type, size, new BlockPos(x, terrain.top(x, z), z), random.nextLong(),
                    random.nextFloat() < size.abandoned()));
        });
    }

    private static SettlementType.Size size(SettlementType type, RandomSource random) {
        int choice = random.nextInt(type.sizes().stream().mapToInt(SettlementType.Size::weight).sum());
        int index = 0;
        while (choice >= type.sizes().get(index).weight()) {
            choice -= type.sizes().get(index).weight();
            index++;
        }
        return type.sizes().get(index);
    }

    private boolean settled(Site site) {
        int x = site.centre().getX();
        int z = site.centre().getZ();
        return remember(settled, site.centre(), () -> candidates(x - crowd, z - crowd, x + crowd, z + crowd).stream()
                .noneMatch(site::yields));
    }

    public List<Site> near(int x, int z, int distance) {
        List<Site> found = within(x - distance, z - distance, x + distance, z + distance);
        found.removeIf(site -> site.distance(x, z) > distance);
        found.sort(Comparator.comparingDouble((Site site) -> site.distance(x, z)).thenComparing(Site::centre));
        return found;
    }

    public List<Site> visited(int x, int z) {
        List<Site> found = near(x, z, widest);
        found.removeIf(site -> site.distance(x, z) > site.size().radius());
        return found;
    }

    public List<Site> all() {
        TerrumbraMapData map = TerrumbraMapRuntime.current().map();
        int originX = map.descriptor().originX();
        int originZ = map.descriptor().originZ();
        return types.isEmpty() ? List.of() : within(originX, originZ,
                originX + map.width() * map.descriptor().blocksPerPixel(),
                originZ + map.height() * map.descriptor().blocksPerPixel());
    }

    private List<Site> within(int minX, int minZ, int maxX, int maxZ) {
        List<Site> found = candidates(minX, minZ, maxX, maxZ);
        found.removeIf(site -> !settled(site));
        return found;
    }

    private List<Site> candidates(int minX, int minZ, int maxX, int maxZ) {
        List<Site> found = new ArrayList<>();
        types.forEach((id, type) -> {
            int size = type.placement().spacing();
            for (int cellX = Math.floorDiv(minX, size); cellX <= Math.floorDiv(maxX, size); cellX++) {
                for (int cellZ = Math.floorDiv(minZ, size); cellZ <= Math.floorDiv(maxZ, size); cellZ++) {
                    candidate(id, type, cellX, cellZ).ifPresent(found::add);
                }
            }
        });
        return found;
    }

    public List<Site> neighbours(Site site) {
        List<Site> around = near(site.centre().getX(), site.centre().getZ(), reach);
        List<Site> linked = new ArrayList<>();
        for (Site other : around) {
            double distance = site.distance(other);
            if (other.equals(site) || distance > Math.min(site.type().roadReach(), other.type().roadReach())) {
                continue;
            }
            boolean detour = around.stream().anyMatch(third -> !third.equals(site) && !third.equals(other)
                    && site.distance(third) < distance && other.distance(third) < distance);
            if (!detour) {
                linked.add(other);
            }
        }
        return linked;
    }

    public List<Road> roads(Site site) {
        List<Road> found = new ArrayList<>();
        for (Site other : neighbours(site)) {
            road(site, other).ifPresent(trail -> found.add(site.centre().compareTo(other.centre()) < 0
                    ? new Road(site, other, trail) : new Road(other, site, trail)));
        }
        return found;
    }

    private static int longest(RoadStyle style) {
        return style.bridge().longest() * Math.min(BRIDGE_GROWTH, TerrumbraMapRuntime.current().map().descriptor().size());
    }

    private static int roadStep(double distance) {
        return Mth.clamp((int) (distance / 40.0), ROAD_STEP, ROAD_STEP * 3);
    }

    private Optional<Trail> road(Site a, Site b) {
        boolean ordered = a.centre().compareTo(b.centre()) < 0;
        Site from = ordered ? a : b;
        Site to = ordered ? b : a;
        return remember(roads, new Link(from.centre(), to.centre()), () -> {
            RoadStyle style = from.type().road();
            return Optional.ofNullable(Router.route(terrain, seed, from.centre().getX(), from.centre().getZ(),
                    to.centre().getX(), to.centre().getZ(), roadStep(from.distance(to)), style.winding(), longest(style),
                    terrain.deckY())).map(points -> Trail.of(points, style, terrain));
        });
    }

    private Stream<Camp> camps(Road road, Predicate<Camp> close) {
        return remember(camps, new Link(road.from().centre(), road.to().centre()), () -> road.from().type().road().camps()
                .map(style -> style.along(road.trail(), road.from().type().road(), terrain, seed, camp -> secluded(style, camp)))
                .orElse(List.of())).stream().filter(close).filter(camp -> apart(road, camp));
    }

    private boolean secluded(Camp.Style style, Camp camp) {
        int x = camp.front().getX();
        int z = camp.front().getZ();
        return near(x, z, widest + sown + style.clear()).stream()
                .noneMatch(site -> site.distance(x, z) <= site.size().radius() + site.type().outskirts() + style.clear());
    }

    private boolean apart(Road road, Camp camp) {
        int x = camp.front().getX();
        int z = camp.front().getZ();
        int around = road.from().type().road().camps().map(Camp.Style::reach).orElse(0);
        return remember(apart, camp.front(), () -> roadsIn(x - around, z - around, x + around, z + around).stream()
                .noneMatch(other -> !(other.from().centre().equals(road.from().centre()) && other.to().centre().equals(road.to().centre()))
                        && other.trail().passes(x, z, around)));
    }

    private static double closeness(Road road, Router.Point point) {
        return road.from().type().road().roadside().map(side -> Math.max(
                closeness(road.from(), point, side.reach()), closeness(road.to(), point, side.reach()))).orElse(0.0);
    }

    private static double closeness(Site site, Router.Point point, int reach) {
        double out = site.distance(point.x(), point.z()) - site.size().radius();
        return site.abandoned() ? 0.0 : Math.clamp(1.0 - out / Math.max(1, reach), 0.0, 1.0);
    }

    private static double kept(Site site, Router.Point point) {
        return site.ruin().filter(ruin -> site.distance(point.x(), point.z()) <= site.size().radius()).map(Ruin::paths).orElse(1.0F);
    }

    void build(WorldGenLevel level, BoundingBox area) {
        Lanes lanes = new Lanes(area);
        List<Road> roads = roadsIn(area.minX(), area.minZ(), area.maxX(), area.maxZ());
        List<Camp> rests = roads.stream().flatMap(road -> camps(road, camp -> camp.touches(area))).toList();
        List<Trail.Pass> passes = new ArrayList<>();
        for (Road road : roads) {
            passes.add(road.trail().measure(road.from().type().road(), lanes, seed, point -> closeness(road, point),
                    point -> Math.min(kept(road.from(), point), kept(road.to(), point)), false));
        }
        int x = area.getCenter().getX();
        int z = area.getCenter().getZ();
        int margin = area.getXSpan() + Plots.DEEPEST;
        List<Site> here = near(x, z, widest + margin + sown);
        here.removeIf(site -> site.distance(x, z) > site.size().radius() + margin + site.type().outskirts());
        for (Site site : here) {
            for (Trail path : plan(site).paths()) {
                if (path.box().intersects(area.minX(), area.minZ(), area.maxX(), area.maxZ())) {
                    passes.add(path.measure(site.type().road(), lanes, seed, point -> 0.0, point -> kept(site, point), true));
                }
            }
        }
        lanes.shape(level, terrain, new Lanes.Ground() {
            @Override
            public double at(int x, int z, int natural) {
                double ground = natural;
                for (Site site : here) {
                    double own = plan(site).plots().ground(x, z, natural);
                    ground = own == natural ? ground : own;
                }
                for (Camp camp : rests) {
                    ground = camp.ground(x, z, ground);
                }
                return ground;
            }

            @Override
            public boolean firm(int x, int z) {
                return here.stream().anyMatch(site -> plan(site).plots().firm(x, z)) || rests.stream().anyMatch(camp -> camp.near(x, z, 0));
            }
        });
        lanes.survey(level, terrain);
        passes.reversed().forEach(pass -> pass.pave(level, terrain, lanes));
        List<int[]> owners = here.stream().map(site -> plan(site).plots().claim(lanes, area)).toList();
        for (Site site : here) {
            plan(site).fields().sow(level, generator, terrain, lanes, area);
        }
        for (int i = 0; i < here.size(); i++) {
            Plan plan = plan(here.get(i));
            plan.plots().build(level, generator, terrain, lanes, owners.get(i), plan.fields().acres(terrain), area);
            for (Jetty jetty : plan.jetties()) {
                jetty.build(level, generator, terrain, here.get(i).type(), area);
            }
        }
        rests.forEach(camp -> camp.build(level, terrain, area));
        roads.stream().findFirst().flatMap(road -> road.from().type().road().roadside())
                .ifPresent(style -> roadside(level, style, lanes, area, here));
        passes.forEach(pass -> pass.sides(level, generator, terrain, lanes, (sideX, sideZ) -> !trodden(here, sideX, sideZ)
                && rests.stream().noneMatch(camp -> camp.near(sideX, sideZ, Trail.SHOULDER))));
        for (Site site : here) {
            named(site).ifPresent(names -> site.type().signs().raise(level, terrain, area, plan(site).posts(), names.value().board(words(site))));
        }
        for (int blockX = area.minX(); blockX <= area.maxX(); blockX++) {
            for (int blockZ = area.minZ(); blockZ <= area.maxZ(); blockZ++) {
                step(level, lanes, passes, here, blockX, blockZ);
            }
        }
    }

    private static int tread(Lanes lanes, List<Trail.Pass> passes, List<Site> here, int x, int z, Function<Site, Plan> plans) {
        int most = passes.stream().mapToInt(pass -> pass.tread(lanes, x, z)).max().orElse(Trail.NONE);
        return most == Trail.NONE && here.stream().anyMatch(site -> plans.apply(site).plots().walked(x, z)) ? lanes.top(x, z) : most;
    }

    private void step(WorldGenLevel level, Lanes lanes, List<Trail.Pass> passes, List<Site> here, int x, int z) {
        int own = tread(lanes, passes, here, x, z, this::plan);
        if (own == Trail.NONE || own != lanes.top(x, z)) {
            return;
        }
        BlockPos ground = new BlockPos(x, own, z);
        if (Direction.Plane.HORIZONTAL.stream().noneMatch(side -> tread(lanes, passes, here, x + side.getStepX(), z + side.getStepZ(),
                this::plan) == own + 1) || !level.getBlockState(ground.above()).isAir() || !level.getBlockState(ground).blocksMotion()) {
            return;
        }
        RoadStyle style = passes.isEmpty() ? here.getFirst().type().road() : passes.getFirst().style();
        style.step().ifPresent(blocks -> {
            level.setBlock(ground.above(), blocks.getState(level, RandomSource.create(seed ^ Mth.getSeed(x, 12, z)), ground.above()), 2);
            if (!level.getBlockState(ground).canSurvive(level, ground)) {
                level.setBlock(ground, Blocks.DIRT.defaultBlockState(), 2);
            }
        });
    }

    private void roadside(WorldGenLevel level, RoadStyle.Roadside style, Lanes lanes, BoundingBox area,
                          List<Site> here) {
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                long part = lanes.stretch(x, z);
                if (part == 0L || !lanes.verge(x, z) || terrain.wet(x, z) || lanes.claimed(x, z) || trodden(here, x, z)) {
                    continue;
                }
                RandomSource random = RandomSource.create(seed ^ Mth.getSeed(x, 4, z));
                if (RandomSource.create(part).nextFloat() < style.fenceChance()) {
                    Fence.raise(level, terrain, random, style.fence(), x, z);
                } else if (random.nextFloat() < style.propChance()) {
                    BlockPos pos = new BlockPos(x, terrain.found(level, x, z) + 1, z);
                    level.setBlock(pos, style.props().getState(level, random, pos), 2);
                }
            }
        }
    }

    private boolean trodden(List<Site> here, int x, int z) {
        return here.stream().anyMatch(site -> plan(site).plots().trodden(x, z));
    }

    public List<Road> roadsIn(int minX, int minZ, int maxX, int maxZ) {
        List<Road> found = new ArrayList<>();
        if (reach == 0) {
            return found;
        }
        int margin = Mth.ceil(reach + Router.margin(reach)) + ROAD_STEP * 3;
        for (Site from : within(minX - margin, minZ - margin, maxX + margin, maxZ + margin)) {
            for (Site to : neighbours(from)) {
                if (from.centre().compareTo(to.centre()) >= 0) {
                    continue;
                }
                int side = Mth.ceil(Router.margin(from.distance(to))) + ROAD_STEP * 3;
                if (BoundingBox.fromCorners(from.centre(), to.centre()).inflatedBy(side)
                        .intersects(minX, minZ, maxX, maxZ)) {
                    road(from, to).filter(trail -> trail.box().intersects(minX, minZ, maxX, maxZ))
                            .ifPresent(trail -> found.add(new Road(from, to, trail)));
                }
            }
        }
        return found;
    }

    Plan plan(Site site) {
        return remember(plans, site.centre(), () -> draw(site));
    }

    public int yards(Site site) {
        return plan(site).plots().yards().size();
    }

    private record Branch(Trail path, int street, int parent, double at) {
    }

    private Plan draw(Site site) {
        SettlementType type = site.type();
        int centreX = site.centre().getX();
        int centreZ = site.centre().getZ();
        RandomSource random = RandomSource.create(seed ^ Mth.getSeed(centreX, site.name().toString().hashCode(), centreZ));
        List<Street> streets = new ArrayList<>();
        for (Road road : roads(site)) {
            List<Router.Point> points = road.trail().points();
            streets.add(street(site, road.from().equals(site) ? points : points.reversed(), 0.0));
        }
        List<Branch> branches = new ArrayList<>();
        if (streets.isEmpty()) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int length = site.size().radius();
            List<Router.Point> route = Router.route(terrain, seed, centreX, centreZ,
                    centreX + Mth.floor(Math.cos(angle) * length), centreZ + Mth.floor(Math.sin(angle) * length),
                    ROAD_STEP, type.road().winding(), longest(type.road()), terrain.deckY());
            if (route != null) {
                Trail path = Trail.of(route, type.road(), terrain);
                branches.add(new Branch(path, 0, 0, 0.0));
                streets.add(street(site, path.points(), 0.0));
            }
        }
        int wanted = site.size().yards().sample(random);
        for (int lane = 0; lane < site.size().lanes(); lane++) {
            lane(site, streets, branches, random);
        }
        long plotSeed = random.nextLong();
        Plots plots = Plots.of(type, buildings, site.size(), site.ruin(), List.copyOf(streets), terrain, RandomSource.create(plotSeed), wanted);
        for (int lane = site.size().lanes(); lane < site.size().mostLanes() && plots.homes() < wanted; lane++) {
            lane(site, streets, branches, random);
            plots = Plots.of(type, buildings, site.size(), site.ruin(), List.copyOf(streets), terrain, RandomSource.create(plotSeed), wanted);
        }
        double[] used = new double[streets.size()];
        for (int i = 0; i < used.length; i++) {
            used[i] = plots.used(i);
        }
        List<Trail> paths = new ArrayList<>();
        for (Branch branch : branches.reversed()) {
            int street = branch.street();
            streets.set(street, streets.get(street).cut(used[street]));
            if (!streets.get(street).points().isEmpty()) {
                used[branch.parent()] = Math.max(used[branch.parent()], branch.at());
                paths.add(branch.path().cut(streets.get(street).points().size(), type.road(), terrain));
            }
        }
        plots = plots.along(List.copyOf(streets));
        List<Signs.Post> posts = posts(site, streets, plots);
        List<Jetty> jetties = new ArrayList<>();
        for (Jetty.Style style : site.abandoned() ? List.<Jetty.Style>of() : type.waterside()) {
            if (style.sizes().isPresent() && !style.sizes().get().contains(site.name())) {
                continue;
            }
            Plots taken = plots;
            Optional<Jetty> jetty = Jetty.find(style, terrain, seed, type, ways(site, streets), (x, z) -> taken.owned(taken.streets(), x, z)
                    || jetties.stream().anyMatch(other -> other.near(x, z)), random);
            if (jetty.isPresent()) {
                jetties.add(jetty.get());
                paths.add(jetty.get().path());
                if (style.home().isPresent()) {
                    plots = plots.beside(Street.of(jetty.get().path().points(), 0.0),
                            Building.of(style.home().get(), type.houses(), buildings, random), terrain, random);
                }
            }
        }
        return new Plan(List.copyOf(paths), plots, Fields.of(type, seed, site, plots), posts, List.copyOf(jetties));
    }

    private List<Router.Point> ways(Site site, List<Street> streets) {
        List<Router.Point> points = new ArrayList<>();
        for (Street street : streets) {
            for (int i = 0; i < street.points().size(); i += JETTY_STEP) {
                points.add(street.points().get(i));
            }
        }
        for (Road road : roads(site)) {
            List<Router.Point> trail = road.trail().points();
            for (int i = 0; i < trail.size(); i += JETTY_STEP) {
                if (site.distance(trail.get(i).x(), trail.get(i).z()) <= site.size().radius()) {
                    points.add(trail.get(i));
                }
            }
        }
        points.removeIf(point -> Router.spans(terrain, point));
        return points;
    }

    private List<Signs.Post> posts(Site site, List<Street> streets, Plots plots) {
        List<Signs.Post> posts = new ArrayList<>();
        if (named(site).isEmpty()) {
            return posts;
        }
        double beside = site.type().road().width() / 2.0 + VERGE;
        for (int i = 0; i < streets.size(); i++) {
            Street street = streets.get(i);
            double used = plots.used(i);
            if (used <= 0.0 || street.away() > 0.0) {
                continue;
            }
            for (double along = used + VERGE; along < street.length(); along += VERGE) {
                int at = street.at(along);
                double[] heading = street.heading(at);
                int x = Mth.floor(street.points().get(at).x() + heading[1] * beside);
                int z = Mth.floor(street.points().get(at).z() - heading[0] * beside);
                if (!terrain.wet(x, z) && !plots.owned(streets, x, z)
                        && !Street.paved(streets, x, z, site.type().road().width() / 2.0 + 1.0)) {
                    posts.add(new Signs.Post(x, z, Direction.getApproximateNearest(heading[0], 0.0, heading[1])));
                    break;
                }
            }
        }
        return List.copyOf(posts);
    }

    private static Optional<Holder<NameBank>> named(Site site) {
        return site.size().names().filter(names -> !site.abandoned());
    }

    public Optional<Component> title(Site site) {
        return named(site).map(names -> names.value().spell(words(site)));
    }

    private List<String> words(Site site) {
        return remember(titles, site.centre(), () -> {
            List<List<String>> around = near(site.centre().getX(), site.centre().getZ(), NAMESAKES).stream()
                    .filter(other -> !other.equals(site)).flatMap(other -> name(other, 0).stream()).toList();
            int turn = 0;
            while (turn < TURNS && around.contains(name(site, turn).orElseThrow())) {
                turn++;
            }
            return name(site, turn).orElseThrow();
        });
    }

    private Optional<List<String>> name(Site site, int turn) {
        return named(site).map(names -> names.value().pick(
                RandomSource.create(seed ^ Mth.getSeed(site.centre().getX(), 40 + turn, site.centre().getZ()))));
    }

    private boolean takes(Road road, int x, int z, int reach) {
        return road.trail().passes(x, z, reach) || camps(road, camp -> camp.near(x, z, reach)).findAny().isPresent();
    }

    public boolean onRoad(int x, int z, int reach) {
        return roadsIn(x - reach, z - reach, x + reach, z + reach).stream().anyMatch(road -> takes(road, x, z, reach))
                || near(x, z, widest + sown + reach).stream()
                .filter(site -> site.distance(x, z) <= site.size().radius() + site.type().outskirts() + reach)
                .anyMatch(site -> plan(site).paths().stream().anyMatch(path -> path.passes(x, z, reach)));
    }

    public boolean keeps(int x, int z, int radius) {
        int reach = radius + KEEP;
        if (roadsIn(x - reach, z - reach, x + reach, z + reach).stream().anyMatch(road -> takes(road, x, z, reach))) {
            return true;
        }
        for (Site site : near(x, z, widest + sown + reach)) {
            if (site.distance(x, z) > site.size().radius() + site.type().outskirts() + reach) {
                continue;
            }
            Plan plan = plan(site);
            if (plan.jetties().stream().anyMatch(jetty -> jetty.takes(x, z, reach))) {
                return true;
            }
            List<Street> close = plan.plots().close(new BoundingBox(x - reach, 0, z - reach, x + reach, 0, z + reach));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (plan.plots().takes(close, x + dx * radius, z + dz * radius)
                            || plan.fields().grows(terrain, x + dx * radius, z + dz * radius)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void lane(Site site, List<Street> streets, List<Branch> branches, RandomSource random) {
        for (int attempt = 0; attempt < LANE_TRIES && !streets.isEmpty(); attempt++) {
            int parent = random.nextInt(streets.size());
            Street main = streets.get(parent);
            if (main.points().isEmpty()) {
                continue;
            }
            int at = main.at(main.length() * (0.2 + 0.45 * random.nextDouble()));
            double[] heading = main.heading(at);
            double angle = Math.atan2(heading[1], heading[0]) + (random.nextBoolean() ? 1.0 : -1.0)
                    * (Math.PI / 2.0 + LANE_TURN * (random.nextDouble() * 2.0 - 1.0));
            double length = Math.max(LANE_LEAST, site.size().radius() * (0.4 + 0.3 * random.nextDouble()));
            Router.Point from = main.points().get(at);
            int toX = from.x() + Mth.floor(Math.cos(angle) * length);
            int toZ = from.z() + Mth.floor(Math.sin(angle) * length);
            if (site.distance(toX, toZ) > site.size().radius() || Street.nearest(streets, toX, toZ, LANE_ROOM) != null) {
                continue;
            }
            List<Router.Point> route = Router.route(terrain, seed, from.x(), from.z(), toX, toZ, LANE_STEP,
                    site.type().road().winding(), longest(site.type().road()), terrain.deckY());
            if (route == null || route.stream().anyMatch(point -> Math.hypot(point.x() - from.x(), point.z() - from.z())
                    > LANE_ROOM && Street.nearest(streets, point.x(), point.z(), LANE_ROOM * 0.75) != null)) {
                continue;
            }
            Trail path = Trail.of(route, site.type().road(), terrain);
            branches.add(new Branch(path, streets.size(), parent, main.arc()[at]));
            streets.add(street(site, path.points(), main.away() + main.arc()[at] * LANE_WAIT));
            return;
        }
    }

    private static Street street(Site site, List<Router.Point> outward, double away) {
        int end = 0;
        while (end < outward.size() && site.distance(outward.get(end).x(), outward.get(end).z()) <= site.size().radius()) {
            end++;
        }
        return Street.of(outward.subList(0, end), away);
    }
}
