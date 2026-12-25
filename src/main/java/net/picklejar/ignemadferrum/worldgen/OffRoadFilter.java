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

public final class OffRoadFilter extends PlacementFilter {
    public static final MapCodec<OffRoadFilter> CODEC = Codec.intRange(0, 32).fieldOf("reach")
            .xmap(OffRoadFilter::new, filter -> filter.reach);
    public static final PlacementModifierType<OffRoadFilter> TYPE = () -> CODEC;

    private final int reach;

    private OffRoadFilter(int reach) {
        this.reach = reach;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        ServerLevel level = context.getLevel().getLevel();
        return !level.structureManager().shouldGenerateStructures()
                || !Settlements.of(level).onRoad(pos.getX(), pos.getZ(), reach);
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
