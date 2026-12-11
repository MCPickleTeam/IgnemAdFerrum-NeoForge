package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.picklejar.ignemadferrum.combat.Stamina;

/**
 * Bellows, set beside a forge with their nose to it: a right click pumps them (the lid goes down and comes back up),
 * blowing the forge hotter. Pumping is work: it costs breath.
 */
public class BellowsBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<BellowsBlock> CODEC = simpleCodec(BellowsBlock::new);
    public static final BooleanProperty PRESSED = BooleanProperty.create("pressed");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 9, 15);
    /** Breath a pump costs a novice (a master pays half). */
    private static final double PUMP_COST = 4.0;

    public BellowsBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PRESSED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PRESSED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // the nose points away from the one placing them (towards the forge in front of them)
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PRESSED)) {
            return InteractionResult.CONSUME;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!Stamina.spend(player, PUMP_COST * (1 - 0.5 * (net.picklejar.ignemadferrum.skills.Skills.level(player, net.picklejar.ignemadferrum.skills.Skill.SMITHING) - 1) / 19.0))) {
            Smithing.tell(player, "smithing.iaf.out_of_breath");
            return InteractionResult.CONSUME;
        }
        level.setBlock(pos, state.setValue(PRESSED, true), 3);
        level.scheduleTick(pos, this, 8);
        level.playSound(null, pos, SoundEvents.HORSE_BREATHE, SoundSource.BLOCKS, 0.9F, 0.55F + level.getRandom().nextFloat() * 0.1F);
        if (level.getBlockEntity(pos.relative(state.getValue(FACING))) instanceof ForgeBlockEntity forge) {
            forge.blow();
        } else if (level.getBlockEntity(pos.relative(state.getValue(FACING))) instanceof BloomeryBlockEntity bloomery) {
            bloomery.blow();                                   // air into the bloomery: it works faster
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PRESSED)) {
            level.setBlock(pos, state.setValue(PRESSED, false), 3);
        }
    }
}
