package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record RoadStyle(List<Look> looks, Optional<BlockStateProvider> step, int width, float ragged, float winding, Bridge bridge,
                        Optional<Roadside> roadside, Optional<Camp.Style> camps) {
    public static final Codec<RoadStyle> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.nonEmptyList(Look.CODEC.listOf()).fieldOf("looks").forGetter(RoadStyle::looks),
            BlockStateProvider.CODEC.optionalFieldOf("step").forGetter(RoadStyle::step),
            Codec.intRange(1, 7).fieldOf("width").forGetter(RoadStyle::width),
            Codec.floatRange(0.0F, 2.0F).optionalFieldOf("ragged", 0.5F).forGetter(RoadStyle::ragged),
            Codec.floatRange(0.0F, 4.0F).optionalFieldOf("winding", 1.0F).forGetter(RoadStyle::winding),
            Bridge.CODEC.fieldOf("bridge").forGetter(RoadStyle::bridge),
            Roadside.CODEC.optionalFieldOf("roadside").forGetter(RoadStyle::roadside),
            Camp.Style.CODEC.optionalFieldOf("camps").forGetter(RoadStyle::camps)
    ).apply(instance, RoadStyle::new));

    Look look(WorldGenLevel level, BlockPos pos, BlockState soil, double closeness) {
        return looks.stream().filter(look -> look.fits(level, pos, soil, closeness)).findFirst().orElse(looks.getLast());
    }

    public record Look(Optional<HolderSet<Biome>> biomes, Optional<HolderSet<Block>> soil, float near, BlockStateProvider surface,
                       Optional<Patch> rim, Optional<BlockStateProvider> edge, Optional<Patch> tuft, List<Side> sides) {
        static final Codec<Look> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).optionalFieldOf("biomes").forGetter(Look::biomes),
                RegistryCodecs.homogeneousList(Registries.BLOCK).optionalFieldOf("soil").forGetter(Look::soil),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("near", 0.0F).forGetter(Look::near),
                BlockStateProvider.CODEC.fieldOf("surface").forGetter(Look::surface),
                Patch.CODEC.optionalFieldOf("rim").forGetter(Look::rim),
                BlockStateProvider.CODEC.optionalFieldOf("edge").forGetter(Look::edge),
                Patch.CODEC.optionalFieldOf("tuft").forGetter(Look::tuft),
                Side.CODEC.listOf().optionalFieldOf("sides", List.of()).forGetter(Look::sides)
        ).apply(instance, Look::new));

        private boolean fits(WorldGenLevel level, BlockPos pos, BlockState ground, double closeness) {
            return closeness >= near && (soil.isEmpty() || ground.is(soil.get()))
                    && (biomes.isEmpty() || biomes.get().contains(level.getBiome(pos)));
        }
    }

    public record Patch(BlockStateProvider blocks, float chance) {
        static final Codec<Patch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("blocks").forGetter(Patch::blocks),
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Patch::chance)
        ).apply(instance, Patch::new));
    }

    public record Side(Holder<ConfiguredFeature<?, ?>> feature, float chance, int from, int to) {
        static final Codec<Side> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ConfiguredFeature.CODEC.fieldOf("feature").forGetter(Side::feature),
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Side::chance),
                Codec.intRange(1, Trail.BANK).fieldOf("from").forGetter(Side::from),
                Codec.intRange(1, Trail.BANK).fieldOf("to").forGetter(Side::to)
        ).apply(instance, Side::new));
    }

    public record Bridge(WeightedList<Timber> timbers, Piece deck, Piece edge, Piece rail, Piece post, int longest, Pattern bay,
                         Optional<Piece> cap, Optional<Piece> step, Optional<Arch> arch, Optional<Cover> cover) {
        static final Codec<Bridge> CODEC = RecordCodecBuilder.<Bridge>create(instance -> instance.group(
                WeightedList.nonEmptyCodec(Timber.CODEC).fieldOf("timbers").forGetter(Bridge::timbers),
                Piece.CODEC.fieldOf("deck").forGetter(Bridge::deck),
                Piece.CODEC.fieldOf("edge").forGetter(Bridge::edge),
                Piece.CODEC.fieldOf("rail").forGetter(Bridge::rail),
                Piece.CODEC.fieldOf("post").forGetter(Bridge::post),
                Codec.intRange(0, 128).fieldOf("longest").forGetter(Bridge::longest),
                Pattern.CODEC.fieldOf("bay").forGetter(Bridge::bay),
                Piece.CODEC.optionalFieldOf("cap").forGetter(Bridge::cap),
                Piece.CODEC.optionalFieldOf("step").forGetter(Bridge::step),
                Arch.CODEC.optionalFieldOf("arch").forGetter(Bridge::arch),
                Cover.CODEC.optionalFieldOf("cover").forGetter(Bridge::cover)
        ).apply(instance, Bridge::new)).validate(Bridge::check);

        private static DataResult<Bridge> check(Bridge bridge) {
            List<Piece> pieces = new ArrayList<>(List.of(bridge.deck, bridge.edge, bridge.rail, bridge.post));
            bridge.cap.ifPresent(pieces::add);
            bridge.step.ifPresent(pieces::add);
            pieces.addAll(bridge.bay.key.values());
            bridge.cover.ifPresent(cover -> pieces.addAll(cover.roof.key.values()));
            for (Weighted<Timber> timber : bridge.timbers.unwrap()) {
                for (Piece piece : pieces) {
                    if (!timber.value().parts.containsKey(piece.part)) {
                        return DataResult.error(() -> "Bridge timber has no part '" + piece.part + "'");
                    }
                }
            }
            return DataResult.success(bridge);
        }

        Timber timber(Router.Point start) {
            return timbers.getRandomOrThrow(RandomSource.create(Mth.getSeed(start.x(), 6, start.z())));
        }
    }

    public record Timber(Map<String, Block> parts) {
        static final Codec<Timber> CODEC = Codec.unboundedMap(Codec.STRING, BuiltInRegistries.BLOCK.byNameCodec())
                .xmap(Timber::new, Timber::parts);

        BlockState of(Piece piece) {
            BlockState state = parts.get(piece.part).defaultBlockState();
            for (Map.Entry<String, String> entry : piece.properties.entrySet()) {
                Property<?> property = state.getBlock().getStateDefinition().getProperty(entry.getKey());
                state = property == null ? state : with(state, property, entry.getValue());
            }
            return state;
        }

        private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
            return property.getValue(value).map(found -> state.setValue(property, found)).orElse(state);
        }
    }

    public record Piece(String part, Map<String, String> properties) {
        static final Codec<Piece> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("part").forGetter(Piece::part),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("properties", Map.of()).forGetter(Piece::properties)
        ).apply(instance, Piece::new));
    }

    public record Pattern(Map<String, Piece> key, List<List<String>> slices) {
        static final Codec<Pattern> CODEC = RecordCodecBuilder.<Pattern>create(instance -> instance.group(
                Codec.unboundedMap(Codec.string(1, 1), Piece.CODEC).fieldOf("key").forGetter(Pattern::key),
                Codec.STRING.listOf().listOf(1, 16).fieldOf("slices").forGetter(Pattern::slices)
        ).apply(instance, Pattern::new)).validate(Pattern::check);

        private static DataResult<Pattern> check(Pattern pattern) {
            return pattern.slices.stream().flatMap(List::stream).flatMapToInt(String::chars)
                    .filter(mark -> mark != ' ' && !pattern.key.containsKey(String.valueOf((char) mark))).boxed().findFirst()
                    .map(mark -> DataResult.<Pattern>error(() -> "Pattern has no key for '" + (char) (int) mark + "'"))
                    .orElseGet(() -> DataResult.success(pattern));
        }

        int length() {
            return slices.size();
        }

        int height() {
            return slices.stream().mapToInt(List::size).max().orElse(0);
        }

        int reach() {
            return slices.stream().flatMap(List::stream).mapToInt(String::length).max().orElse(0) - 1;
        }

        Optional<Piece> at(int along, int up, int out) {
            List<String> slice = slices.get(Math.floorMod(along, slices.size()));
            return up >= slice.size() || out >= slice.get(up).length() ? Optional.empty()
                    : Optional.ofNullable(key.get(String.valueOf(slice.get(up).charAt(out))));
        }
    }

    public record Arch(float chance, int least, IntProvider rise) {
        static final Codec<Arch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Arch::chance),
                Codec.intRange(4, 128).fieldOf("least").forGetter(Arch::least),
                IntProviders.codec(1, 8).fieldOf("rise").forGetter(Arch::rise)
        ).apply(instance, Arch::new));

        int rise(Router.Point start, int length) {
            RandomSource random = RandomSource.create(Mth.getSeed(start.x(), 2, start.z()));
            return length < least || random.nextFloat() >= chance ? 0 : rise.sample(random);
        }
    }

    public record Cover(float chance, int least, int most, int above, Pattern roof) {
        static final Codec<Cover> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Cover::chance),
                Codec.intRange(1, 128).fieldOf("least").forGetter(Cover::least),
                Codec.intRange(1, 128).fieldOf("most").forGetter(Cover::most),
                Codec.intRange(1, 8).fieldOf("above").forGetter(Cover::above),
                Pattern.CODEC.fieldOf("roof").forGetter(Cover::roof)
        ).apply(instance, Cover::new));
    }

    public record Roadside(int reach, BlockStateProvider fence, float fenceChance,
                           int stretch, BlockStateProvider props, float propChance) {
        static final Codec<Roadside> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, 256).fieldOf("reach").forGetter(Roadside::reach),
                BlockStateProvider.CODEC.fieldOf("fence").forGetter(Roadside::fence),
                Codec.floatRange(0.0F, 1.0F).fieldOf("fence_chance").forGetter(Roadside::fenceChance),
                Codec.intRange(2, 64).fieldOf("stretch").forGetter(Roadside::stretch),
                BlockStateProvider.CODEC.fieldOf("props").forGetter(Roadside::props),
                Codec.floatRange(0.0F, 1.0F).fieldOf("prop_chance").forGetter(Roadside::propChance)
        ).apply(instance, Roadside::new));
    }
}
