package net.picklejar.epos.furniture;

import net.picklejar.epos.equipment.StandMenu;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.picklejar.epos.equipment.EquipmentSlotKind;

public class ArmourStandBlock extends PairBlock implements EntityBlock, Stand {
    private static final VoxelShape BELOW = Block.box(3, 0, 3, 13, 16, 13);
    private static final VoxelShape ABOVE = Block.box(2, 0, 4, 14, 17, 12);
    private static final VoxelShape ABOVE_ASIDE = Block.box(4, 0, 2, 12, 17, 14);
    private static final double CHEST = 13.5 / 16;
    private static final double NECK = 25.5 / 16;

    public ArmourStandBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Direction toOther(BlockState state) {
        return state.getValue(PART) == BedPart.HEAD ? Direction.UP : Direction.DOWN;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return context.getLevel().isInsideBuildHeight(context.getClickedPos().above()) && context.getLevel().getBlockState(context.getClickedPos().above()).canBeReplaced(context)
                && standsOn(context.getLevel(), context.getClickedPos()) ? defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()) : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(PART) == BedPart.FOOT ? level.getBlockState(pos.below()).is(this) : standsOn(level, pos);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART) == BedPart.HEAD ? BELOW : state.getValue(FACING).getAxis() == Direction.Axis.Z ? ABOVE : ABOVE_ASIDE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == BedPart.HEAD ? new StandBlockEntity(pos, state) : null;
    }

    @Override
    public int places() {
        return EquipmentSlotKind.values().length;
    }

    @Override
    public BlockPos keeper(BlockState state, BlockPos pos) {
        return state.getValue(PART) == BedPart.HEAD ? pos : pos.below();
    }

    @Override
    public List<Integer> toPut(ItemStack stack, Vec3 at) {
        List<Integer> places = new ArrayList<>();
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (kind.accepts(stack)) {
                places.add(kind.ordinal());
            }
        }
        return places;
    }

    static List<Integer> under(double high) {
        int zone = high > NECK ? 0 : high > CHEST ? 1 : 2;
        List<EquipmentSlotKind> found = new ArrayList<>();
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            int own = kind == EquipmentSlotKind.TABARD ? 1 : kind.row == 0 ? 0 : kind.row <= 2 ? 1 : 2;
            if (own == zone) {
                found.add(kind);
            }
        }
        found.sort(Comparator.comparingInt((EquipmentSlotKind kind) -> kind == EquipmentSlotKind.TABARD ? 9 : kind.layer).reversed());
        return found.stream().map(Enum::ordinal).toList();
    }

    @Override
    public List<Integer> toTake(Vec3 at) {
        return under(at.y);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return Stand.put(this, stack, state, level, pos, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive()) {
            return Stand.take(this, state, level, pos, player, hit);
        }
        if (player instanceof ServerPlayer && level.getBlockEntity(keeper(state, pos)) instanceof StandBlockEntity stand) {
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new StandMenu(id, inventory, stand), getName()),
                    buffer -> buffer.writeBlockPos(stand.getBlockPos()));
        }
        return InteractionResult.SUCCESS;
    }
}
