package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

public final class GroundLitterFeature extends Feature<GroundLitterFeature.Config> {
    public static final DataMapType<Block, Block> PEBBLES = DataMapType.builder(
            Identifier.fromNamespaceAndPath("iaf", "pebble"), Registries.BLOCK, BuiltInRegistries.BLOCK.byNameCodec()).build();

    public record Config(Optional<Block> block, int depth) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("block").forGetter(Config::block),
                Codec.intRange(1, 64).optionalFieldOf("depth", 12).forGetter(Config::depth)).apply(instance, Config::new));
    }

    public GroundLitterFeature(Codec<Config> codec) {
        super(codec);
    }

    public static void registerMap(RegisterDataMapTypesEvent event) {
        event.register(PEBBLES);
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
            Block pebble = ground.typeHolder().getData(PEBBLES);
            if (pebble != null) {
                return pebble;
            }
        }
        return null;
    }
}
