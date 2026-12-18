package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.theroer.datacraft.common.data.StoneVariants;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

public final class GroundLitterFeature extends Feature<GroundLitterFeature.Config> {
    public record Config(Optional<Block> block, Optional<String> onStone, int depth) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("block").forGetter(Config::block),
                Codec.STRING.optionalFieldOf("on_stone").forGetter(Config::onStone),
                Codec.intRange(1, 64).optionalFieldOf("depth", 12).forGetter(Config::depth)).apply(instance, Config::new));
    }

    public GroundLitterFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        Block litter = context.config().block().orElseGet(() -> pebble(context));
        if (litter == null) {
            return false;
        }
        WorldGenLevel level = context.level();
        BlockPos pos = context.origin();
        BlockState state = GroundLitterBlock.scattered(litter.defaultBlockState(), context.random());
        if (state.hasProperty(GroundLitterBlock.SNOWY) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY()
                && level.getBiome(pos).value().shouldSnow(level, pos)) {
            state = state.setValue(GroundLitterBlock.SNOWY, true);
        }
        return state.canSurvive(level, pos) && level.setBlock(pos, state, 2);
    }

    private static Block pebble(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        BlockPos.MutableBlockPos below = context.origin().mutable();
        for (int i = 0; i < context.config().depth(); i++) {
            BlockState ground = level.getBlockState(below.move(0, -1, 0));
            if (!ground.getFluidState().isEmpty()) {
                return null;
            }
            String variant = StoneVariants.of(context.config().onStone().orElse(""), BuiltInRegistries.BLOCK.getKey(ground.getBlock()).toString());
            if (variant != null) {
                return BuiltInRegistries.BLOCK.getValue(Identifier.parse(variant));
            }
        }
        return null;
    }
}
