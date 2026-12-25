package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

public final class RiverShoreFilter extends PlacementFilter {
    public static final MapCodec<RiverShoreFilter> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("min").forGetter(filter -> filter.min),
            Codec.INT.fieldOf("max").forGetter(filter -> filter.max),
            Stretch.CODEC.optionalFieldOf("stretch").forGetter(filter -> filter.stretch)
    ).apply(instance, RiverShoreFilter::new));
    public static final PlacementModifierType<RiverShoreFilter> TYPE = () -> CODEC;

    private final int min;
    private final int max;
    private final Optional<Stretch> stretch;

    private RiverShoreFilter(int min, int max, Optional<Stretch> stretch) {
        this.min = min;
        this.max = max;
        this.stretch = stretch;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        double shore = runtime.map().riverShoreAt(pos.getX(), pos.getZ(), runtime.seed());
        if (shore < min || shore > max) {
            return false;
        }
        if (stretch.isEmpty()) {
            return true;
        }
        double value = runtime.map().riverStretchAt(pos.getX(), pos.getZ(), stretch.get().kind(), runtime.seed());
        return value >= stretch.get().from() && value <= stretch.get().to();
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }

    private record Stretch(int kind, double from, double to) {
        private static final Codec<Stretch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("kind").forGetter(Stretch::kind),
                Codec.DOUBLE.optionalFieldOf("from", 0.0).forGetter(Stretch::from),
                Codec.DOUBLE.optionalFieldOf("to", 1.0).forGetter(Stretch::to)
        ).apply(instance, Stretch::new));
    }
}
