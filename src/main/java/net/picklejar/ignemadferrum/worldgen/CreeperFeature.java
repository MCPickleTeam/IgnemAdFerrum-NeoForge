package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

public final class CreeperFeature extends Feature<CreeperFeature.Config> {
    private static final TagKey<Block> GROUND =
            TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("substrate_overworld"));
    private static final int STEP = 3;

    public record Config(Block block, int tries, int spread, int climb, boolean onlyWalls, Optional<BlockStateProvider> weeds)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Config::block),
                Codec.intRange(1, 256).fieldOf("tries").forGetter(Config::tries),
                Codec.intRange(0, 8).fieldOf("spread").forGetter(Config::spread),
                Codec.intRange(0, 16).fieldOf("climb").forGetter(Config::climb),
                Codec.BOOL.optionalFieldOf("only_walls", false).forGetter(Config::onlyWalls),
                BlockStateProvider.CODEC.optionalFieldOf("weeds").forGetter(Config::weeds)
        ).apply(instance, Config::new));
    }

    public CreeperFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Config config = context.config();
        boolean grown = false;
        for (int i = 0; i < config.tries(); i++) {
            BlockPos pos = settle(level, context.origin().offset(offset(random, config.spread()), 0, offset(random, config.spread())));
            if (pos != null) {
                grown |= creep(level, random, config, pos);
            }
        }
        return grown;
    }

    private static int offset(RandomSource random, int spread) {
        return random.nextInt(spread + 1) - random.nextInt(spread + 1);
    }

    private static BlockPos settle(WorldGenLevel level, BlockPos from) {
        for (int y = STEP; y >= -STEP; y--) {
            BlockPos pos = from.above(y);
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).is(GROUND)) {
                return pos;
            }
        }
        return null;
    }

    private static boolean creep(WorldGenLevel level, RandomSource random, Config config, BlockPos pos) {
        BlockState state = climbing(level, pos, config.block().defaultBlockState());
        boolean wall = state != config.block().defaultBlockState();
        if (config.onlyWalls() && !wall) {
            return false;
        }
        if (config.weeds().isPresent() && random.nextBoolean()) {
            BlockState weed = config.weeds().get().getState(level, random, pos);
            return weed.canSurvive(level, pos) && level.setBlock(pos, weed, 2);
        }
        if (!MultifaceBlock.canAttachTo(level, pos, Direction.DOWN)) {
            return false;
        }
        level.setBlock(pos, state.setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true), 2);
        for (int up = 1, height = wall ? random.nextInt(config.climb() + 1) : 0; up <= height; up++) {
            BlockPos above = pos.above(up);
            BlockState higher = climbing(level, above, config.block().defaultBlockState());
            if (!level.isEmptyBlock(above) || higher == config.block().defaultBlockState()) {
                break;
            }
            level.setBlock(above, higher, 2);
        }
        return true;
    }

    private static BlockState climbing(WorldGenLevel level, BlockPos pos, BlockState bare) {
        BlockState state = bare;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState wall = level.getBlockState(pos.relative(side));
            if (!wall.is(GROUND) && !wall.is(BlockTags.LEAVES) && MultifaceBlock.canAttachTo(level, pos, side)) {
                state = state.setValue(MultifaceBlock.getFaceProperty(side), true);
            }
        }
        return state;
    }
}
