package net.picklejar.epos.smithing;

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
import net.minecraft.world.entity.player.Inventory;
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
import net.picklejar.epos.item.Carrying;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;
import net.picklejar.epos.equipment.TooHeavyTho;

public class AssemblyBenchBlock extends BaseEntityBlock implements net.picklejar.epos.fire.Burning.Paired {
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

    @Override
    public Direction toOther(BlockState state) {
        return besides(state);
    }

    private static Direction besides(BlockState state) {
        Direction side = state.getValue(FACING).getCounterClockWise();
        return state.getValue(PART) == BedPart.HEAD ? side : side.getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos other = context.getClickedPos().relative(besides(defaultBlockState().setValue(FACING, facing)));
        if (!context.getLevel().getBlockState(other).canBeReplaced(context) || !context.getLevel().getWorldBorder().isWithinBounds(other)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, BedPart.HEAD);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide()) {
            level.setBlock(pos.relative(besides(state)), state.setValue(PART, BedPart.FOOT), 3);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (direction == besides(state) && !(neighbour.is(this) && neighbour.getValue(PART) != state.getValue(PART))) {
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
        BlockPos main = state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(besides(state));
        return level.getBlockEntity(main) instanceof AssemblyBenchBlockEntity bench ? bench : null;
    }

    public static int placeAt(BlockState mainState, BlockPos main, Vec3 point) {
        if (!(mainState.getBlock() instanceof AssemblyBenchBlock)) {
            return -1;
        }
        Direction facing = mainState.getValue(FACING);
        Vec3 centre = Vec3.atBottomCenterOf(main);
        double across = (point.x - centre.x) * facing.getStepX() + (point.z - centre.z) * facing.getStepZ();
        return Math.abs(across) > 0.5 || craftingHalf(mainState, main, point) ? -1 : 0;
    }

    public static boolean craftingHalf(BlockState mainState, BlockPos main, Vec3 point) {
        if (!(mainState.getBlock() instanceof AssemblyBenchBlock) || point.y - main.getY() <= 0.6) {
            return false;
        }
        Direction along = mainState.getValue(FACING).getCounterClockWise();
        Vec3 centre = Vec3.atBottomCenterOf(main);
        double a = (point.x - centre.x) * along.getStepX() + (point.z - centre.z) * along.getStepZ();
        return a < 0.5;
    }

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

    public static int shelfAt(BlockState mainState, BlockPos main, BlockHitResult hit) {
        if (!(mainState.getBlock() instanceof AssemblyBenchBlock)) {
            return -1;
        }
        Vec3 point = hit.getLocation();
        if (point.y - main.getY() > 0.6) {
            return -1;
        }
        Direction along = mainState.getValue(FACING).getCounterClockWise();
        Vec3 centre = Vec3.atBottomCenterOf(main);
        double a = (point.x - centre.x) * along.getStepX() + (point.z - centre.z) * along.getStepZ();
        int place = (int) Math.floor((a + 0.5) / (2.0 / AssemblyBenchBlockEntity.SHELF));
        return Math.clamp(place, 0, AssemblyBenchBlockEntity.SHELF - 1);
    }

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
            if (Carrying.kept(stack)) {
                TongsItem.refuse(player, stack);
            } else if (!level.isClientSide() && bench.shelve(shelf, stack)) {
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.5F, 1.4F);
            }
            return InteractionResult.SUCCESS;
        }
        if (hand == InteractionHand.MAIN_HAND && Carrying.kept(stack)) {
            TongsItem.refuse(player, stack);
            return InteractionResult.FAIL;
        }
        boolean half = craftingHalf(bench.getBlockState(), bench.getBlockPos(), hit.getLocation());
        boolean there = Smithing.at(player, bench.getBlockPos());
        if (hand == InteractionHand.MAIN_HAND && (there || !half) && bench.piece().isEmpty() && AssemblyBenchBlockEntity.workable(stack)) {
            if (level.isClientSide()) {
                if (!there) {
                    Smithing.openStation.accept(bench.getBlockPos());
                }
            } else if (!Stations.takenByOther(player, bench.getBlockPos())) {
                layFrom(level, player, bench, stack);
            }
            return InteractionResult.SUCCESS;
        }
        if (half && !(there && works(player, bench))) {
            return hand == InteractionHand.MAIN_HAND ? craft(level, bench.getBlockPos(), player) : InteractionResult.PASS;
        }
        if (!there) {
            if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) {
                Smithing.openStation.accept(bench.getBlockPos());
            }
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (stack.isEmpty() || works(player, bench)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            Smithing.tell(player, bench.piece().isEmpty() ? "smithing.epos.bench_wont" : "smithing.epos.bench_busy");
        }
        return InteractionResult.SUCCESS;
    }

    public static void layFromSlot(Player player, BlockPos station, int slot) {
        if (player.level().getBlockEntity(station) instanceof AssemblyBenchBlockEntity bench && held(player, slot)
                && bench.piece().isEmpty()) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (AssemblyBenchBlockEntity.workable(stack)) {
                layFrom(player.level(), player, bench, stack);
                player.getInventory().setChanged();
            }
        }
    }

    public static void takeToSlot(Player player, BlockPos station, int slot) {
        if (player.level().getBlockEntity(station) instanceof AssemblyBenchBlockEntity bench && !bench.piece().isEmpty()) {
            ItemStack piece = bench.takeAt(0);
            if (held(player, slot) && player.getInventory().getItem(slot).isEmpty()) {
                player.getInventory().setItem(slot, piece);
            } else {
                player.getInventory().placeItemBackInInventory(piece);
            }
            player.level().playSound(null, station, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6F, 1.3F);
        }
    }

    private static boolean held(Player player, int slot) {
        return slot == Inventory.SLOT_OFFHAND || slot == net.picklejar.epos.equipment.RightHand.PLACE || slot >= 0 && slot < Inventory.INVENTORY_SIZE && TooHeavyTho.open(player, slot);
    }

    private static void layFrom(Level level, Player player, AssemblyBenchBlockEntity bench, ItemStack stack) {
        if (Heat.burns(stack, level.getGameTime())) {
            Smithing.tell(player, "smithing.epos.bench_hot");
        } else if (bench.layAt(0, stack.copyWithCount(1))) {
            stack.shrink(1);
            level.playSound(null, bench.getBlockPos(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
        }
    }

    public static boolean works(Player player, AssemblyBenchBlockEntity bench) {
        return bench.canWork(player);
    }

    static void finish(Level level, AssemblyBenchBlockEntity bench, Player player) {
        String kind = bench.planned();
        Carving.Carve carve = Carving.byOption(bench.plannedPart());
        boolean whole = ModularTools.isTool(bench.piece()) && ModularTools.finished(bench.piece());
        boolean armour = MailWork.isPlateArmour(bench.piece());
        if (bench.work(player)) {
            if (!armour && MailWork.isPlateArmour(bench.piece())) {
                player.awardStat(Smithing.ASSEMBLED.get());
                net.picklejar.epos.guide.Guide.did(player, "assembled");
            }
            ToolSlots.Slot slot = ToolSlots.of(kind);
            level.playSound(null, bench.getBlockPos(), slot != null ? SoundEvent.createVariableRangeEvent(slot.sound())
                    : carve != null ? SoundEvent.createVariableRangeEvent(Identifier.parse(carve.sound())) : switch (kind) {
                case "sew" -> SoundEvents.WOOL_PLACE;
                case "weave", "garment", "mend" -> SoundEvents.CHAIN_PLACE;
                case "cut" -> SoundEvents.SHEEP_SHEAR;
                case "rivet" -> SoundEvents.ANVIL_HIT;
                default -> SoundEvents.WOOD_HIT;
            }, SoundSource.BLOCKS, slot != null ? slot.volume() : 0.8F, 1.1F);
            if (ModularTools.headKind(bench.piece()) != null && ModularTools.isTool(bench.piece()) && ModularTools.finished(bench.piece())) {
                net.picklejar.epos.guide.Guide.did(player, ModularTools.axeHead(bench.piece()) ? "assembled_axe" : "assembled_tool");
                if ((!whole || kind.equals(ToolSlots.HEAD)) && !bench.piece().has(Smithing.COUNTED.get())) {
                    bench.piece().set(Smithing.COUNTED.get(), true);
                    bench.setChanged();
                    player.awardStat(Smithing.ASSEMBLED.get());
                    net.picklejar.epos.guide.Guide.did(player, "assembled");
                }
                level.playSound(null, bench.getBlockPos(), SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.6F, 1.0F);
            }
            Skills.gain(player, Skill.SMITHING, 3.0);
        }
    }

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
        if (craftingHalf(bench.getBlockState(), bench.getBlockPos(), hit.getLocation())
                && !(Smithing.at(player, bench.getBlockPos()) && works(player, bench))) {
            return craft(level, bench.getBlockPos(), player);
        }
        if (!Smithing.at(player, bench.getBlockPos())) {
            if (level.isClientSide()) {
                Smithing.openStation.accept(bench.getBlockPos());
            }
            return InteractionResult.SUCCESS;
        }
        if (works(player, bench)) {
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
