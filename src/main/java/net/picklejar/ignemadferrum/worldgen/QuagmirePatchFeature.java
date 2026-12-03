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
        // The first block above the ground must be water with water beside it. The disk then turns the bed
        // under the water into quagmire; the quagmire on dry land is the marsh rim of the surface rule instead.
        int waterY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        if (!isWater(level, new BlockPos(x, waterY, z)) || !hasAdjacentWater(level, new BlockPos(x, waterY, z))) {
            return false;
        }
        int groundY = waterY - 1;
        FeaturePlaceContext<DiskConfiguration> groundContext = new FeaturePlaceContext<>(context.topFeature(), level,
                context.chunkGenerator(), context.random(), new BlockPos(x, groundY, z), context.config());
        return super.place(groundContext);
    }

    @Override
    protected boolean placeColumn(DiskConfiguration config, WorldGenLevel level, RandomSource random,
                                  int top, int bottom, BlockPos.MutableBlockPos pos) {
        // only columns under water, and only below their bed
        int waterY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ());
        if (!isWater(level, new BlockPos(pos.getX(), waterY, pos.getZ()))) {
            return false;
        }
        boolean placedAny = false;
        boolean placedAbove = false;
        for (int y = Math.min(top, waterY - 1); y > bottom; y--) {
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
