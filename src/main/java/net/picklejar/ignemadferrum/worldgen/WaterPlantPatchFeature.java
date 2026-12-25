package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import dev.theroer.datacraft.neoforge.block.WaterBasedPlantBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;

public final class WaterPlantPatchFeature extends Feature<BlockStateConfiguration> {
    private static final int TRIES = 16;
    private static final int SPREAD = 8;

    public WaterPlantPatchFeature(Codec<BlockStateConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<BlockStateConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        BlockState plant = context.config().state;
        if (!(plant.getBlock() instanceof WaterBasedPlantBlock block)) {
            throw new IllegalStateException("Water plant patch needs a water-based plant, not " + plant);
        }
        boolean placedAny = false;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            int x = origin.getX() + random.nextInt(SPREAD) - random.nextInt(SPREAD);
            int z = origin.getZ() + random.nextInt(SPREAD) - random.nextInt(SPREAD);
            int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, surface - 1, z);
            int depth = 0;
            while (level.getBlockState(pos).is(Blocks.WATER) && level.getFluidState(pos).isSource()) {
                depth++;
                pos.move(Direction.DOWN);
            }
            BlockState rooted = plant.setValue(WaterBasedPlantBlock.WATERLOGGED, depth > 0);
            if (!rooted.canSurvive(level, pos.above())
                    || level.getBiome(pos.above(depth)).value().shouldFreeze(level, pos.above(depth), false)) {
                continue;
            }
            int bottom = pos.getY() + 1;
            int top = surface + random.nextInt(WaterBasedPlantBlock.MAX_HEIGHT_ABOVE_WATER);
            for (int y = bottom; y <= top; y++) {
                pos.setY(y);
                if (y >= surface && !level.isEmptyBlock(pos)) {
                    top = y - 1;
                    break;
                }
                level.setBlock(pos, plant.setValue(WaterBasedPlantBlock.WATERLOGGED, y < surface), 2);
            }
            for (int y = bottom; y <= top; y++) {
                pos.setY(y);
                BlockState standing = level.getBlockState(pos);
                if (standing.is(block)) {
                    level.setBlock(pos, block.withPart(standing, level, pos), 2);
                }
            }
            placedAny = true;
        }
        return placedAny;
    }
}
