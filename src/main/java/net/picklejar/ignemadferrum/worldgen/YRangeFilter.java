package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/** Places a feature only between two absolute heights, inclusive (e.g. only on gorge floors, only by the river). */
public final class YRangeFilter extends PlacementFilter {
    public static final MapCodec<YRangeFilter> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("min").forGetter(filter -> filter.min),
            Codec.INT.fieldOf("max").forGetter(filter -> filter.max)
    ).apply(instance, YRangeFilter::new));
    public static final PlacementModifierType<YRangeFilter> TYPE = () -> CODEC;

    private final int min;
    private final int max;

    private YRangeFilter(int min, int max) {
        this.min = min;
        this.max = max;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        return pos.getY() >= min && pos.getY() <= max;
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
