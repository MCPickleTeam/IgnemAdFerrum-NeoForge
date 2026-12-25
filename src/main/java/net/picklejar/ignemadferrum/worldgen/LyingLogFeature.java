package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

public final class LyingLogFeature extends Feature<LyingLogFeature.Config> {
    private static final int ROOM = 5;

    public record Config(TagKey<Block> ground, BlockStateProvider log, IntProvider length) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.codec(Registries.BLOCK).fieldOf("ground").forGetter(Config::ground),
                BlockStateProvider.CODEC.fieldOf("log").forGetter(Config::log),
                IntProviders.codec(1, 8).fieldOf("length").forGetter(Config::length)
        ).apply(instance, Config::new));
    }

    public LyingLogFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Direction along = roomy(context, Direction.Axis.X) >= roomy(context, Direction.Axis.Z) ? Direction.EAST : Direction.SOUTH;
        int length = context.config().length().sample(random);
        for (int i = 0; i < length; i++) {
            BlockPos pos = context.origin().relative(along, i);
            if (!lies(context, pos)) {
                return false;
            }
        }
        BlockState log = context.config().log().getState(level, random, context.origin())
                .trySetValue(BlockStateProperties.AXIS, along.getAxis());
        for (int i = 0; i < length; i++) {
            level.setBlock(context.origin().relative(along, i), log, 2);
        }
        for (int i = 0; i < length; i++) {
            BlockPos pos = context.origin().relative(along, i);
            level.setBlock(pos, Block.updateFromNeighbourShapes(log, level, pos), 2);
        }
        return true;
    }

    private static int roomy(FeaturePlaceContext<Config> context, Direction.Axis axis) {
        int room = 0;
        for (int i = -ROOM; i <= ROOM; i++) {
            room += lies(context, context.origin().relative(axis, i)) ? 1 : 0;
        }
        return room;
    }

    private static boolean lies(FeaturePlaceContext<Config> context, BlockPos pos) {
        return context.level().getBlockState(pos).canBeReplaced() && context.level().getFluidState(pos).isEmpty()
                && context.level().getBlockState(pos.below()).is(context.config().ground());
    }
}
