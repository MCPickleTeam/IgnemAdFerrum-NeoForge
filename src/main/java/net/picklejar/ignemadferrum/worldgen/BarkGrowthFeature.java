package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

public final class BarkGrowthFeature extends Feature<BarkGrowthFeature.Config> {
    private static final TagKey<Block> GROUND =
            TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("substrate_overworld"));
    private static final int STEP = 3;

    public record Config(Block block, TagKey<Block> on, int reach, int from, int to, double trunks, double cover)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Config::block),
                TagKey.codec(Registries.BLOCK).fieldOf("on").forGetter(Config::on),
                Codec.intRange(0, 7).fieldOf("reach").forGetter(Config::reach),
                Codec.intRange(0, 32).fieldOf("from").forGetter(Config::from),
                Codec.intRange(0, 32).fieldOf("to").forGetter(Config::to),
                Codec.doubleRange(0.0, 1.0).fieldOf("trunks").forGetter(Config::trunks),
                Codec.doubleRange(0.0, 1.0).fieldOf("cover").forGetter(Config::cover)
        ).apply(instance, Config::new));
    }

    public BarkGrowthFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Config config = context.config();
        boolean grown = false;
        for (int x = -config.reach(); x <= config.reach(); x++) {
            for (int z = -config.reach(); z <= config.reach(); z++) {
                BlockPos foot = foot(level, context.origin().offset(x, 0, z), config.on());
                if (foot != null && random.nextDouble() < config.trunks()) {
                    grown |= cover(level, random, config, foot);
                }
            }
        }
        return grown;
    }

    private static BlockPos foot(WorldGenLevel level, BlockPos from, TagKey<Block> on) {
        for (int y = STEP; y >= -STEP; y--) {
            BlockPos pos = from.above(y);
            if (level.getBlockState(pos).is(on) && level.getBlockState(pos.below()).is(GROUND)) {
                return pos;
            }
        }
        return null;
    }

    private static boolean cover(WorldGenLevel level, RandomSource random, Config config, BlockPos foot) {
        boolean grown = false;
        for (int up = config.from(); up <= config.to(); up++) {
            BlockPos trunk = foot.above(up);
            if (!level.getBlockState(trunk).is(config.on())) {
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                double chance = side == Direction.NORTH ? Math.sqrt(config.cover()) : config.cover();
                BlockPos pos = trunk.relative(side);
                BlockState there = level.getBlockState(pos);
                if (random.nextDouble() < chance && (there.isAir() || there.is(config.block()))) {
                    BlockState state = there.isAir() ? config.block().defaultBlockState() : there;
                    level.setBlock(pos, state.setValue(MultifaceBlock.getFaceProperty(side.getOpposite()), true), 2);
                    grown = true;
                }
            }
        }
        return grown;
    }
}
