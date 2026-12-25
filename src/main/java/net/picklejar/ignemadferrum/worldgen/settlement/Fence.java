package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

final class Fence {
    private Fence() {
    }

    static void raise(WorldGenLevel level, Terrain terrain, RandomSource random, BlockStateProvider fence, int x, int z) {
        put(level, random, fence, new BlockPos(x, terrain.found(level, x, z) + 1, z));
    }

    static void put(WorldGenLevel level, RandomSource random, BlockStateProvider fence, BlockPos pos) {
        put(level, fence.getState(level, random, pos), pos);
    }

    static void put(WorldGenLevel level, BlockState fence, BlockPos pos) {
        level.setBlock(pos, fence, 2);
        level.getChunk(pos).markPosForPostprocessing(pos);
    }

    static void soak(WorldGenLevel level, RandomSource random, BlockStateProvider blocks, BlockPos pos) {
        soak(level, blocks.getState(level, random, pos), pos);
    }

    static void soak(WorldGenLevel level, BlockState state, BlockPos pos) {
        level.setBlock(pos, state.trySetValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).is(FluidTags.WATER)), 2);
        level.getChunk(pos).markPosForPostprocessing(pos);
    }
}
