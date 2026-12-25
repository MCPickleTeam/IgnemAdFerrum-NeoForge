package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

public final class UnderTreesFilter extends PlacementFilter {
    public static final MapCodec<UnderTreesFilter> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(0, 8).optionalFieldOf("reach", 2).forGetter(filter -> filter.reach),
            TagKey.codec(Registries.BLOCK).optionalFieldOf("leaves", BlockTags.LEAVES).forGetter(filter -> filter.leaves),
            Codec.BOOL.optionalFieldOf("open", false).forGetter(filter -> filter.open)
    ).apply(instance, UnderTreesFilter::new));
    public static final PlacementModifierType<UnderTreesFilter> TYPE = () -> CODEC;

    private final int reach;
    private final TagKey<Block> leaves;
    private final boolean open;

    private UnderTreesFilter(int reach, TagKey<Block> leaves, boolean open) {
        this.reach = reach;
        this.leaves = leaves;
        this.open = open;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        if (open && leaves(context, pos, 0, 0, BlockTags.LEAVES)) {
            return false;
        }
        return leaves(context, pos, 0, 0) || reach > 0 && (leaves(context, pos, reach, 0) || leaves(context, pos, -reach, 0)
                || leaves(context, pos, 0, reach) || leaves(context, pos, 0, -reach));
    }

    private boolean leaves(PlacementContext context, BlockPos pos, int dx, int dz) {
        return leaves(context, pos, dx, dz, leaves);
    }

    private static boolean leaves(PlacementContext context, BlockPos pos, int dx, int dz, TagKey<Block> kind) {
        int top = context.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX() + dx, pos.getZ() + dz) - 1;
        return top > pos.getY() && context.getBlockState(new BlockPos(pos.getX() + dx, top, pos.getZ() + dz)).is(kind);
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
