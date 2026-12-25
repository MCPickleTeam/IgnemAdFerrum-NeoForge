package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

record Decay(Ruin ruin, double severity) {
    private static final double PATCH = 4.5;
    private static final int LOW = 2;
    private static final int ABOVE = 5;
    private static final int JOINED = 2;

    private record Cell(Room room, int side, int forward, boolean rim, double worn) {
        boolean collapses() {
            return room.frame() == BuildingType.Frame.CLOSED || room.frame() == BuildingType.Frame.OPEN;
        }

        boolean bears() {
            return room.frame() == BuildingType.Frame.CLOSED ? rim : room.frame() == BuildingType.Frame.OPEN && room.corner(side, forward);
        }
    }

    private static final class Plan {
        final int wide;
        final int deep;
        final Cell[] cells;
        final boolean[] fallen;

        Plan(int wide, int deep) {
            this.wide = wide;
            this.deep = deep;
            this.cells = new Cell[(wide * 2 + 1) * (deep * 2 + 1)];
            this.fallen = new boolean[cells.length];
        }

        int index(int side, int forward) {
            return Math.abs(side) > wide || Math.abs(forward) > deep ? -1 : (side + wide) * (deep * 2 + 1) + forward + deep;
        }

        Cell at(int side, int forward) {
            int index = index(side, forward);
            return index < 0 ? null : cells[index];
        }

        boolean fallen(int side, int forward) {
            int index = index(side, forward);
            return index >= 0 && fallen[index];
        }
    }

    private Plan plan(long seed, YardPlan yard) {
        Building building = yard.building();
        Plan plan = new Plan(building.width() / 2, building.depth() / 2);
        for (int side = -plan.wide; side <= plan.wide; side++) {
            for (int forward = -plan.deep; forward <= plan.deep; forward++) {
                int index = plan.index(side, forward);
                Room room = holder(building.rooms(), side, forward);
                if (room == null) {
                    continue;
                }
                BlockPos at = yard.at(side, forward);
                double wear = Ruin.wear(seed, at.getX() / PATCH, at.getZ() / PATCH);
                plan.cells[index] = new Cell(room, side, forward, room.edge(side, forward), wear < severity ? 1.0 - wear / severity : 0.0);
                plan.fallen[index] = wear < severity && (plan.cells[index].collapses() || room.frame() == BuildingType.Frame.PEN);
            }
        }
        do {
            undermine(plan);
            settle(plan);
        } while (snap(plan));
        return plan;
    }

    private static void undermine(Plan plan) {
        for (Cell cell : plan.cells) {
            if (cell != null && !cell.rim() && cell.room().frame() == BuildingType.Frame.CLOSED && Direction.Plane.HORIZONTAL.stream().anyMatch(way -> {
                Cell beside = plan.at(cell.side() + way.getStepX(), cell.forward() + way.getStepZ());
                return beside != null && beside.rim() && plan.fallen(beside.side(), beside.forward());
            })) {
                plan.fallen[plan.index(cell.side(), cell.forward())] = true;
            }
        }
    }

    private static boolean snap(Plan plan) {
        boolean snapped = false;
        for (int index = 0; index < plan.cells.length; index++) {
            Cell cell = plan.cells[index];
            if (cell == null || plan.fallen[index] || !cell.collapses()) {
                continue;
            }
            long joined = Direction.Plane.HORIZONTAL.stream().filter(way -> {
                Cell beside = plan.at(cell.side() + way.getStepX(), cell.forward() + way.getStepZ());
                return beside != null && !plan.fallen(beside.side(), beside.forward());
            }).count();
            if (joined < JOINED) {
                plan.fallen[index] = true;
                snapped = true;
            }
        }
        return snapped;
    }

    private static Room holder(List<Room> rooms, int side, int forward) {
        for (Room room : rooms.reversed()) {
            if (room.holds(side, forward)) {
                return room;
            }
        }
        return null;
    }

    private static void settle(Plan plan) {
        boolean[] held = new boolean[plan.cells.length];
        Deque<Cell> queue = new ArrayDeque<>();
        for (int index = 0; index < held.length; index++) {
            Cell cell = plan.cells[index];
            if (cell != null && !plan.fallen[index] && cell.bears()) {
                held[index] = true;
                queue.add(cell);
            }
        }
        while (!queue.isEmpty()) {
            Cell cell = queue.remove();
            for (Direction way : Direction.Plane.HORIZONTAL) {
                int next = plan.index(cell.side() + way.getStepX(), cell.forward() + way.getStepZ());
                if (next >= 0 && !held[next] && !plan.fallen[next] && plan.cells[next] != null && plan.cells[next].collapses()) {
                    held[next] = true;
                    queue.add(plan.cells[next]);
                }
            }
        }
        for (int index = 0; index < held.length; index++) {
            plan.fallen[index] |= plan.cells[index] != null && plan.cells[index].collapses() && !held[index];
        }
    }

    void crumble(WorldGenLevel level, ChunkGenerator generator, YardPlan yard, BoundingBox area) {
        if (yard.building().rooms().isEmpty()) {
            return;
        }
        Plan plan = plan(level.getSeed(), yard);
        for (int side = -plan.wide - Room.EAVES; side <= plan.wide + Room.EAVES; side++) {
            for (int forward = -plan.deep - Room.EAVES; forward <= plan.deep + Room.EAVES; forward++) {
                BlockPos ground = yard.at(side, forward);
                if (inside(area, ground)) {
                    column(level, plan, yard, ground, side, forward);
                }
            }
        }
        for (int side = -plan.wide - Room.EAVES; side <= plan.wide + Room.EAVES; side++) {
            for (int forward = -plan.deep - Room.EAVES; forward <= plan.deep + Room.EAVES; forward++) {
                BlockPos ground = yard.at(side, forward);
                if (inside(area, ground) && plan.at(side, forward) == null) {
                    RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(ground.getX(), 32, ground.getZ()));
                    ruin.growth().filter(growth -> random.nextFloat() < growth.chance())
                            .ifPresent(growth -> growth.feature().value().place(level, generator, random, ground.above()));
                }
            }
        }
    }

    private static boolean inside(BoundingBox area, BlockPos pos) {
        return pos.getX() >= area.minX() && pos.getX() <= area.maxX() && pos.getZ() >= area.minZ() && pos.getZ() <= area.maxZ();
    }

    private void column(WorldGenLevel level, Plan plan, YardPlan yard, BlockPos at, int side, int forward) {
        Cell own = plan.at(side, forward);
        boolean eaves = own == null;
        Cell cell = eaves ? beside(plan, yard, side, forward) : own;
        if (cell == null) {
            return;
        }
        BlockPos ground = at.atY(cell.room().floor(yard));
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(ground.getX(), 31, ground.getZ()));
        boolean closed = random.nextFloat() < ruin.doors();
        int top = cell.room().size().height() + Math.max(cell.room().size().width(), cell.room().size().depth()) / 2 + ABOVE;
        for (int up = 1; up <= top; up++) {
            BlockPos pos = ground.above(up);
            BlockState state = level.getBlockState(pos);
            boolean leaf = state.is(BlockTags.DOORS) || eaves && state.is(BlockTags.TRAPDOORS);
            if (ruin.gone().contains(state.typeHolder()) || leaf && !closed) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            } else if (state.is(BlockTags.DOORS)) {
                level.setBlock(pos, state.trySetValue(BlockStateProperties.OPEN, true), 2);
            } else if (state.getOptionalValue(BlockStateProperties.LIT).orElse(false)) {
                level.setBlock(pos, state.setValue(BlockStateProperties.LIT, false), 2);
            }
        }
        if (plan.fallen(cell.side(), cell.forward())) {
            collapse(level, plan, cell, eaves, ground, top);
            if (eaves || !cell.rim() || cell.room().frame() != BuildingType.Frame.CLOSED) {
                litter(level, random, ground);
            }
        } else if (!eaves && !cell.rim() && cell.room().frame() == BuildingType.Frame.CLOSED
                && random.nextFloat() < ruin.webs().chance() && Direction.Plane.HORIZONTAL.stream().anyMatch(way -> {
            Cell wall = plan.at(cell.side() + way.getStepX(), cell.forward() + way.getStepZ());
            return wall != null && wall.rim();
        })) {
            web(level, random, ground, cell.room().size().height());
        }
    }

    private static Cell beside(Plan plan, YardPlan yard, int side, int forward) {
        for (Room room : yard.building().rooms().reversed()) {
            Cell cell = room.shelters(side, forward) ? plan.at(room.nearestSide(side), room.nearestForward(forward)) : null;
            if (cell != null && cell.collapses()) {
                return cell;
            }
        }
        return null;
    }

    private int left(Plan plan, Cell cell) {
        return cell.room().frame() == BuildingType.Frame.PEN ? 0
                : Math.max(1, (int) Math.round(cell.room().size().height() * (1.0 - severity * cell.worn())));
    }

    private int doorway(Plan plan, Cell cell) {
        int least = left(plan, cell);
        for (Direction way : Direction.Plane.HORIZONTAL) {
            Cell next = plan.at(cell.side() + way.getStepX(), cell.forward() + way.getStepZ());
            if (next != null && next.rim() && plan.fallen(next.side(), next.forward())) {
                least = Math.min(least, left(plan, next));
            }
        }
        return least < LOW ? 0 : least;
    }

    private void collapse(WorldGenLevel level, Plan plan, Cell cell, boolean eaves, BlockPos ground, int top) {
        boolean wall = cell.rim() && !eaves && cell.room().frame() == BuildingType.Frame.CLOSED;
        BlockState foot = level.getBlockState(ground.above());
        boolean doorway = wall && (foot.isAir() || foot.is(BlockTags.DOORS));
        int left = eaves ? Math.min(LOW, left(plan, cell)) : doorway ? doorway(plan, cell) : wall || cell.rim() ? left(plan, cell) : LOW;
        boolean rooted = true;
        for (int up = 1; up <= top; up++) {
            BlockPos pos = ground.above(up);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                rooted = false;
                continue;
            }
            boolean kept = up <= left && (rooted || wall || eaves)
                    || !eaves && !wall && cell.room().heated() && ruin.sturdy().contains(state.typeHolder());
            if (!kept) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                rooted = false;
            }
        }
    }

    private void litter(WorldGenLevel level, RandomSource random, BlockPos ground) {
        BlockPos pos = ground.above();
        if (random.nextFloat() < ruin.rubble().chance() && level.isEmptyBlock(pos)
                && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
            BlockState state = ruin.rubble().blocks().getState(level, random, pos);
            if (state.canSurvive(level, pos)) {
                level.setBlock(pos, state, 2);
            }
        }
    }

    private void web(WorldGenLevel level, RandomSource random, BlockPos ground, int height) {
        for (int up = LOW; up <= height; up++) {
            BlockPos pos = ground.above(up);
            if (level.isEmptyBlock(pos) && !level.isEmptyBlock(pos.above())) {
                level.setBlock(pos, ruin.webs().blocks().getState(level, random, pos), 2);
                return;
            }
        }
    }
}
