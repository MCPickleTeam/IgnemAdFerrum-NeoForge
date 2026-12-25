package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ChimneyBlock extends Block {
    private static final double HOLE = 10.0;
    private static final int REACH = 6;

    private final VoxelShape shape;

    public ChimneyBlock(Properties properties, double width) {
        super(properties.noOcclusion());
        shape = Shapes.join(Block.column(width, 0.0, 16.0), Block.column(HOLE, 0.0, 16.0), BooleanOp.ONLY_FIRST);
    }

    public static boolean above(Level level, BlockPos fire) {
        BlockPos.MutableBlockPos pos = fire.mutable();
        for (int up = 0; up < REACH; up++) {
            BlockState state = level.getBlockState(pos.move(Direction.UP));
            if (state.getBlock() instanceof ChimneyBlock) {
                return true;
            }
            if (state.isSolidRender()) {
                return false;
            }
        }
        return false;
    }

    public static void draw(Level level, BlockPos pos, float draught) {
        RandomSource random = level.getRandom();
        if (random.nextFloat() < draught) {
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, pos.getX() + 0.45 + random.nextDouble() * 0.1,
                    pos.getY() + 0.6, pos.getZ() + 0.45 + random.nextDouble() * 0.1, 0.0, 0.07, 0.0);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }
}
