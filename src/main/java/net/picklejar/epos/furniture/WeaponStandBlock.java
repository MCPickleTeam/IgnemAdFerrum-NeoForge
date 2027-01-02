package net.picklejar.epos.furniture;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class WeaponStandBlock extends PairBlock implements EntityBlock, Stand {
    public static final int ROW = 4;
    private static final VoxelShape SHAPE = Block.box(0, 0, 1, 16, 22, 14);
    private static final VoxelShape BACK = Block.box(0, 0, 2, 16, 22, 15);
    private static final VoxelShape ASIDE = Block.box(1, 0, 0, 14, 22, 16);
    private static final VoxelShape BACK_ASIDE = Block.box(2, 0, 0, 15, 22, 16);

    public WeaponStandBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE;
            case NORTH -> BACK;
            case EAST -> ASIDE;
            default -> BACK_ASIDE;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == BedPart.HEAD ? new StandBlockEntity(pos, state) : null;
    }

    @Override
    public int places() {
        return 2 * ROW;
    }

    @Override
    public BlockPos keeper(BlockState state, BlockPos pos) {
        return state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(toOther(state));
    }

    static List<Integer> near(Vec3 at) {
        int along = Mth.clamp((int) Math.floor((at.x * 16 - 1.6) / 7.2), 0, ROW - 1);
        return at.z > 0.44 ? List.of(along, along + ROW) : List.of(along + ROW, along);
    }

    @Override
    public List<Integer> toPut(ItemStack stack, Vec3 at) {
        return Stand.weapon(stack) ? near(at) : List.of();
    }

    @Override
    public List<Integer> toTake(Vec3 at) {
        return near(at);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return Stand.put(this, stack, state, level, pos, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return Stand.take(this, state, level, pos, player, hit);
    }
}
