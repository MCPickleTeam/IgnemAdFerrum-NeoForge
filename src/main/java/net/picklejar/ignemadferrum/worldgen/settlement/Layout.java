package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

public record Layout(Map<String, Mark> key, List<List<String>> layers, Map<String, List<List<String>>> pieces,
                     List<WeightedList<List<Placed>>> groups, int sunk, Optional<String> sign, Optional<RoadStyle.Patch> ground) {
    private static final int SIDE = 21;
    private static final int HIGHEST = 32;
    private static final int HEADROOM = 3;
    private static final double PATCH = 3.0;

    private static final Codec<List<List<String>>> LAYERS = Codec.string(0, SIDE).listOf(1, SIDE).listOf(1, HIGHEST);
    static final Codec<Layout> CODEC = RecordCodecBuilder.<Layout>create(instance -> instance.group(
            Codec.unboundedMap(Codec.string(1, 1), Mark.CODEC).fieldOf("key").forGetter(Layout::key),
            LAYERS.fieldOf("layers").forGetter(Layout::layers),
            Codec.unboundedMap(Codec.STRING, LAYERS).optionalFieldOf("pieces", Map.of()).forGetter(Layout::pieces),
            WeightedList.nonEmptyCodec(Placed.CODEC.listOf()).listOf().optionalFieldOf("groups", List.of()).forGetter(Layout::groups),
            Codec.intRange(0, HIGHEST).optionalFieldOf("sunk", 0).forGetter(Layout::sunk),
            Codec.string(1, 1).optionalFieldOf("sign").forGetter(Layout::sign),
            RoadStyle.Patch.CODEC.optionalFieldOf("ground").forGetter(Layout::ground)
    ).apply(instance, Layout::new)).validate(Layout::check);

    record Mark(BlockStateProvider block, Optional<CompoundTag> data, float chance) {
        static final Codec<Mark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("block").forGetter(Mark::block),
                CompoundTag.CODEC.optionalFieldOf("data").forGetter(Mark::data),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Mark::chance)
        ).apply(instance, Mark::new));
    }

    record Placed(String piece, Vec3i at, float chance) {
        static final Codec<Placed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("piece").forGetter(Placed::piece),
                Vec3i.offsetCodec(HIGHEST).fieldOf("at").forGetter(Placed::at),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Placed::chance)
        ).apply(instance, Placed::new));
    }

    private static DataResult<Layout> check(Layout layout) {
        Optional<String> unknown = Stream.concat(Stream.of(layout.layers), layout.pieces.values().stream()).flatMap(List::stream).flatMap(List::stream)
                .flatMapToInt(String::chars).mapToObj(Character::toString)
                .filter(mark -> !mark.equals(" ") && !layout.key.containsKey(mark) && !layout.sign.equals(Optional.of(mark))).findFirst();
        if (unknown.isPresent()) {
            return DataResult.error(() -> "Layout has no key for '" + unknown.get() + "'");
        }
        return layout.groups.stream().flatMap(group -> group.unwrap().stream()).flatMap(choice -> choice.value().stream())
                .filter(placed -> !layout.fits(placed)).findFirst()
                .map(placed -> DataResult.<Layout>error(() -> "Layout piece '" + placed.piece() + "' is missing or sticks out at " + placed.at()))
                .orElseGet(() -> DataResult.success(layout));
    }

    private boolean fits(Placed placed) {
        List<List<String>> piece = pieces.get(placed.piece());
        return piece != null && Math.min(placed.at().getX(), Math.min(placed.at().getY(), placed.at().getZ())) >= 0
                && placed.at().getX() + width(piece) <= width() && placed.at().getZ() + depth(piece) <= depth()
                && placed.at().getY() + piece.size() <= HIGHEST;
    }

    Layout built(RandomSource random) {
        if (groups.isEmpty()) {
            return this;
        }
        List<List<StringBuilder>> drawn = new ArrayList<>();
        draw(drawn, layers, Vec3i.ZERO);
        for (WeightedList<List<Placed>> group : groups) {
            for (Placed placed : group.getRandomOrThrow(random)) {
                if (random.nextFloat() < placed.chance()) {
                    draw(drawn, pieces.get(placed.piece()), placed.at());
                }
            }
        }
        return new Layout(key, drawn.stream().map(rows -> rows.stream().map(StringBuilder::toString).toList()).toList(), Map.of(), List.of(),
                sunk, sign, ground);
    }

    private void draw(List<List<StringBuilder>> drawn, List<List<String>> piece, Vec3i at) {
        while (drawn.size() < at.getY() + piece.size()) {
            drawn.add(Stream.generate(() -> new StringBuilder(" ".repeat(width()))).limit(depth()).toList());
        }
        for (int layer = 0; layer < piece.size(); layer++) {
            for (int deep = 0; deep < piece.get(layer).size(); deep++) {
                String row = piece.get(layer).get(deep);
                for (int side = 0; side < row.length(); side++) {
                    if (row.charAt(side) != ' ') {
                        drawn.get(at.getY() + layer).get(at.getZ() + deep).setCharAt(at.getX() + side, row.charAt(side));
                    }
                }
            }
        }
    }

    int width() {
        return width(layers);
    }

    private static int width(List<List<String>> layers) {
        return layers.stream().flatMap(List::stream).mapToInt(String::length).max().orElse(0);
    }

    int depth() {
        return depth(layers);
    }

    private static int depth(List<List<String>> layers) {
        return layers.stream().mapToInt(List::size).max().orElse(0);
    }

    private String at(int side, int layer, int deep) {
        List<String> rows = layer >= 0 && layer < layers.size() ? layers.get(layer) : List.of();
        return deep >= rows.size() || side >= rows.get(deep).length() ? " " : rows.get(deep).substring(side, side + 1);
    }

    void column(WorldGenLevel level, BlockPos ground, int side, int deep, Direction inward) {
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(ground.getX(), 61, ground.getZ()));
        this.ground.filter(patch -> 0.5 + GradientNoise.sample(level.getSeed(), ground.getX() / PATCH, ground.getZ() / PATCH) < patch.chance())
                .ifPresent(patch -> level.setBlock(ground, patch.blocks().getState(level, random, ground), 2));
        for (int layer = 0; layer < Math.max(sunk + HEADROOM, layers.size()); layer++) {
            BlockPos pos = ground.above(layer - sunk + 1);
            Optional<Mark> mark = Optional.ofNullable(key.get(at(side, layer, deep))).filter(found -> random.nextFloat() < found.chance());
            if (mark.isEmpty()) {
                if (layer >= sunk && !level.isEmptyBlock(pos)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
                continue;
            }
            BlockState state = Room.rotated(mark.get().block().getState(level, random, pos), inward);
            level.setBlock(pos, state, 2);
            if (!state.hasProperty(BlockStateProperties.BED_PART)) {
                level.getChunk(pos).markPosForPostprocessing(pos);
            }
            Room.fill(level, pos, mark.get().data());
        }
    }

    Optional<Integer> signed(int side, int deep) {
        for (int layer = 0; layer < layers.size(); layer++) {
            if (sign.equals(Optional.of(at(side, layer, deep)))) {
                return Optional.of(layer - sunk + 1);
            }
        }
        return Optional.empty();
    }
}
