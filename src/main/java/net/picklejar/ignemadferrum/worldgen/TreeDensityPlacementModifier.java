package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

public final class TreeDensityPlacementModifier extends PlacementModifier {
    private static final long NOISE_SEED_SALT = 0x6A09E667F3BCC909L;
    private static final NormalNoise.NoiseParameters NOISE_PARAMETERS =
            new NormalNoise.NoiseParameters(-5, 1.0, 0.5, 0.25);
    private static final Map<Long, NormalNoise> NOISE_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(8, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, NormalNoise> eldest) {
                    return size() > 8;
                }
            });

    public static final MapCodec<TreeDensityPlacementModifier> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.intRange(-2048, 2048).fieldOf("full_density_below_y")
                            .forGetter(modifier -> modifier.fullDensityBelowY),
                    Codec.intRange(-2048, 2048).fieldOf("zero_density_at_y")
                            .forGetter(modifier -> modifier.zeroDensityAtY),
                    Codec.intRange(0, 64).fieldOf("max_neighbor_height_difference")
                            .forGetter(modifier -> modifier.maxNeighborHeightDifference),
                    Codec.doubleRange(0.0, 1.0).fieldOf("base_density")
                            .forGetter(modifier -> modifier.baseDensity),
                    Codec.doubleRange(0.0001, 1.0).fieldOf("noise_scale")
                            .forGetter(modifier -> modifier.noiseScale),
                    Codec.doubleRange(0.0, 1.0).fieldOf("noise_strength")
                            .forGetter(modifier -> modifier.noiseStrength)
            ).apply(instance, TreeDensityPlacementModifier::new));
    public static final PlacementModifierType<TreeDensityPlacementModifier> TYPE = () -> CODEC;

    private final int fullDensityBelowY;
    private final int zeroDensityAtY;
    private final int maxNeighborHeightDifference;
    private final double baseDensity;
    private final double noiseScale;
    private final double noiseStrength;

    private TreeDensityPlacementModifier(int fullDensityBelowY, int zeroDensityAtY,
                                         int maxNeighborHeightDifference, double baseDensity,
                                         double noiseScale, double noiseStrength) {
        if (fullDensityBelowY >= zeroDensityAtY) {
            throw new IllegalArgumentException("Tree density fade height must be above its full-density height");
        }
        this.fullDensityBelowY = fullDensityBelowY;
        this.zeroDensityAtY = zeroDensityAtY;
        this.maxNeighborHeightDifference = maxNeighborHeightDifference;
        this.baseDensity = baseDensity;
        this.noiseScale = noiseScale;
        this.noiseStrength = noiseStrength;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        int x = pos.getX();
        int z = pos.getZ();
        int surfaceY = context.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        if (surfaceY >= zeroDensityAtY) {
            return Stream.empty();
        }

        if (!context.getBlockState(new BlockPos(x, surfaceY, z)).is(BlockTags.DIRT)) {
            return Stream.empty();
        }

        int[] neighborHeights = {
                context.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x - 1, z) - 1,
                context.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x + 1, z) - 1,
                context.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z - 1) - 1,
                context.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z + 1) - 1
        };
        if (!TreeDensity.isGentleSlope(surfaceY, neighborHeights, maxNeighborHeightDifference)) {
            return Stream.empty();
        }

        double noiseValue = noiseForSeed(context.getLevel().getSeed())
                .getValue(x * noiseScale, 0.0, z * noiseScale);
        double density = TreeDensity.atHeight(surfaceY, fullDensityBelowY, zeroDensityAtY,
                baseDensity, noiseValue, noiseStrength);
        return random.nextFloat() < density ? Stream.of(new BlockPos(x, surfaceY + 1, z)) : Stream.empty();
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }

    private static NormalNoise noiseForSeed(long seed) {
        synchronized (NOISE_CACHE) {
            return NOISE_CACHE.computeIfAbsent(seed, noiseSeed -> NormalNoise.create(
                    RandomSource.create(noiseSeed ^ NOISE_SEED_SALT), NOISE_PARAMETERS));
        }
    }
}