package net.picklejar.ignemadferrum.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LeavesBlock.class)
public abstract class LeavesBlockMixin extends Block {
    @Unique
    private static final Vec3 IAF_PUSHING_THROUGH = new Vec3(0.45, 0.75, 0.45);
    @Unique
    private static final int IAF_RUSTLE_TICKS = 9;
    @Unique
    private static final double IAF_STILL = 1.0E-4;

    private LeavesBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape whole = super.getCollisionShape(state, level, pos, context);
        boolean parts = context instanceof EntityCollisionContext seen && seen.getEntity() instanceof Player
                && (context.isDescending() || !context.isAbove(whole, pos, true));
        return parts ? Shapes.empty() : whole;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        super.entityInside(state, level, pos, entity, effects, precise);
        if (!(entity instanceof Player player) || player.isSpectator()) {
            return;
        }
        player.makeStuckInBlock(state, IAF_PUSHING_THROUGH);
        BlockPos feet = player.blockPosition();
        boolean leads = pos.equals(feet) || pos.equals(feet.above()) && !(level.getBlockState(feet).getBlock() instanceof LeavesBlock);
        if (!level.isClientSide() && leads && player.tickCount % IAF_RUSTLE_TICKS == 0 && player.getKnownMovement().lengthSqr() > IAF_STILL) {
            SoundType grass = SoundType.GRASS;
            level.playSound(null, pos, grass.getStepSound(), SoundSource.BLOCKS, grass.getVolume() * 0.5F,
                    grass.getPitch() * (0.85F + level.getRandom().nextFloat() * 0.3F));
        }
    }
}
