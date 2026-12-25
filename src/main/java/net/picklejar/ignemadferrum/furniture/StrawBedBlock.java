package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class StrawBedBlock extends BedBlock {
    public static final double THICK = 3.0 / 16;
    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, THICK * 16);

    public StrawBedBlock(Properties properties) {
        super(DyeColor.YELLOW, properties.noOcclusion());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Straw(pos, state);
    }

    public static final class Straw extends BlockEntity {
        public Straw(BlockPos pos, BlockState state) {
            super(Furniture.STRAW_BED_ENTITY.get(), pos, state);
        }
    }
}
