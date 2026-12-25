package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.function.Function;
import net.picklejar.ignemadferrum.timing.model.BlockPredicates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SegmentableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

public class GroundLitterBlock extends Block implements SegmentableBlock {
    public static final MapCodec<GroundLitterBlock> CODEC = simpleCodec(GroundLitterBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty SNOWY = BlockStateProperties.SNOWY;
    public static final DataMapType<Item, Block> LAYS_DOWN = DataMapType.builder(
            Identifier.fromNamespaceAndPath("iaf", "lays_down"), Registries.ITEM, BuiltInRegistries.BLOCK.byNameCodec())
            .synced(BuiltInRegistries.BLOCK.byNameCodec(), true).build();
    private final Function<BlockState, VoxelShape> shapes;

    public GroundLitterBlock(Properties properties) {
        super(properties.noOcclusion().noCollision().instabreak().replaceable().randomTicks());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(AMOUNT, 1).setValue(SNOWY, false));
        shapes = getShapeForEachState(getShapeCalculator(FACING, AMOUNT));
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(LAYS_DOWN));
        NeoForge.EVENT_BUS.addListener(GroundLitterBlock::layDown);
    }

    private static void layDown(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK) {
            return;
        }
        UseOnContext use = event.getUseOnContext();
        Player player = use.getPlayer();
        ItemStack stack = use.getItemInHand();
        Block litter = stack.typeHolder().getData(LAYS_DOWN);
        if (player == null || litter == null || !(litter.asItem() instanceof BlockItem item)) {
            return;
        }
        InteractionResult result = item.place(new BlockPlaceContext(player, use.getHand(), new ItemStack(item),
                new BlockHitResult(use.getClickLocation(), use.getClickedFace(), use.getClickedPos(), use.isInside())));
        if (result.consumesAction()) {
            stack.consume(1, player);
            event.cancelWithResult(result);
        }
    }

    public static BlockState scattered(BlockState state, RandomSource random) {
        if (!state.hasProperty(FACING) || !state.hasProperty(AMOUNT)) {
            return state;
        }
        int roll = random.nextInt(10);
        return state.setValue(FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random))
                .setValue(AMOUNT, roll < 4 ? 1 : roll < 7 ? 2 : roll < 9 ? 3 : 4);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AMOUNT, SNOWY);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean snowy = state.getValue(SNOWY);
        if (snowy ? level.getBrightness(LightLayer.BLOCK, pos) > 11
                : level.isRaining() && level.canSeeSky(pos) && level.getBrightness(LightLayer.BLOCK, pos) < 10
                        && level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel())) {
            level.setBlockAndUpdate(pos, state.setValue(SNOWY, !snowy));
        }
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        for (var entry : BuiltInRegistries.ITEM.getDataMap(LAYS_DOWN).entrySet()) {
            if (entry.getValue() == this) {
                return new ItemStack(BuiltInRegistries.ITEM.getValue(entry.getKey()));
            }
        }
        return super.getCloneItemStack(level, pos, state, includeData);
    }

    public boolean heaps(ItemStack stack) {
        return false;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return heaps(stack) || BlockPredicates.builds(stack) ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            int amount = state.getValue(AMOUNT);
            for (ItemStack drop : Block.getDrops(state.setValue(AMOUNT, 1), server, pos, null, player, ItemStack.EMPTY)) {
                if (!player.getInventory().add(drop)) {
                    player.drop(drop, false);
                }
            }
            BlockState left = amount > 1 ? state.setValue(AMOUNT, amount - 1)
                    : state.getValue(SNOWY) && Blocks.SNOW.defaultBlockState().canSurvive(level, pos) ? Blocks.SNOW.defaultBlockState() : Blocks.AIR.defaultBlockState();
            level.setBlockAndUpdate(pos, left);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.3F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack tool, boolean willHarvest, FluidState fluid) {
        boolean gone = super.onDestroyedByPlayer(state, level, pos, player, tool, willHarvest, fluid);
        if (gone && state.getValue(SNOWY) && Blocks.SNOW.defaultBlockState().canSurvive(level, pos)) {
            level.setBlock(pos, Blocks.SNOW.defaultBlockState(), 3);
        }
        return gone;
    }

    @Override
    public double getShapeHeight() {
        return 2.0;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return canBeReplaced(state, context, AMOUNT) || !context.getItemInHand().is(asItem()) && super.canBeReplaced(state, context);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return getStateForPlacement(context, this, AMOUNT, FACING);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.apply(state);
    }
}
