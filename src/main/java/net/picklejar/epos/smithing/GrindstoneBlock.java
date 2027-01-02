package net.picklejar.epos.smithing;

import net.picklejar.epos.furniture.Sittable;
import net.picklejar.epos.furniture.Seat;
import net.picklejar.epos.furniture.PairBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.picklejar.epos.combat.Stamina;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;
import org.jspecify.annotations.Nullable;

public class GrindstoneBlock extends PairBlock implements EntityBlock, Sittable {
    private static final VoxelShape STOOL = Block.box(4, 0, 4, 12, 8, 12);
    private static final VoxelShape SHAPE = Block.box(1, 0, 2, 15, 16, 14);
    private static final VoxelShape SIDEWAYS = Block.box(2, 0, 1, 14, 16, 15);
    private static final double TURN_COST = 1.5;

    public GrindstoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Direction toOther(BlockState state) {
        Direction stool = state.getValue(FACING);
        return state.getValue(PART) == BedPart.HEAD ? stool : stool.getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState stool = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(PART, BedPart.FOOT);
        BlockPos stone = context.getClickedPos().relative(toOther(stool));
        return context.getLevel().getBlockState(stone).canBeReplaced(context) && context.getLevel().getWorldBorder().isWithinBounds(stone)
                && standsOn(context.getLevel(), context.getClickedPos()) && standsOn(context.getLevel(), stone) ? stool : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide()) {
            level.setBlock(pos.relative(toOther(state)), state.cycle(PART), 3);
        }
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public boolean backed() {
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART) == BedPart.FOOT ? STOOL : state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE : SIDEWAYS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == BedPart.HEAD ? new GrindstoneBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == Smithing.GRINDSTONE_ENTITY.get() ? (world, pos, at, entity) -> GrindstoneBlockEntity.tick(world, pos, at, (GrindstoneBlockEntity) entity) : null;
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
        return level.getBlockEntity(pos) instanceof GrindstoneBlockEntity wheel && wheel.triggerEvent(id, data);
    }

    private BlockPos stool(BlockState state, BlockPos pos) {
        return state.getValue(PART) == BedPart.FOOT ? pos : pos.relative(toOther(state));
    }

    public static @Nullable GrindstoneBlockEntity at(@Nullable Entity sitter) {
        if (sitter == null || !(sitter.getVehicle() instanceof Seat seat)) {
            return null;
        }
        BlockState state = seat.level().getBlockState(seat.blockPosition());
        return state.getBlock() instanceof GrindstoneBlock block && state.getValue(PART) == BedPart.FOOT
                && seat.level().getBlockEntity(seat.blockPosition().relative(block.toOther(state))) instanceof GrindstoneBlockEntity wheel ? wheel : null;
    }

    public static void work(ServerPlayer player, float along, boolean press, boolean push) {
        GrindstoneBlockEntity wheel = at(player);
        if (wheel != null) {
            wheel.work(player, Mth.clamp(Float.isFinite(along) ? along : 0, 0, 1), press, push);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        InteractionResult sat = Seat.sit(level, stool(state, pos), state.getValue(FACING).getOpposite(), player);
        if (sat.consumesAction() && !level.isClientSide()) {
            player.sendOverlayMessage(Component.translatable("smithing.epos.grind_how", Component.keybind("key.forward"), Component.keybind("key.use")));
        }
        return sat;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!SimpleSmithing.on() || !Edge.has(stack) || player.isPassenger()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        if (Edge.broken(stack) || Edge.of(stack) >= 1) {
            player.sendOverlayMessage(Component.translatable(Edge.broken(stack) ? "smithing.epos.edge_broken" : "smithing.epos.edge_keen"));
            return InteractionResult.SUCCESS;
        }
        float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
        if (!Stamina.spend(player, TURN_COST * (1 - 0.5 * skill))) {
            return InteractionResult.SUCCESS;
        }
        Edge.hone(stack);
        BlockPos stone = state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(toOther(state));
        level.blockEvent(stone, this, 1, 0);
        server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4F, 1.1F + server.getRandom().nextFloat() * 0.3F);
        Direction to = state.getValue(FACING);
        server.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5 + to.getStepX() * 0.3, pos.getY() + 0.95, pos.getZ() + 0.5 + to.getStepZ() * 0.3,
                5, 0.05, 0.03, 0.05, 0.25);
        player.sendOverlayMessage(Component.translatable("smithing.epos.edge_now", Math.round(Edge.of(stack) * 100)));
        return InteractionResult.SUCCESS;
    }
}
