package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

record Fields(SettlementType type, long seed, Plots plots, AtomicReference<Acres> drawn) {
    static Fields of(SettlementType type, long seed, Settlements.Site site, Plots plots) {
        return new Fields(type, seed ^ site.centre().asLong(), plots, new AtomicReference<>());
    }

    Acres acres(Terrain terrain) {
        Acres acres = drawn.get();
        if (acres == null) {
            synchronized (drawn) {
                acres = drawn.get();
                if (acres == null) {
                    acres = Acres.survey(type, seed, plots, terrain);
                    drawn.set(acres);
                }
            }
        }
        return acres;
    }

    void sow(WorldGenLevel level, ChunkGenerator generator, Terrain terrain, Lanes lanes, BoundingBox area) {
        Acres acres = acres(terrain);
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                int kind = acres.at(x, z);
                BlockPos ground = kind == Acres.NONE || lanes.claimed(x, z) || lanes.edge(x, z) <= 0.5 ? null
                        : soil(level, terrain, x, z);
                if (ground == null) {
                    continue;
                }
                RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(x, 2, z));
                if (kind == Acres.BED) {
                    continue;
                }
                lanes.claim(lanes.index(x, z), 1.0);
                if (kind == Acres.TRACK) {
                    if (plots.ruin().isEmpty() || !plots.ruin().get().overgrown(level.getSeed(), x, z)) {
                        level.setBlock(ground, type.fields().track().getState(level, random, ground), 2);
                    }
                } else if (kind == Acres.HEDGE || kind == Acres.BLOOM) {
                    hedge(level, generator, random, ground, kind == Acres.HEDGE);
                } else {
                    Acres.Parcel parcel = acres.parcels().get(kind - Acres.FIRST);
                    crop(level, generator, random, plots.ruin().map(ruin -> ruin.garden(parcel.crop()))
                                    .orElseGet(() -> type.fields().crops().get(parcel.crop())), ground,
                            parcel.acrossX() ? x : z);
                }
            }
        }
    }

    private void hedge(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos ground, boolean outer) {
        Hedge hedge = type.fields().hedge();
        if (outer) {
            RandomSource part = RandomSource.create(seed ^ Mth.getSeed(Math.floorDiv(ground.getX(), hedge.stretch()), 5,
                    Math.floorDiv(ground.getZ(), hedge.stretch())));
            BlockStateProvider row = hedge.rows().get(part.nextInt(hedge.rows().size()));
            if (random.nextFloat() < hedge.chance()) {
                Fence.put(level, random, row, ground.above());
            }
        } else if (hedge.tree().isPresent() && random.nextFloat() < hedge.treeChance()) {
            hedge.tree().get().value().place(level, generator, random, ground.above());
        } else if (random.nextFloat() < hedge.bloomChance()) {
            plant(level, random, hedge.bloom(), ground.above());
        }
    }

    boolean grows(Terrain terrain, int x, int z) {
        return acres(terrain).at(x, z) != Acres.NONE;
    }

    static BlockPos soil(WorldGenLevel level, Terrain terrain, int x, int z) {
        BlockPos ground = new BlockPos(x, terrain.found(level, x, z), z);
        return !terrain.wet(x, z) && level.getBlockState(ground).is(BlockTags.SUBSTRATE_OVERWORLD)
                && level.getBlockState(ground.above()).canBeReplaced() ? ground : null;
    }

    static void crop(WorldGenLevel level, ChunkGenerator generator, RandomSource random, Crop crop,
                             BlockPos ground, int across) {
        boolean row = Math.floorMod(across, crop.rows()) == 0;
        if (crop.tree().isPresent()) {
            if (Math.floorMod(ground.getX(), crop.rows()) == 0 && Math.floorMod(ground.getZ(), crop.rows()) == 0
                    && random.nextFloat() < crop.density()) {
                crop.tree().get().value().place(level, generator, random, ground.above());
            }
            return;
        }
        BlockStateProvider soil = row ? crop.furrow() : crop.soil();
        level.setBlock(ground, soil.getState(level, random, ground), 2);
        if (!row && random.nextFloat() < crop.density()) {
            crop.plant().ifPresent(plant -> plant(level, random, plant, ground.above()));
        }
    }

    static void plant(WorldGenLevel level, RandomSource random, BlockStateProvider plant, BlockPos pos) {
        plant(level, plant.getState(level, random, pos), pos);
    }

    static void plant(WorldGenLevel level, BlockState state, BlockPos pos) {
        level.setBlock(pos, state, 2);
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            level.setBlock(pos.above(), state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 2);
        }
    }

    public record Style(int width, int depth, int extent, double sway, float chance, int maxSlope, int smallest,
                        BlockStateProvider track, int trackWidth, Hedge hedge, List<Crop> crops) {
        static final Codec<Style> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(12, 128).fieldOf("width").forGetter(Style::width),
                Codec.intRange(8, 96).fieldOf("depth").forGetter(Style::depth),
                Codec.intRange(0, 256).fieldOf("extent").forGetter(Style::extent),
                Codec.doubleRange(0.0, 16.0).fieldOf("sway").forGetter(Style::sway),
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Style::chance),
                Codec.intRange(0, 64).fieldOf("max_slope").forGetter(Style::maxSlope),
                Codec.intRange(0, 16384).fieldOf("smallest").forGetter(Style::smallest),
                BlockStateProvider.CODEC.fieldOf("track").forGetter(Style::track),
                Codec.intRange(0, 8).fieldOf("track_width").forGetter(Style::trackWidth),
                Hedge.CODEC.fieldOf("hedge").forGetter(Style::hedge),
                ExtraCodecs.nonEmptyList(Crop.CODEC.listOf()).fieldOf("crops").forGetter(Style::crops)
        ).apply(instance, Style::new));

        int reach() {
            return Plots.DEEPEST + depth;
        }
    }

    public record Hedge(int width, int stretch, float chance, List<BlockStateProvider> rows, float bloomChance,
                        BlockStateProvider bloom, float treeChance,
                        Optional<Holder<ConfiguredFeature<?, ?>>> tree) {
        static final Codec<Hedge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, 6).fieldOf("width").forGetter(Hedge::width),
                Codec.intRange(1, 64).fieldOf("stretch").forGetter(Hedge::stretch),
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Hedge::chance),
                ExtraCodecs.nonEmptyList(BlockStateProvider.CODEC.listOf()).fieldOf("rows").forGetter(Hedge::rows),
                Codec.floatRange(0.0F, 1.0F).fieldOf("bloom_chance").forGetter(Hedge::bloomChance),
                BlockStateProvider.CODEC.fieldOf("bloom").forGetter(Hedge::bloom),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("tree_chance", 0.0F).forGetter(Hedge::treeChance),
                ConfiguredFeature.CODEC.optionalFieldOf("tree").forGetter(Hedge::tree)
        ).apply(instance, Hedge::new));
    }

    public record Crop(int weight, boolean grain, int rows, float density, BlockStateProvider soil, BlockStateProvider furrow,
                       Optional<BlockStateProvider> plant, Optional<Holder<ConfiguredFeature<?, ?>>> tree) {
        static final Codec<Crop> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("weight").forGetter(Crop::weight),
                Codec.BOOL.optionalFieldOf("grain", false).forGetter(Crop::grain),
                Codec.intRange(2, 32).fieldOf("rows").forGetter(Crop::rows),
                Codec.floatRange(0.0F, 1.0F).fieldOf("density").forGetter(Crop::density),
                BlockStateProvider.CODEC.fieldOf("soil").forGetter(Crop::soil),
                BlockStateProvider.CODEC.fieldOf("furrow").forGetter(Crop::furrow),
                BlockStateProvider.CODEC.optionalFieldOf("plant").forGetter(Crop::plant),
                ConfiguredFeature.CODEC.optionalFieldOf("tree").forGetter(Crop::tree)
        ).apply(instance, Crop::new));
    }
}
