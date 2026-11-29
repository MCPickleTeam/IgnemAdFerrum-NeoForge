package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.DiskFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.DiskConfiguration;

public final class QuagmirePatchFeature extends DiskFeature {
    public QuagmirePatchFeature(Codec<DiskConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<DiskConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos placement = context.origin();
        int x = placement.getX();
        int z = placement.getZ();
        int waterY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        BlockPos waterPos = new BlockPos(x, waterY, z);
        if (!isWater(level, waterPos) || !hasAdjacentWater(level, waterPos)) {
            return false;
        }

        FeaturePlaceContext<DiskConfiguration> waterContext = new FeaturePlaceContext<>(context.topFeature(), level,
                context.chunkGenerator(), context.random(), waterPos, context.config());
        return super.place(waterContext);
    }

    @Override
    protected boolean placeColumn(DiskConfiguration config, WorldGenLevel level, RandomSource random,
                                  int top, int bottom, BlockPos.MutableBlockPos pos) {
        boolean placedAny = false;
        boolean placedAbove = false;
        for (int y = top; y > bottom; y--) {
            pos.setY(y);
            if (!config.target().test(level, pos)) {
                placedAbove = false;
                continue;
            }
            if (random.nextInt(3) == 0) {
                continue;
            }

            BlockState state = config.stateProvider().getOptionalState(level, random, pos);
            if (state != null) {
                level.setBlock(pos, state, 2);
                if (!placedAbove) {
                    markAboveForPostProcessing(level, pos);
                }
                placedAny = true;
                placedAbove = true;
            }
        }
        return placedAny;
    }

    private static boolean hasAdjacentWater(WorldGenLevel level, BlockPos center) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && isWater(level, center.offset(dx, 0, dz))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isWater(WorldGenLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }
}