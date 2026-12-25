package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueInput;
import net.picklejar.ignemadferrum.furniture.StockedBlockEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

record Room(BuildingType.Frame frame, boolean main, int side, int forward, BuildingType.Body size,
            Optional<BlockStateProvider> floor, List<BuildingType.Stack> contents, House.Look look, House.Roof roof, Optional<BuildingType.Cellar> cellar,
            Optional<House.Extra> bedding, Optional<BlockStateProvider> sunken) {
    static final int EAVES = 1;
    private static final int DOOR = 2;
    private static final int SILL = 2;
    private static final int STOREY = 4;
    private static final int LOOKOUT = 3;
    private static final int SPAN = 3;
    private static final int SMOKE = 2;
    private static final int LOFT_SPAN = 7;
    private static final int JOIST = 2;
    private static final int SHAFT = 5;
    private static final int CRANK = 3;
    private static final int VAULT = -2;
    private static final int ASIDE = 1;

    private record Spot(int across, int ahead, int inSide, int inAhead) {
        long cell(BuildingType.Part part) {
            return key(across + part.side() * inAhead + part.out() * inSide, ahead - part.side() * inSide + part.out() * inAhead);
        }

        Direction way(Direction front) {
            return inAhead > 0 ? front : inAhead < 0 ? front.getOpposite() : inSide > 0 ? front.getClockWise() : front.getCounterClockWise();
        }

        static long key(int across, int ahead) {
            return ChunkPos.pack(across, ahead);
        }
    }

    private interface Cell {
        boolean at(int across, int ahead);
    }

    boolean holds(int blockSide, int blockForward) {
        return Math.abs(blockSide - side) <= size.width() / 2 && Math.abs(blockForward - forward) <= size.depth() / 2;
    }

    boolean edge(int blockSide, int blockForward) {
        return Math.abs(blockSide - side) == size.width() / 2 || Math.abs(blockForward - forward) == size.depth() / 2;
    }

    boolean corner(int blockSide, int blockForward) {
        return Math.abs(blockSide - side) == size.width() / 2 && Math.abs(blockForward - forward) == size.depth() / 2;
    }

    boolean shelters(int blockSide, int blockForward) {
        return Math.abs(blockSide - side) <= size.width() / 2 + EAVES && Math.abs(blockForward - forward) <= size.depth() / 2 + EAVES;
    }

    int nearestSide(int blockSide) {
        return Math.clamp(blockSide, side - size.width() / 2, side + size.width() / 2);
    }

    int nearestForward(int blockForward) {
        return Math.clamp(blockForward, forward - size.depth() / 2, forward + size.depth() / 2);
    }

    int floor(YardPlan yard) {
        return yard.floor() - (sunken.isPresent() ? 1 : 0);
    }

    private boolean gabled() {
        return roof.shape() == House.Shape.ALONG || roof.shape() == House.Shape.ACROSS;
    }

    private boolean ridgeAhead() {
        return roof.shape() == House.Shape.ACROSS;
    }

    private Direction.Axis ridge(YardPlan yard) {
        return (ridgeAhead() ? yard.front() : yard.front().getClockWise()).getAxis();
    }

    private int top(int across, int ahead) {
        int overSide = Math.abs(across) - size.width() / 2;
        int overAhead = Math.abs(ahead) - size.depth() / 2;
        return size.height() + 1 - switch (roof.shape()) {
            case ALONG -> overAhead;
            case ACROSS -> overSide;
            case HIP -> Math.max(overSide, overAhead);
            case FLAT -> 0;
        };
    }

    void build(WorldGenLevel level, SettlementType type, YardPlan yard, int blockX, int blockZ) {
        int across = yard.side(blockX, blockZ) - side;
        int ahead = yard.forward(blockX, blockZ) - forward;
        int overSide = Math.abs(across) - size.width() / 2;
        int overAhead = Math.abs(ahead) - size.depth() / 2;
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(blockX, 1, blockZ));
        if (cellar.isPresent()) {
            dig(level, random, yard, cellar.get().size(), new BlockPos(blockX, yard.floor(), blockZ), across, ahead);
        }
        if (frame == BuildingType.Frame.WELL && Math.max(Math.abs(across), Math.abs(ahead)) <= 1) {
            shaft(level, random, new BlockPos(blockX, yard.floor(), blockZ), across == 0 && ahead == 0);
        }
        if (frame == BuildingType.Frame.MOUND) {
            if (overSide <= 0 && overAhead <= 0) {
                mound(level, random, yard, new BlockPos(blockX, yard.floor(), blockZ), across, ahead);
            }
        } else if (frame == BuildingType.Frame.PEN) {
            if (overSide <= 0 && overAhead <= 0) {
                pen(level, type, random, new BlockPos(blockX, yard.floor(), blockZ), overSide == 0 || overAhead == 0,
                        across == 0 && ahead < 0);
            }
        } else if (overSide <= EAVES && overAhead <= EAVES) {
            roofed(level, type, random, yard, new BlockPos(blockX, floor(yard), blockZ), across, ahead, overSide, overAhead);
            if (frame == BuildingType.Frame.CLOSED && Math.max(overSide, overAhead) == EAVES && Math.min(overSide, overAhead) < 0) {
                dress(level, type, random, yard, new BlockPos(blockX, floor(yard), blockZ), across, ahead, overAhead == EAVES);
            }
            if (frame == BuildingType.Frame.CLOSED && gabled() && (ridgeAhead() ? overAhead : overSide) == EAVES
                    && (ridgeAhead() ? overSide : overAhead) <= 0) {
                jut(level, random, yard, new BlockPos(blockX, floor(yard), blockZ), across, ahead);
            }
        }
    }

    private void pen(WorldGenLevel level, SettlementType type, RandomSource random, BlockPos ground, boolean rim,
                     boolean gate) {
        floor.ifPresent(blocks -> put(level, random, blocks, ground));
        if (rim && !gate) {
            Fence.put(level, random, type.yard().fence(), ground.above());
        }
    }

    private int crown(int across, int ahead) {
        return (ahead > 0 ? 3 : 2) - (Math.abs(across) == size.width() / 2 || ahead == -size.depth() / 2 ? 1 : 0);
    }

    private boolean hollow(int up, int across, int ahead) {
        int door = size.depth() / 2;
        if (ahead > door - 3) {
            return across == 0 && up > Math.min(ahead - door + 1, 0) && up <= DOOR;
        }
        return Math.abs(across) < size.width() / 2 && ahead > -door && up > VAULT && up <= (ahead == door - 3 ? 1 : 0);
    }

    private void mound(WorldGenLevel level, RandomSource random, YardPlan yard, BlockPos ground, int across, int ahead) {
        int door = size.depth() / 2;
        int crown = crown(across, ahead);
        for (int up = VAULT; up <= crown; up++) {
            BlockPos pos = ground.above(up);
            boolean outer = up == crown || up > 0 && (Math.abs(across) == size.width() / 2 || ahead == -door);
            if (across == 0 && ahead < door && ahead > door - 3 && up == ahead - door + 1) {
                level.setBlock(pos, turned(look.house().steps().getState(level, random, pos), yard.front()), 2);
            } else if (hollow(up, across, ahead)) {
                BlockState leaf = ahead < door ? Blocks.AIR.defaultBlockState() : look.house().door()
                        .map(blocks -> blocks.getState(level, random, pos)).orElse(Blocks.AIR.defaultBlockState());
                level.setBlock(pos, turned(leaf, yard.front().getOpposite()).trySetValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                        up == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), 2);
            } else {
                put(level, random, outer && ahead < door ? floor.orElse(look.house().foundation()) : look.house().foundation(), pos);
            }
        }
    }

    private void stock(WorldGenLevel level, YardPlan yard, BoundingBox area, RandomSource random) {
        int wide = size.width() / 2 - 1;
        int deep = size.depth() / 2 - 2;
        Room vault = new Room(frame, main, side, forward - 1, size, floor, contents, look, roof, cellar, bedding, sunken);
        vault.scatter(level, yard, area, random, contents, wide, deep, VAULT, false, cells(wide, deep, (across, ahead) -> across != 0 || ahead == -deep));
    }

    private void roofed(WorldGenLevel level, SettlementType type, RandomSource random, YardPlan yard, BlockPos ground,
                        int across, int ahead, int overSide, int overAhead) {
        boolean closed = frame == BuildingType.Frame.CLOSED;
        boolean byAhead = switch (roof.shape()) {
            case ALONG, FLAT -> true;
            case ACROSS -> false;
            case HIP -> overAhead >= overSide;
        };
        int top = ground.getY() + top(across, ahead);
        if (overSide <= 0 && overAhead <= 0) {
            boolean wall = overSide == 0 || overAhead == 0;
            boolean post = overSide == 0 && overAhead == 0;
            Direction out = overAhead == 0 ? ahead > 0 ? yard.front() : yard.front().getOpposite()
                    : across > 0 ? yard.front().getClockWise() : yard.front().getCounterClockWise();
            if ((closed || floor.isPresent()) && !(frame == BuildingType.Frame.WELL && Math.max(Math.abs(across), Math.abs(ahead)) <= 1)) {
                put(level, random, closed && wall ? look.house().foundation() : floor.orElse(look.house().floor()), ground);
            }
            for (BlockPos pos = ground.above(); pos.getY() < top; pos = pos.above()) {
                int up = pos.getY() - ground.getY();
                if (closed && wall) {
                    wall(level, random, yard, pos, up, across, ahead, post, overAhead == 0, out);
                } else if (!closed && post) {
                    put(level, random, look.house().posts(), pos);
                } else if (frame == BuildingType.Frame.WELL && Math.max(Math.abs(across), Math.abs(ahead)) <= 1) {
                    crank(level, type, random, yard, pos, up, across, ahead);
                } else if (frame == BuildingType.Frame.TOWER) {
                    lookout(level, type, random, yard, pos, up, across, ahead, wall);
                } else if (chimney(across, ahead)) {
                    put(level, random, look.chimney().orElseThrow(), pos);
                } else if (closed && up == 1 && descent(yard, across, ahead)) {
                    put(level, random, sunken.orElseThrow(), pos);
                } else if (closed && spans(up, across, ahead)) {
                    beam(level, random, pos, ridge(yard));
                } else if (loft()) {
                    loft(level, type, random, yard, pos, up, across, ahead, pos.getY() + 1 < top);
                } else {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        if (cellar.isPresent() && overSide < 0 && overAhead < 0) {
            descend(level, type, random, yard, ground, across, ahead);
        }
        cover(level, random, yard, ground.atY(top), across, ahead, byAhead);
        if ((byAhead ? overAhead : overSide) <= 0 && (byAhead ? ahead : across) != 0) {
            line(level, random, yard, ground, across, ahead, byAhead, overSide <= 0 && overAhead <= 0);
        }
        if (chimney(across, ahead)) {
            for (int up = 0; up <= SMOKE; up++) {
                put(level, random, look.chimney().orElseThrow(), ground.atY(top + up));
            }
        }
    }

    private void cover(WorldGenLevel level, RandomSource random, YardPlan yard, BlockPos pos, int across, int ahead,
                       boolean byAhead) {
        boolean flat = roof.shape() == House.Shape.FLAT;
        boolean ridge = !flat && (byAhead ? ahead : across) == 0;
        Optional<House.Stripe> stripe = roof.stripe().filter(found -> ((byAhead ? across : ahead) & 1) != 0);
        BlockStateProvider blocks = ridge ? stripe.map(House.Stripe::ridge).orElse(roof.ridge()) : stripe.map(House.Stripe::cover).orElse(roof.cover());
        Direction inward = byAhead ? ahead > 0 ? yard.front().getOpposite() : yard.front()
                : across > 0 ? yard.front().getCounterClockWise() : yard.front().getClockWise();
        level.setBlock(pos, turned(blocks.getState(level, random, pos), inward), 2);
        if (roof.shape() == House.Shape.HIP && !ridge) {
            level.getChunk(pos).markPosForPostprocessing(pos);
        }
    }

    private void line(WorldGenLevel level, RandomSource random, YardPlan yard, BlockPos ground, int across, int ahead,
                      boolean byAhead, boolean inside) {
        int up = top(across, ahead) - 1;
        BlockPos pos = ground.above(up);
        if (roof.shape() == House.Shape.FLAT || up <= DOOR || inside && loft() && up <= STOREY + (climb(across, ahead) ? DOOR : 1) || !level.getBlockState(pos).isAir()
                || !inside && (peep(up, ridgeAhead(), across, ahead) || shared(yard, across, ahead))) {
            return;
        }
        BlockState under = roof.stripe().filter(found -> ((byAhead ? across : ahead) & 1) != 0).map(House.Stripe::cover)
                .orElse(roof.cover()).getState(level, random, pos);
        if (!under.hasProperty(BlockStateProperties.HALF)) {
            return;
        }
        Direction outward = byAhead ? ahead > 0 ? yard.front() : yard.front().getOpposite()
                : across > 0 ? yard.front().getClockWise() : yard.front().getCounterClockWise();
        level.setBlock(pos, turned(under, outward).setValue(BlockStateProperties.HALF, Half.TOP), 2);
        level.getChunk(pos).markPosForPostprocessing(pos);
    }

    private boolean shared(YardPlan yard, int across, int ahead) {
        return yard.building().rooms().stream().anyMatch(room -> room != this && room.holds(side + across, forward + ahead));
    }

    private void wall(WorldGenLevel level, RandomSource random, YardPlan yard, BlockPos pos, int up, int across, int ahead,
                      boolean post, boolean front, Direction out) {
        boolean open = !post && free(yard, across, ahead, out);
        boolean door = front && across == 0 && ahead > 0 && open;
        boolean linked = up <= DOOR && linked(yard, across, ahead, out);
        if (linked && !sheltered(yard, across, ahead, out)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        } else if (linked || door && up <= DOOR) {
            BlockState leaf = look.house().door().map(blocks -> blocks.getState(level, random, pos))
                    .orElse(Blocks.AIR.defaultBlockState());
            level.setBlock(pos, turned(leaf, out.getOpposite()).trySetValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                    up == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), 2);
        } else if (look.house().timber().isPresent() && up > 0 && up % STOREY == 0) {
            beam(level, random, pos, post ? ridge(yard) : out.getClockWise().getAxis());
        } else if (look.house().timber().isPresent() && up > STOREY && gabled() && front == ridgeAhead() && (front ? across : ahead) == 0) {
            beam(level, random, pos, Direction.Axis.Y);
        } else if (open && up % STOREY == SILL && up <= size.height() && window(front, across, ahead) || open && peep(up, front, across, ahead)) {
            Fence.put(level, random, look.house().window().orElseThrow(), pos);
        } else {
            BlockState built = look.walls().getState(level, random, pos);
            if (up == 1 && stoked() && Math.abs(across - size.width() / 2 + 1) + Math.abs(ahead + 1) == 1 && built.ignitedByLava()) {
                built = look.house().foundation().getState(level, random, pos);
            }
            level.setBlock(pos, built.trySetValue(BlockStateProperties.AXIS, post ? Direction.Axis.Y : out.getClockWise().getAxis()), 2);
        }
    }

    private boolean peep(int up, boolean front, int across, int ahead) {
        if (!gabled() || front != ridgeAhead() || look.house().window().isEmpty() || size.height() < STOREY - 1) {
            return false;
        }
        int along = Math.abs(front ? across : ahead);
        int wide = (front ? top(SPAN - 1, ahead) : top(across, SPAN - 1)) > STOREY + 1 ? SPAN - 1 : 1;
        return along == wide && up == Math.min(STOREY + SILL, top(across, ahead) - 1) && up > STOREY;
    }

    private void beam(WorldGenLevel level, RandomSource random, BlockPos pos, Direction.Axis axis) {
        level.setBlock(pos, look.house().timber().orElseThrow().beam().getState(level, random, pos)
                .trySetValue(BlockStateProperties.AXIS, axis), 2);
    }

    private boolean spans(int up, int across, int ahead) {
        if (look.house().timber().isEmpty() || loft() && (ladder(across, ahead) || post(across, ahead)) || (ridgeAhead() ? across : ahead) != 0) {
            return false;
        }
        return up % STOREY == 0 && (gabled() || up <= size.height() || up == STOREY && loft())
                || gabled() && up == top(across, ahead) - 1 && up > STOREY + DOOR;
    }

    private void jut(WorldGenLevel level, RandomSource random, YardPlan yard, BlockPos ground, int across, int ahead) {
        Optional<House.Timber> timber = look.house().timber();
        if (timber.isEmpty() || Math.abs(ridgeAhead() ? across : ahead) != (ridgeAhead() ? size.width() : size.depth()) / 2
                || top(across, ahead) <= STOREY || shared(yard, across, ahead)) {
            return;
        }
        beam(level, random, ground.above(STOREY), ridge(yard));
        Direction inward = ridgeAhead() ? ahead > 0 ? yard.front().getOpposite() : yard.front()
                : across > 0 ? yard.front().getCounterClockWise() : yard.front().getClockWise();
        BlockPos under = ground.above(STOREY - 1);
        timber.get().brace().ifPresent(blocks -> level.setBlock(under, turned(blocks.getState(level, random, under), inward), 2));
    }

    private boolean descent(YardPlan yard, int across, int ahead) {
        return sunken.isPresent() && Direction.Plane.HORIZONTAL.stream().anyMatch(way -> {
            int stepAhead = way == yard.front() ? 1 : way == yard.front().getOpposite() ? -1 : 0;
            int stepSide = way == yard.front().getClockWise() ? 1 : way == yard.front().getCounterClockWise() ? -1 : 0;
            return (Math.abs(across + stepSide) == size.width() / 2 || Math.abs(ahead + stepAhead) == size.depth() / 2)
                    && linked(yard, across + stepSide, ahead + stepAhead, way);
        });
    }

    private void shaft(WorldGenLevel level, RandomSource random, BlockPos ground, boolean middle) {
        for (int down = 0; down <= SHAFT; down++) {
            if (middle && down < SHAFT) {
                level.setBlock(ground.below(down), Blocks.WATER.defaultBlockState(), 2);
            } else {
                put(level, random, look.house().foundation(), ground.below(down));
            }
        }
    }

    private void crank(WorldGenLevel level, SettlementType type, RandomSource random, YardPlan yard, BlockPos pos, int up, int across,
                       int ahead) {
        if (up == 1 && (across != 0 || ahead != 0)) {
            put(level, random, look.house().foundation(), pos);
        } else if (ahead == 0 && up == CRANK && across == 0) {
            level.setBlock(pos, look.house().posts().getState(level, random, pos)
                    .trySetValue(BlockStateProperties.AXIS, yard.front().getClockWise().getAxis()), 2);
        } else if (ahead == 0 && across != 0 && up <= CRANK) {
            Fence.put(level, random, type.yard().fence(), pos);
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private void lookout(WorldGenLevel level, SettlementType type, RandomSource random, YardPlan yard, BlockPos pos, int up,
                         int across, int ahead, boolean wall) {
        int deck = size.height() - LOOKOUT;
        boolean steps = look.house().ladder().isPresent() && ahead == -size.depth() / 2 && across == 1 - size.width() / 2;
        if (steps && up <= deck) {
            level.setBlock(pos, turned(look.house().ladder().orElseThrow().getState(level, random, pos),
                    yard.front().getClockWise()), 2);
        } else if (up == deck) {
            put(level, random, look.house().floor(), pos);
        } else if (up == deck + 1 && wall) {
            Fence.put(level, random, type.yard().fence(), pos);
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private boolean window(boolean front, int across, int ahead) {
        int along = front ? across : ahead;
        int half = (front ? size.width() : size.depth()) / 2;
        return look.house().window().isPresent() && Math.abs(along) < half
                && Math.abs(along) % SPAN == (front && ahead > 0 ? SPAN - 1 : 0)
                && (front || along != 0 || !(across < 0 ? loft() : stoked()));
    }

    private boolean free(YardPlan yard, int across, int ahead, Direction out) {
        int outSide = side + across + (out == yard.front().getClockWise() ? 1 : out == yard.front().getCounterClockWise() ? -1 : 0);
        int outAhead = forward + ahead + (out == yard.front() ? 1 : out == yard.front().getOpposite() ? -1 : 0);
        return yard.building().rooms().stream().noneMatch(room -> room != this && room.frame() != BuildingType.Frame.PEN
                && room.holds(outSide, outAhead));
    }

    private boolean linked(YardPlan yard, int across, int ahead, Direction out) {
        boolean front = out.getAxis() == yard.front().getAxis();
        if (front ? across != 0 : ahead != ASIDE) {
            return false;
        }
        int stepAhead = out == yard.front() ? 1 : out == yard.front().getOpposite() ? -1 : 0;
        int stepSide = out == yard.front().getClockWise() ? 1 : out == yard.front().getCounterClockWise() ? -1 : 0;
        return yard.building().rooms().stream().anyMatch(room -> room != this && room.passable() && passable()
                && (frame == BuildingType.Frame.CLOSED || room.frame() == BuildingType.Frame.CLOSED) && room.holds(side + across + stepSide, forward + ahead + stepAhead)
                && !(heated() && stepSide > 0) && !(room.heated() && stepSide < 0));
    }

    private boolean passable() {
        return frame == BuildingType.Frame.CLOSED || frame == BuildingType.Frame.OPEN;
    }

    private boolean sheltered(YardPlan yard, int across, int ahead, Direction out) {
        int outSide = side + across + (out == yard.front().getClockWise() ? 1 : out == yard.front().getCounterClockWise() ? -1 : 0);
        int outAhead = forward + ahead + (out == yard.front() ? 1 : out == yard.front().getOpposite() ? -1 : 0);
        return yard.building().rooms().stream().anyMatch(room -> room.frame() == BuildingType.Frame.OPEN && room.holds(outSide, outAhead));
    }

    boolean heated() {
        return main && look.chimney().isPresent();
    }

    private boolean stoked() {
        return heated() && look.house().stove().isPresent();
    }

    private boolean loft() {
        return main && look.loft().isPresent() && roof.shape() != House.Shape.FLAT && size.height() >= STOREY - 1
                && top(roof.shape() == House.Shape.ALONG ? 0 : -1, roof.shape() == House.Shape.ACROSS ? 1 - size.depth() / 2 : 0) > STOREY + DOOR;
    }

    private boolean half() {
        return look.loft().orElseThrow().open() > 0 && roof.shape() == House.Shape.ALONG && size.depth() >= LOFT_SPAN;
    }

    private boolean ladder(int across, int ahead) {
        return switch (roof.shape()) {
            case ACROSS -> across == -1 && ahead == 1 - size.depth() / 2;
            case HIP -> across == -1 && ahead == 0;
            default -> across == 1 - size.width() / 2 && ahead == 0;
        };
    }

    private boolean post(int across, int ahead) {
        return roof.shape() == House.Shape.HIP && ladder(across + 1, ahead);
    }

    private boolean climb(int across, int ahead) {
        return loft() && (ladder(across, ahead) || post(across, ahead) || (ridgeAhead() ? ladder(across, ahead - 1) : ladder(across - 1, ahead)));
    }

    private void loft(WorldGenLevel level, SettlementType type, RandomSource random, YardPlan yard, BlockPos pos, int up,
                      int across, int ahead, boolean roomy) {
        if (up <= STOREY && ladder(across, ahead)) {
            level.setBlock(pos, turned(look.house().ladder().orElseThrow().getState(level, random, pos),
                    ridgeAhead() ? yard.front() : yard.front().getClockWise()), 2);
        } else if (up <= STOREY && post(across, ahead) && look.house().timber().isPresent()) {
            beam(level, random, pos, Direction.Axis.Y);
        } else if (up == STOREY && (across < 0 || !half())) {
            if (look.house().timber().isPresent() && Math.abs(ridgeAhead() ? ahead : across) % STOREY == JOIST) {
                beam(level, random, pos, (ridgeAhead() ? yard.front().getClockWise() : yard.front()).getAxis());
            } else {
                put(level, random, look.loft().orElseThrow().floor(), pos);
            }
        } else if (half() && up == STOREY + 1 && across == -1 && roomy) {
            Fence.put(level, random, type.yard().fence(), pos);
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static int stair(BuildingType.Body hole, int across, int ahead) {
        int step = across + hole.width() / 2 - 1;
        return ahead == 1 - hole.depth() / 2 && step >= 0 && step <= hole.height() ? step : -1;
    }

    private static boolean pit(BuildingType.Body hole, int across, int ahead) {
        return stair(hole, across, ahead) >= 0 || stair(hole, across - 1, ahead) == hole.height();
    }

    private void dig(WorldGenLevel level, RandomSource random, YardPlan yard, BuildingType.Body hole, BlockPos ground, int across,
                     int ahead) {
        int overSide = Math.abs(across) - hole.width() / 2;
        int overAhead = Math.abs(ahead) - hole.depth() / 2;
        if (overSide > 0 || overAhead > 0) {
            return;
        }
        int stair = stair(hole, across, ahead);
        for (int down = 1; down <= hole.height() + 1; down++) {
            BlockPos pos = ground.below(down);
            if (down == stair) {
                level.setBlock(pos, turned(look.house().steps().getState(level, random, pos), yard.front().getCounterClockWise()), 2);
            } else if (down > hole.height() || overSide == 0 || overAhead == 0 || stair >= 0 && down > stair) {
                put(level, random, look.house().foundation(), pos);
            } else {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private void descend(WorldGenLevel level, SettlementType type, RandomSource random, YardPlan yard, BlockPos ground, int across,
                         int ahead) {
        BuildingType.Body hole = cellar.orElseThrow().size();
        int stair = stair(hole, across, ahead);
        if (stair == 0) {
            level.setBlock(ground, turned(look.house().steps().getState(level, random, ground), yard.front().getCounterClockWise()), 2);
        } else if (pit(hole, across, ahead)) {
            level.setBlock(ground, Blocks.AIR.defaultBlockState(), 2);
        } else if (stair(hole, across, ahead - 1) > 0 || stair(hole, across - 2, ahead) == hole.height()) {
            Fence.put(level, random, type.yard().fence(), ground.above());
        }
    }

    private boolean chimney(int across, int ahead) {
        return main && look.chimney().isPresent() && across == size.width() / 2 - 1 && ahead == -1;
    }

    private void dress(WorldGenLevel level, SettlementType type, RandomSource random, YardPlan yard, BlockPos ground, int across,
                       int ahead, boolean front) {
        boolean face = front && ahead > 0;
        Direction out = front ? ahead > 0 ? yard.front() : yard.front().getOpposite()
                : across > 0 ? yard.front().getClockWise() : yard.front().getCounterClockWise();
        BlockPos pos = ground.above(SILL);
        Optional<Holder<BuildingType>> trade = main && face ? yard.building().type() : Optional.empty();
        if (trade.isPresent() && across == 1 && trade.get().value().icon().isPresent()) {
            BlockPos over = ground.above(Math.max(SILL, Math.min(SILL + 1, size.height() - 1)));
            type.signs().hang(level, random, over, out, trade.get());
            return;
        }
        if (trade.isPresent() && across == -1 && trade.get().value().emblem().isPresent()) {
            BuildingType.Part emblem = trade.get().value().emblem().get();
            level.setBlock(pos, turned(emblem.block().getState(level, random, pos), out), 2);
            fill(level, pos, emblem.data());
            return;
        }
        int along = front ? across : ahead;
        if (face && along == 0 || look.shutters().isEmpty() || size.height() <= SILL || window(front, across, ahead)
                || !(front ? window(true, across - 1, ahead) || window(true, across + 1, ahead)
                : window(false, across, ahead - 1) || window(false, across, ahead + 1))) {
            return;
        }
        level.setBlock(pos, turned(look.shutters().get().getState(level, random, pos), out), 2);
    }

    void furnish(WorldGenLevel level, YardPlan yard, int index, BoundingBox area) {
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(yard.x(), 20 + index, yard.z()));
        if (frame == BuildingType.Frame.MOUND) {
            stock(level, yard, area, random);
            return;
        }
        int wide = size.width() / 2 - 1;
        int deep = size.depth() / 2 - 1;
        Optional<BuildingType.Body> hole = cellar.map(BuildingType.Cellar::size);
        Set<Long> free = cells(wide, deep, (across, ahead) -> frame != BuildingType.Frame.WELL
                && !(across == 0 && ahead >= 0) && !chimney(across, ahead) && !climb(across, ahead)
                && !(ahead == -deep && linked(yard, 0, -deep - 1, yard.front().getOpposite()) && across == 0)
                && !(across == wide && ahead == ASIDE && linked(yard, wide + 1, ASIDE, yard.front().getClockWise()))
                && !(across == -wide && ahead == ASIDE && linked(yard, -wide - 1, ASIDE, yard.front().getCounterClockWise()))
                && hole.stream().noneMatch(found -> pit(found, across, ahead) || pit(found, across + 1, ahead)
                || pit(found, across - 1, ahead) || pit(found, across, ahead - 1)));
        if (stoked()) {
            House.Stove stove = look.house().stove().orElseThrow();
            Spot hearth = new Spot(wide, -1, -1, 0);
            put(level, yard, area, within(BuildingType.Stack.of(stove.parts()), hearth, wide, deep), hearth, 0, free);
            free.remove(Spot.key(wide - 2, -1));
            float luck = random.nextFloat();
            Optional<BuildingType.Stack> bunk = stove.bunk().filter(found -> luck < found.chance());
            bunk.ifPresent(found -> put(level, yard, area, found, hearth, 0, free));
            if (bunk.isEmpty()) {
                scatter(level, yard, area, random, stove.bed().stream().toList(), wide, deep, 0, false, free);
            }
        }
        scatter(level, yard, area, random, contents, wide, deep, 0, frame != BuildingType.Frame.CLOSED, free);
        if (cellar.isPresent()) {
            int under = hole.get().width() / 2 - 1;
            int back = hole.get().depth() / 2 - 1;
            scatter(level, yard, area, random, cellar.get().contents(), under, back, -hole.get().height() - 1, false,
                    cells(under, back, (across, ahead) -> stair(hole.get(), across, ahead) < 0
                            && stair(hole.get(), across - 1, ahead) < 0));
        }
        if (loft()) {
            int inset = size.height() < STOREY ? 1 : 0;
            int along = roof.shape() == House.Shape.ALONG ? wide : wide - inset;
            int row = roof.shape() == House.Shape.ACROSS ? deep : deep - inset;
            Set<Long> above = cells(along, row, (across, ahead) -> !climb(across, ahead) && !chimney(across, ahead) && (across < -1 || !half()));
            look.loft().get().rooms().ifPresent(room -> divide(level, yard, area, room, along, row, above));
            scatter(level, yard, area, random, look.loft().get().contents(), along, row, STOREY, false, above);
        }
        bedding.ifPresent(straw -> strew(level, yard, area, straw, wide, deep));
    }

    private static BuildingType.Stack within(BuildingType.Stack stack, Spot spot, int wide, int deep) {
        return BuildingType.Stack.of(stack.parts().stream().filter(part -> spot.inSide() != 0
                ? Math.abs(ChunkPos.getZ(spot.cell(part))) <= deep : Math.abs(ChunkPos.getX(spot.cell(part))) <= wide).toList());
    }

    private void divide(WorldGenLevel level, YardPlan yard, BoundingBox area, BuildingType.Stack room, int wide, int deep, Set<Long> free) {
        int step = 1 + room.parts().stream().mapToInt(BuildingType.Part::side).max().orElse(0);
        for (int way = -1; way <= 1; way += 2) {
            for (int along = 0; along <= 2 * (ridgeAhead() ? deep : wide); along += step) {
                Spot spot = ridgeAhead() ? new Spot(-way * wide, way * (deep - along), way, 0) : new Spot(way * (along - wide), -way * deep, 0, way);
                BuildingType.Stack fitting = within(room, spot, wide, deep);
                if (fitting.parts().stream().allMatch(part -> free.contains(spot.cell(part)))) {
                    put(level, yard, area, fitting, spot, STOREY, free);
                }
            }
        }
    }

    private void strew(WorldGenLevel level, YardPlan yard, BoundingBox area, House.Extra straw, int wide, int deep) {
        for (long cell : cells(wide, deep, (across, ahead) -> true)) {
            BlockPos pos = yard.at(side + ChunkPos.getX(cell), forward + ChunkPos.getZ(cell)).atY(floor(yard) + 1);
            if (pos.getX() < area.minX() || pos.getX() > area.maxX() || pos.getZ() < area.minZ() || pos.getZ() > area.maxZ()) {
                continue;
            }
            RandomSource own = RandomSource.create(level.getSeed() ^ Mth.getSeed(pos.getX(), 12, pos.getZ()));
            if (own.nextFloat() < straw.chance() && level.getBlockState(pos).isAir()) {
                BlockState state = straw.blocks().getState(level, own, pos);
                if (state.canSurvive(level, pos)) {
                    level.setBlock(pos, state, 2);
                }
            }
        }
    }

    private static Set<Long> cells(int wide, int deep, Cell allowed) {
        Set<Long> cells = new HashSet<>();
        for (int across = -wide; across <= wide; across++) {
            for (int ahead = -deep; ahead <= deep; ahead++) {
                if (allowed.at(across, ahead)) {
                    cells.add(Spot.key(across, ahead));
                }
            }
        }
        return cells;
    }

    private void scatter(WorldGenLevel level, YardPlan yard, BoundingBox area, RandomSource random, List<BuildingType.Stack> stacks,
                         int wide, int deep, int up, boolean middle, Set<Long> free) {
        List<Spot> spots = new ArrayList<>();
        for (int across = -wide; across <= wide; across++) {
            for (int ahead = -deep; ahead <= deep; ahead++) {
                if (Math.abs(ahead) == deep) {
                    spots.add(new Spot(across, ahead, 0, ahead > 0 ? -1 : 1));
                }
                if (Math.abs(across) == wide || middle && Math.abs(ahead) < deep) {
                    spots.add(new Spot(across, ahead, across > 0 ? -1 : 1, 0));
                }
            }
        }
        float share = yard.decay().map(decay -> decay.ruin().furniture()).orElse(1.0F);
        for (BuildingType.Stack stack : stacks) {
            boolean hung = up == 0 && stack.parts().stream().allMatch(part -> part.up() > 0);
            for (int i = 0; i < stack.count(); i++) {
                if (random.nextFloat() >= stack.chance() * share) {
                    continue;
                }
                List<Spot> fitting = spots.stream().filter(spot -> !(hung && lit(spot)) && stack.parts().stream().allMatch(part -> free.contains(spot.cell(part))))
                        .toList();
                if (!fitting.isEmpty()) {
                    put(level, yard, area, stack, fitting.get(random.nextInt(fitting.size())), up, free);
                }
            }
        }
    }

    private boolean lit(Spot spot) {
        boolean front = spot.inAhead() != 0;
        return window(front, spot.across(), spot.ahead());
    }

    private void put(WorldGenLevel level, YardPlan yard, BoundingBox area, BuildingType.Stack stack, Spot spot, int up, Set<Long> free) {
        Direction inward = spot.way(yard.front());
        for (BuildingType.Part part : stack.parts()) {
            long cell = spot.cell(part);
            free.remove(cell);
            BlockPos pos = yard.at(side + ChunkPos.getX(cell), forward + ChunkPos.getZ(cell)).atY(floor(yard) + up + 1 + part.up());
            if (pos.getX() < area.minX() || pos.getX() > area.maxX() || pos.getZ() < area.minZ() || pos.getZ() > area.maxZ()) {
                continue;
            }
            RandomSource own = RandomSource.create(level.getSeed() ^ Mth.getSeed(pos.getX(), 11, pos.getZ()));
            BlockState state = rotated(part.block().getState(level, own, pos), inward);
            level.setBlock(pos, state, 2);
            if (!state.hasProperty(BlockStateProperties.BED_PART)) {
                level.getChunk(pos).markPosForPostprocessing(pos);
            }
            fill(level, pos, part.data());
            if (stack.loot().isPresent() && yard.decay().isEmpty() && level.getBlockEntity(pos) instanceof StockedBlockEntity stocked) {
                stocked.stock(stack.loot().get(), level.getSeed() ^ Mth.getSeed(pos));
            }
        }
        stack.flue().ifPresent(flue -> {
            BuildingType.Part base = stack.parts().getFirst();
            long cell = spot.cell(base);
            BlockPos pos = yard.at(side + ChunkPos.getX(cell), forward + ChunkPos.getZ(cell)).atY(floor(yard));
            if (pos.getX() < area.minX() || pos.getX() > area.maxX() || pos.getZ() < area.minZ() || pos.getZ() > area.maxZ()) {
                return;
            }
            int from = up + 2 + stack.parts().stream().filter(part -> part.side() == base.side() && part.out() == base.out())
                    .mapToInt(BuildingType.Part::up).max().orElse(0);
            int cover = top(ChunkPos.getX(cell), ChunkPos.getZ(cell));
            for (int height = Math.max(from, cover - 1); height <= cover + SMOKE; height++) {
                BlockPos at = pos.above(height);
                level.setBlock(at, flue.getState(level, RandomSource.create(level.getSeed() ^ Mth.getSeed(at)), at), 2);
            }
        });
    }

    static void fill(WorldGenLevel level, BlockPos pos, Optional<CompoundTag> data) {
        if (data.isPresent() && level.getBlockEntity(pos) instanceof BlockEntity block) {
            block.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data.get()));
        }
    }

    static BlockState rotated(BlockState state, Direction inward) {
        for (Rotation rotation : Rotation.values()) {
            if (rotation.rotate(Direction.NORTH) == inward) {
                return state.rotate(rotation);
            }
        }
        return state;
    }

    private static BlockState turned(BlockState state, Direction way) {
        return state.trySetValue(BlockStateProperties.HORIZONTAL_FACING, way);
    }

    private static void put(WorldGenLevel level, RandomSource random, BlockStateProvider blocks, BlockPos pos) {
        level.setBlock(pos, blocks.getState(level, random, pos), 2);
    }
}
