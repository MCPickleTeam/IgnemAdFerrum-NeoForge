package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.picklejar.ignemadferrum.worldgen.settlement.Settlements;

public final class OutsideSettlementsFilter extends PlacementFilter {
    public static final MapCodec<OutsideSettlementsFilter> CODEC = Codec.intRange(0, 32).fieldOf("radius")
            .xmap(OutsideSettlementsFilter::new, filter -> filter.radius);
    public static final PlacementModifierType<OutsideSettlementsFilter> TYPE = () -> CODEC;

    private final int radius;

    private OutsideSettlementsFilter(int radius) {
        this.radius = radius;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        ServerLevel level = context.getLevel().getLevel();
        return !level.structureManager().shouldGenerateStructures()
                || !Settlements.of(level).keeps(pos.getX(), pos.getZ(), radius);
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
