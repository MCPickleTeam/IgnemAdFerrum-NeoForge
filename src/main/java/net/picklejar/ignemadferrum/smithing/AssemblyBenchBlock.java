package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * The assembly bench: a wide table two blocks long (placed like a bed: the second half goes to the right of the one
 * placing it). Parts are laid on it one by one with a right click and lie there in a row; an empty hand takes the last
 * one back. Its main half (HEAD) keeps them.
 */
public class AssemblyBenchBlock extends BaseEntityBlock {
    public static final MapCodec<AssemblyBenchBlock> CODEC = simpleCodec(AssemblyBenchBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

    public AssemblyBenchBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.HEAD));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    // where the other half is from this one
    private static Direction toOther(BlockState state) {
        Direction side = state.getValue(FACING).getCounterClockWise();  // the right hand of one facing the bench
        return state.getValue(PART) == BedPart.HEAD ? side : side.getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // facing the one placing it; the second half to their right
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos other = context.getClickedPos().relative(toOther(defaultBlockState().setValue(FACING, facing)));
        if (!context.getLevel().getBlockState(other).canBeReplaced(context) || !context.getLevel().getWorldBorder().isWithinBounds(other)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, BedPart.HEAD);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide()) {
            level.setBlock(pos.relative(toOther(state)), state.setValue(PART, BedPart.FOOT), 3);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        // one half gone, the other goes with it
        if (direction == toOther(state) && !(neighbour.is(this) && neighbour.getValue(PART) != state.getValue(PART))) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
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
        return state.getValue(PART) == BedPart.HEAD ? new AssemblyBenchBlockEntity(pos, state) : null;
    }

    public static AssemblyBenchBlockEntity bench(Level level, BlockPos pos, BlockState state) {
        BlockPos main = state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(toOther(state));
        return level.getBlockEntity(main) instanceof AssemblyBenchBlockEntity bench ? bench : null;
    }

    // the place on the bench (0..5) a point on its top falls on, or -1; main: the bench's main half
    public static int placeAt(BlockState mainState, BlockPos main, Vec3 point) {
        if (!(mainState.getBlock() instanceof AssemblyBenchBlock)) {
            return -1;
        }
        Direction facing = mainState.getValue(FACING);
        Vec3 centre = Vec3.atBottomCenterOf(main);
        double across = (point.x - centre.x) * facing.getStepX() + (point.z - centre.z) * facing.getStepZ();
        return Math.abs(across) > 0.5 || craftingHalf(mainState, main, point) ? -1 : 0;  // one place: the middle of the right half
    }

    // whether a point on the bench's top falls on its left half (the main one, as one faces the bench): a plain
    // workbench, crafting as the vanilla crafting table does; the right half is the assembly bench
    public static boolean craftingHalf(BlockState mainState, BlockPos main, Vec3 point) {
        if (!(mainState.getBlock() instanceof AssemblyBenchBlock) || point.y - main.getY() <= 0.6) {
            return false;
        }
        Direction along = mainState.getValue(FACING).getCounterClockWise();
        Vec3 centre = Vec3.atBottomCenterOf(main);
        double a = (point.x - centre.x) * along.getStepX() + (point.z - centre.z) * along.getStepZ();
        return a < 0.5;
    }

    // opens the left half's crafting grid (3 by 3, the vanilla crafting table's recipes)
    public static void openCrafting(Level level, BlockPos main, Player player) {
        craft(level, main, player);
    }

    private static InteractionResult craft(Level level, BlockPos main, Player player) {
        if (!level.isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BenchCraftingMenu(id, inventory,
                    ContainerLevelAccess.create(level, main)), Component.translatable("container.crafting")));
        }
        return InteractionResult.SUCCESS;
    }

    // the shelf place a point below the top falls on (0..11 along both halves), or -1 if it is not on the shelf (the
    // top, or above it)
    public static int shelfAt(BlockState mainState, BlockPos main, BlockHitResult hit) {
        if (!(mainState.getBlock() instanceof AssemblyBenchBlock)) {
            return -1;
        }
        Vec3 point = hit.getLocation();
        if (point.y - main.getY() > 0.6) {
            return -1;  // the top, not the shelf under it
        }
        Direction along = mainState.getValue(FACING).getCounterClockWise();
        Vec3 centre = Vec3.atBottomCenterOf(main);
        double a = (point.x - centre.x) * along.getStepX() + (point.z - centre.z) * along.getStepZ();
        int place = (int) Math.floor((a + 0.5) / (2.0 / AssemblyBenchBlockEntity.SHELF));
        return Math.clamp(place, 0, AssemblyBenchBlockEntity.SHELF - 1);
    }

    // a right click on the shelf under the top puts what is in hand there (up to eight) or, empty-handed, takes what
    // lies there; elsewhere it steps up to the bench (with anything in hand); at it, a tool or a part of one in hand is
    // laid on the empty bench to be worked on
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        AssemblyBenchBlockEntity bench = bench(level, pos, state);
        if (bench == null) {
            return InteractionResult.PASS;
        }
        int shelf = shelfAt(bench.getBlockState(), bench.getBlockPos(), hit);
        if (shelf >= 0 && hand == InteractionHand.MAIN_HAND) {
            if (stack.isEmpty()) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            if (!level.isClientSide() && bench.shelve(shelf, stack)) {
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.5F, 1.4F);
            }
            return InteractionResult.SUCCESS;
        }
        if (craftingHalf(bench.getBlockState(), bench.getBlockPos(), hit.getLocation())) {
            return hand == InteractionHand.MAIN_HAND ? craft(level, bench.getBlockPos(), player) : InteractionResult.PASS;
        }
        if (!Smithing.at(player, bench.getBlockPos())) {
            if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) {
                Smithing.openStation.accept(bench.getBlockPos());
            }
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (stack.isEmpty() || works(player, bench)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;  // the work picked is done whatever is in hand
        }
        if (!bench.piece().isEmpty() || !AssemblyBenchBlockEntity.workable(stack)) {
            return InteractionResult.PASS;  // one piece at a time, and only what can be worked
        }
        if (!level.isClientSide()) {
            if (Heat.burns(stack, level.getGameTime())) {
                Smithing.tell(player, "smithing.iaf.bench_hot");
            } else if (bench.layAt(0, stack.copyWithCount(1))) {
                stack.shrink(1);
                level.playSound(null, bench.getBlockPos(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
            }
        }
        return InteractionResult.SUCCESS;
    }

    // whether a right click does the work picked in the book (rather than laying or taking the piece)
    public static boolean works(Player player, AssemblyBenchBlockEntity bench) {
        return bench.canWork(player);
    }

    // at the bench the work picked in the book is done (its time held, see SmithingTimers), or empty hands take the piece
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        AssemblyBenchBlockEntity bench = bench(level, pos, state);
        if (bench == null) {
            return InteractionResult.PASS;
        }
        int shelf = shelfAt(bench.getBlockState(), bench.getBlockPos(), hit);
        if (shelf >= 0) {
            if (!level.isClientSide() && !bench.shelf().get(shelf).isEmpty()) {
                player.getInventory().placeItemBackInInventory(bench.unshelve(shelf));
                level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 1.4F);
            }
            return InteractionResult.SUCCESS;
        }
        if (craftingHalf(bench.getBlockState(), bench.getBlockPos(), hit.getLocation())) {
            return craft(level, bench.getBlockPos(), player);
        }
        if (!Smithing.at(player, bench.getBlockPos())) {
            if (level.isClientSide()) {
                Smithing.openStation.accept(bench.getBlockPos());
            }
            return InteractionResult.SUCCESS;
        }
        if (works(player, bench)) {
            if (!level.isClientSide()) {
                String kind = bench.planned();
                Carving.Carve carve = Carving.byOption(bench.plannedPart());
                if (bench.work(player)) {
                    ToolSlots.Slot slot = ToolSlots.of(kind);
                    level.playSound(null, bench.getBlockPos(), slot != null ? SoundEvent.createVariableRangeEvent(slot.sound())
                            : carve != null ? SoundEvent.createVariableRangeEvent(Identifier.parse(carve.sound())) : switch (kind) {
                        case "sew" -> SoundEvents.WOOL_PLACE;
                        case "weave", "garment", "mend" -> SoundEvents.CHAIN_PLACE;
                        case "cut" -> SoundEvents.SHEEP_SHEAR;
                        case "rivet" -> SoundEvents.ANVIL_HIT;
                        default -> SoundEvents.WOOD_HIT;
                    }, SoundSource.BLOCKS, slot != null ? slot.volume() : 0.8F, 1.1F);
                    if (ModularTools.isTool(bench.piece()) && ModularTools.finished(bench.piece())) {
                        level.playSound(null, bench.getBlockPos(), SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.6F, 1.0F);
                    }
                    Skills.gain(player, Skill.SMITHING, 3.0);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (bench.piece().isEmpty() || !player.getMainHandItem().isEmpty() || placeAt(bench.getBlockState(), bench.getBlockPos(), hit.getLocation()) < 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            player.getInventory().placeItemBackInInventory(bench.takeAt(0));
            level.playSound(null, bench.getBlockPos(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6F, 1.3F);
        }
        return InteractionResult.SUCCESS;
    }
}
