package net.picklejar.ignemadferrum.furniture;

import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

public class LongBannerItem extends BannerItem {
    public LongBannerItem(Block block, Properties properties) {
        super(block, block, properties);
    }

    @Override
    protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = getBlock().getStateForPlacement(context);
        return state != null && canPlace(context.getLevel(), state, context.getClickedPos())
                && context.getLevel().isUnobstructed(state, context.getClickedPos(), CollisionContext.empty()) ? state : null;
    }
}
