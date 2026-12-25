package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

record Camp(Layout layout, BlockPos front, Direction inward) {
    private static final int TRIES = 8;
    private static final int TRY_STEP = 9;
    private static final int PUSH = 6;
    private static final int UNEVEN = 2;
    private static final int BLEND = 4;
    private static final int LOOK = 4;
    private static final double VERGE = 1.0;

    record Style(int spacing, float chance, int clear, WeightedList<Layout> layouts) {
        static final Codec<Style> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(64, 8192).fieldOf("spacing").forGetter(Style::spacing),
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Style::chance),
                Codec.intRange(0, 256).fieldOf("clear").forGetter(Style::clear),
                WeightedList.nonEmptyCodec(Layout.CODEC).fieldOf("layouts").forGetter(Style::layouts)
        ).apply(instance, Style::new));

        int reach() {
            return layouts.unwrap().stream().mapToInt(layout -> layout.value().width() + layout.value().depth()).max().orElse(0)
                    + PUSH + BLEND;
        }

        List<Camp> along(Trail trail, RoadStyle road, Terrain terrain, long seed, Predicate<Camp> lonely) {
            List<Camp> found = new ArrayList<>();
            Router.Point start = trail.points().getFirst();
            for (int slot = 0; slot * spacing < trail.points().size(); slot++) {
                RandomSource random = RandomSource.create(seed ^ Mth.getSeed(start.x(), 60 + slot, start.z()));
                if (random.nextFloat() >= chance) {
                    continue;
                }
                Layout layout = layouts.getRandomOrThrow(random).built(random);
                int at = slot * spacing + random.nextInt(spacing);
                boolean left = random.nextBoolean();
                for (int attempt = 0; attempt < TRIES * 2; attempt++) {
                    Optional<Camp> camp = beside(trail, road, terrain, layout, at + attempt / 2 * TRY_STEP, left == (attempt % 2 == 0))
                            .filter(lonely);
                    if (camp.isPresent()) {
                        found.add(camp.get());
                        break;
                    }
                }
            }
            return List.copyOf(found);
        }

        private static Optional<Camp> beside(Trail trail, RoadStyle road, Terrain terrain, Layout layout, int at, boolean left) {
            List<Router.Point> points = trail.points();
            if (at < LOOK || at + LOOK >= points.size()) {
                return Optional.empty();
            }
            Router.Point point = points.get(at);
            int aheadX = points.get(at + LOOK).x() - points.get(at - LOOK).x();
            int aheadZ = points.get(at + LOOK).z() - points.get(at - LOOK).z();
            Direction inward = Direction.getApproximateNearest(left ? aheadZ : -aheadZ, 0.0, left ? -aheadX : aheadX);
            double least = road.width() / 2.0 + VERGE;
            int around = layout.width() + layout.depth() + PUSH;
            List<Router.Point> close = points.subList(Math.max(0, at - around * 2), Math.min(points.size(), at + around * 2));
            for (int push = Mth.ceil(least); push <= Mth.ceil(least) + PUSH; push++) {
                Camp camp = new Camp(layout, new BlockPos(point.x(), point.y(), point.z()).relative(inward, push), inward);
                if (camp.cells().stream().noneMatch(cell -> close.stream()
                        .anyMatch(near -> Math.hypot(near.x() - cell.getX(), near.z() - cell.getZ()) < least))) {
                    return camp.cells().stream().allMatch(cell -> !terrain.wet(cell.getX(), cell.getZ())
                            && Math.abs(terrain.top(cell.getX(), cell.getZ()) - point.y()) <= UNEVEN) ? Optional.of(camp) : Optional.empty();
                }
            }
            return Optional.empty();
        }
    }

    private BlockPos cell(int side, int deep) {
        return front.relative(inward.getClockWise(), side - layout.width() / 2).relative(inward, deep);
    }

    private List<BlockPos> cells() {
        List<BlockPos> cells = new ArrayList<>();
        for (int side = 0; side < layout.width(); side++) {
            for (int deep = 0; deep < layout.depth(); deep++) {
                cells.add(cell(side, deep));
            }
        }
        return cells;
    }

    private double away(int x, int z) {
        BlockPos one = cell(0, 0);
        BlockPos other = cell(layout.width() - 1, layout.depth() - 1);
        int outX = Math.max(Math.min(one.getX(), other.getX()) - x, x - Math.max(one.getX(), other.getX()));
        int outZ = Math.max(Math.min(one.getZ(), other.getZ()) - z, z - Math.max(one.getZ(), other.getZ()));
        return Math.hypot(Math.max(0, outX), Math.max(0, outZ));
    }

    boolean near(int x, int z, int reach) {
        return away(x, z) <= reach;
    }

    boolean touches(BoundingBox area) {
        BoundingBox own = BoundingBox.fromCorners(cell(0, 0), cell(layout.width() - 1, layout.depth() - 1)).inflatedBy(BLEND + Lanes.PAD);
        return own.intersects(area.minX(), area.minZ(), area.maxX(), area.maxZ());
    }

    double ground(int x, int z, double natural) {
        return Mth.lerp(Terrain.ease(1.0 - away(x, z) / (BLEND + 1)), natural, front.getY());
    }

    void build(WorldGenLevel level, Terrain terrain, BoundingBox area) {
        for (int side = 0; side < layout.width(); side++) {
            for (int deep = 0; deep < layout.depth(); deep++) {
                BlockPos cell = cell(side, deep);
                if (cell.getX() < area.minX() || cell.getX() > area.maxX() || cell.getZ() < area.minZ() || cell.getZ() > area.maxZ()) {
                    continue;
                }
                layout.column(level, cell.atY(terrain.found(level, cell.getX(), cell.getZ())), side, deep, inward);
            }
        }
    }
}
