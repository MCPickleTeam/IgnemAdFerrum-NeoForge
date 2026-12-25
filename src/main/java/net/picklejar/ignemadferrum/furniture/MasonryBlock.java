package net.picklejar.ignemadferrum.furniture;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class MasonryBlock extends Block {
    public static final MapCodec<MasonryBlock> CODEC = simpleCodec(MasonryBlock::new);
    public static final int REACH = 15;

    public MasonryBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public void onBlockStateChange(LevelReader level, BlockPos pos, BlockState oldState, BlockState newState) {
        redraw(level, pos, newState);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        redraw(level, pos, state);
    }

    private static void redraw(LevelReader reader, BlockPos pos, BlockState state) {
        if (reader instanceof Level level && level.isClientSide()) {
            for (Direction way : Direction.values()) {
                level.sendBlockUpdated(pos.relative(way, REACH), state, state, Block.UPDATE_ALL);
            }
        }
    }
}
