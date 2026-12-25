package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

import java.util.Optional;

public final class HeapFeature extends Feature<HeapFeature.Config> {
    private static final int UNEVEN = 2;
    private static final double LITTER_REACH = 1.6;

    public record Config(TagKey<Block> ground, BlockStateProvider blocks, Optional<BlockStateProvider> caps,
                         Optional<BlockStateProvider> litter, float litterChance, IntProvider height, double slope)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.codec(Registries.BLOCK).fieldOf("ground").forGetter(Config::ground),
                BlockStateProvider.CODEC.fieldOf("blocks").forGetter(Config::blocks),
                BlockStateProvider.CODEC.optionalFieldOf("caps").forGetter(Config::caps),
                BlockStateProvider.CODEC.optionalFieldOf("litter").forGetter(Config::litter),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("litter_chance", 0.0F).forGetter(Config::litterChance),
                IntProviders.codec(1, 6).fieldOf("height").forGetter(Config::height),
                Codec.doubleRange(0.5, 4.0).fieldOf("slope").forGetter(Config::slope)
        ).apply(instance, Config::new));
    }

    public HeapFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Config config = context.config();
        int height = config.height().sample(random);
        double stretchX = Mth.nextDouble(random, 0.8, 1.3);
        double stretchZ = Mth.nextDouble(random, 0.8, 1.3);
        int reach = Mth.ceil(height / config.slope() / 0.8 + LITTER_REACH);
        boolean placed = false;
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                BlockPos foot = foot(level, config, context.origin().offset(x, 0, z));
                if (foot == null) {
                    continue;
                }
                double away = Math.hypot(x * stretchX, z * stretchZ);
                double tall = height - away * config.slope() + (away == 0.0 ? 0.0 : random.nextDouble() * 0.8 - 0.4);
                int whole = Math.max(0, Mth.floor(tall));
                for (int up = 0; up < whole; up++) {
                    level.setBlock(foot.above(up), config.blocks().getState(level, random, foot.above(up)), 2);
                }
                BlockPos top = foot.above(whole);
                if (tall - whole >= 0.4 && config.caps().isPresent()) {
                    level.setBlock(top, config.caps().get().getState(level, random, top), 2);
                } else if (whole == 0 && away * config.slope() < height + LITTER_REACH && random.nextFloat() < config.litterChance()) {
                    config.litter().map(litter -> litter.getState(level, random, foot)).filter(litter -> litter.canSurvive(level, foot))
                            .ifPresent(litter -> level.setBlock(foot, litter, 2));
                }
                placed |= whole > 0;
            }
        }
        return placed;
    }

    private static BlockPos foot(WorldGenLevel level, Config config, BlockPos near) {
        for (int down = -UNEVEN; down <= UNEVEN; down++) {
            BlockPos pos = near.below(down);
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).is(config.ground())) {
                return pos;
            }
        }
        return null;
    }
}
