package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

public final class UnderTreesFilter extends PlacementFilter {
    public static final MapCodec<UnderTreesFilter> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(0, 8).optionalFieldOf("reach", 2).forGetter(filter -> filter.reach)
    ).apply(instance, UnderTreesFilter::new));
    public static final PlacementModifierType<UnderTreesFilter> TYPE = () -> CODEC;

    private final int reach;

    private UnderTreesFilter(int reach) {
        this.reach = reach;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        return leaves(context, pos, 0, 0) || reach > 0 && (leaves(context, pos, reach, 0) || leaves(context, pos, -reach, 0)
                || leaves(context, pos, 0, reach) || leaves(context, pos, 0, -reach));
    }

    private static boolean leaves(PlacementContext context, BlockPos pos, int dx, int dz) {
        int top = context.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX() + dx, pos.getZ() + dz) - 1;
        return top > pos.getY() && context.getBlockState(new BlockPos(pos.getX() + dx, top, pos.getZ() + dz)).is(BlockTags.LEAVES);
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
