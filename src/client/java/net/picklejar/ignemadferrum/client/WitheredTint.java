package net.picklejar.ignemadferrum.client;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.state.BlockState;

public final class WitheredTint implements BlockTintSource {
    private static final int STRAW = 0xFFC9B982;
    private static final float GREENEST = 0.45F;
    private static final float DRIEST = 0.8F;
    private static final int SHADES = 8;

    @Override
    public int color(BlockState state) {
        return faded(GrassColor.getDefaultColor(), (GREENEST + DRIEST) / 2);
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        float shade = Math.floorMod(Mth.getSeed(pos) >> 16, SHADES) / (float) (SHADES - 1);
        return faded(BiomeColors.getAverageGrassColor(level, pos), Mth.lerp(shade, GREENEST, DRIEST));
    }

    private static int faded(int grass, float dryness) {
        return ARGB.srgbLerp(dryness, ARGB.opaque(grass), STRAW);
    }
}
