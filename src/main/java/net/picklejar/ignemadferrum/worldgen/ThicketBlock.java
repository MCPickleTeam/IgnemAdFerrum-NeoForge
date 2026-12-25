package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;

public class ThicketBlock extends LeavesBlock {
    private static final MapCodec<ThicketBlock> CODEC = simpleCodec(ThicketBlock::new);

    public ThicketBlock(Properties properties) {
        super(0, properties);
        registerDefaultState(defaultBlockState().setValue(PERSISTENT, true));
    }

    @Override
    public MapCodec<? extends ThicketBlock> codec() {
        return CODEC;
    }

    @Override
    protected void spawnFallingLeavesParticle(Level level, BlockPos pos, RandomSource random) {
    }
}
