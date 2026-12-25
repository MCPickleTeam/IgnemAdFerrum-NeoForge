package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

record Building(int width, int depth, int door, Optional<Holder<BuildingType>> type, List<Room> rooms, Optional<Model> model, Optional<Layout> layout) {
    private static final int UPDATE = 18;

    record Model(BuildingType.Saved entry, StructureTemplate template, BlockPos entrance, Direction facing) {
    }

    static Building plain(List<House> houses, RandomSource random) {
        House.Look look = House.Look.of(House.fit(houses, Optional.empty(), random), random);
        BuildingType.Body body = look.house().bodies().getRandomOrThrow(random);
        return new Building(body.width(), body.depth(), 0, Optional.empty(), List.of(new Room(BuildingType.Frame.CLOSED, true, 0, 0,
                body, Optional.empty(), List.of(), look, look.roof(), Optional.empty(), Optional.empty(), Optional.empty())), Optional.empty(), Optional.empty());
    }

    static Building of(Holder<BuildingType> holder, List<House> houses, Map<BuildingType, List<Building>> saved,
                       RandomSource random) {
        List<Building> ready = saved.getOrDefault(holder.value(), List.of());
        Optional<Layout> drawn = ready.isEmpty() ? holder.value().layouts().getRandom(random).map(layout -> layout.built(random)) : Optional.empty();
        if (drawn.isPresent()) {
            return new Building(drawn.get().width() | 1, drawn.get().depth() | 1, 0, Optional.of(holder), List.of(), Optional.empty(), drawn);
        }
        return ready.isEmpty() ? assemble(holder, houses, random)
                : ready.get(choose(ready.stream().mapToInt(found -> found.model().orElseThrow().entry().weight()).toArray(), random));
    }

    static int choose(int[] weights, RandomSource random) {
        int choice = random.nextInt(IntStream.of(weights).sum());
        int next = 0;
        while (choice >= weights[next]) {
            choice -= weights[next++];
        }
        return next;
    }

    private static Building assemble(Holder<BuildingType> holder, List<House> houses, RandomSource random) {
        BuildingType type = holder.value();
        House.Look look = House.Look.of(House.fit(houses, Optional.of(holder), random), random);
        BuildingType.Body body = type.bodies().getRandom(random).orElseGet(() -> look.house().bodies().getRandomOrThrow(random));
        int[] sides = new int[2];
        int behind = 0;
        boolean closed = type.frame() == BuildingType.Frame.CLOSED;
        boolean[] walled = {closed, closed, closed};
        boolean left = random.nextBoolean() || look.chimney().isPresent();
        List<BuildingType.Module> modules = type.modules().stream().filter(module -> random.nextFloat() < module.chance()).toList();
        int[] place = new int[modules.size()];
        boolean[] lefts = new boolean[modules.size()];
        for (int i = 0; i < place.length; i++) {
            BuildingType.Module module = modules.get(i);
            int way = module.behind() ? 2 : left ? 0 : 1;
            int stacked = module.behind() ? behind : sides[way];
            boolean walls = module.frame() == BuildingType.Frame.CLOSED;
            int shared = walls && walled[way] && module.gap() == 0 ? 1 : 0;
            walled[way] = walls;
            place[i] = stacked + module.gap() - shared;
            lefts[i] = left;
            if (module.behind()) {
                behind = place[i] + module.size().depth();
            } else {
                sides[left ? 0 : 1] = place[i] + module.size().width();
                left = !left;
            }
        }
        int width = (sides[0] + body.width() + sides[1]) | 1;
        int depth = (body.depth() + behind) | 1;
        int middle = -(width / 2) + sides[0] + body.width() / 2;
        int row = depth / 2 - body.depth() / 2;
        List<Room> rooms = new ArrayList<>();
        for (int i = 0; i < place.length; i++) {
            BuildingType.Module module = modules.get(i);
            Optional<BlockStateProvider> sunken = House.Extra.pick(module.sunken(), random);
            BuildingType.Body size = sunken.isEmpty() ? module.size()
                    : new BuildingType.Body(module.size().width(), module.size().depth(), module.size().height() + 1);
            int side = module.behind() ? middle : middle + (lefts[i] ? -1 : 1) * (body.width() / 2 + 1 + place[i] + size.width() / 2);
            int forward = module.behind() ? row - body.depth() / 2 - 1 - place[i] - size.depth() / 2 : row;
            House.Roof roof = module.roof().orElse(look.roof().shaped(module.frame() == BuildingType.Frame.TOWER ? House.Shape.HIP
                    : module.behind() ? House.Shape.ACROSS : House.Shape.ALONG));
            rooms.add(new Room(module.frame(), false, side, forward, size, module.floor(), module.contents(), look, roof, Optional.empty(),
                    module.bedding(), sunken));
        }
        boolean annexed = modules.stream().anyMatch(module -> module.behind() && module.gap() == 0 && module.frame() == BuildingType.Frame.CLOSED);
        Optional<BuildingType.Cellar> cellar = type.cellar().filter(found -> !annexed && found.fits(body, look.roof().shape())
                && random.nextFloat() < found.chance());
        rooms.add(new Room(type.frame(), type.frame() == BuildingType.Frame.CLOSED, middle, row, body, type.paving(), type.contents(), look, look.roof(),
                cellar, type.bedding(), Optional.empty()));
        return new Building(width, depth, middle, Optional.of(holder), List.copyOf(rooms), Optional.empty(), Optional.empty());
    }

    static List<Building> load(Holder<BuildingType> holder, StructureTemplateManager templates) {
        List<Building> loaded = new ArrayList<>();
        for (BuildingType.Saved entry : holder.value().structures()) {
            Optional<StructureTemplate> template = templates.get(entry.structure());
            Optional<StructureTemplate.JigsawBlockInfo> entrance = template.flatMap(found -> found.getJigsaws(BlockPos.ZERO, Rotation.NONE)
                    .stream().filter(jigsaw -> jigsaw.name().equals(entry.entrance())
                            && JigsawBlock.getFrontFacing(jigsaw.info().state()).getAxis().isHorizontal()).findFirst());
            if (entrance.isEmpty()) {
                IgnemAdFerrum.LOGGER.error("Settlement building " + entry.structure() + " is skipped: " + (template.isEmpty()
                        ? "there is no such structure" : "it has no sideways jigsaw named " + entry.entrance()));
                continue;
            }
            Direction facing = JigsawBlock.getFrontFacing(entrance.get().info().state());
            Vec3i size = template.get().getSize();
            boolean along = facing.getAxis() == Direction.Axis.X;
            loaded.add(new Building(along ? size.getZ() : size.getX(), along ? size.getX() : size.getZ(), 0, Optional.of(holder),
                    List.of(), Optional.of(new Model(entry, template.get(), entrance.get().info().pos(), facing)), Optional.empty()));
        }
        return List.copyOf(loaded);
    }

    Optional<BuildingType.Wheel> wheel() {
        return model.isPresent() ? Optional.empty() : type.flatMap(holder -> holder.value().wheel());
    }

    boolean common() {
        return type.filter(holder -> holder.value().common()).isPresent();
    }

    Optional<BlockStateProvider> paving() {
        return type.flatMap(holder -> holder.value().paving());
    }

    int half() {
        return Math.max(width, depth) / 2;
    }

    private static Rotation rotation(Model model, Direction front) {
        for (Rotation rotation : Rotation.values()) {
            if (rotation.rotate(model.facing()) == front) {
                return rotation;
            }
        }
        return Rotation.NONE;
    }

    private static BlockPos origin(Model model, Rotation rotation, int x, int floor, int z) {
        BoundingBox box = model.template().getBoundingBox(new StructurePlaceSettings().setRotation(rotation), BlockPos.ZERO);
        return new BlockPos(x - box.getXSpan() / 2 - box.minX(), floor - model.entrance().getY(),
                z - box.getZSpan() / 2 - box.minZ());
    }

    BlockPos door(Direction front) {
        return model.map(found -> {
            Rotation rotation = rotation(found, front);
            return StructureTemplate.calculateRelativePosition(new StructurePlaceSettings().setRotation(rotation), found.entrance())
                    .offset(origin(found, rotation, 0, 0, 0));
        }).orElse(BlockPos.ZERO.relative(front, depth / 2).relative(front.getClockWise(), door));
    }

    void place(WorldGenLevel level, Model found, int x, int floor, int z, Direction front, BoundingBox area) {
        Rotation rotation = rotation(found, front);
        BlockPos origin = origin(found, rotation, x, floor, z);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setKnownShape(true)
                .setFinalizeEntities(true).setBoundingBox(new BoundingBox(area.minX(), level.getMinY(), area.minZ(),
                        area.maxX(), level.getMaxY(), area.maxZ()))
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).addProcessor(JigsawReplacementProcessor.INSTANCE);
        found.entry().processors().ifPresent(list -> list.value().list().forEach(settings::addProcessor));
        found.template().placeInWorld(level, origin, origin, settings,
                RandomSource.create(level.getSeed() ^ Mth.getSeed(area.minX() ^ x, 2, area.minZ() ^ z)), UPDATE);
    }
}
