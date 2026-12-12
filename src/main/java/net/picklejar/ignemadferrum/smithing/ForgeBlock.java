package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * The forge, worked by hand in the world: charcoal goes in with a right click, fire with flint and steel, pieces of
 * metal go in and come out with tongs (cold ones by hand). Its coals glow by its heat (GLOW 0 dead, 1 red, 2 orange,
 * 3 white).
 */
public class ForgeBlock extends BaseEntityBlock {
    public static final MapCodec<ForgeBlock> CODEC = simpleCodec(ForgeBlock::new);
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 3);
    // how high the bed in the hearth is: 0 an empty hearth .. 8 full to the rim (a layer of two pieces each)
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 8);
    // whether its top layer is ash (the coal all burnt) rather than coal
    public static final BooleanProperty ASH = BooleanProperty.create("ash");

    public ForgeBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(GLOW) * 4));
        registerDefaultState(stateDefinition.any().setValue(GLOW, 0).setValue(FILL, 0).setValue(ASH, false));
    }

    static int glowOf(float temperature, boolean burning) {
        if (!burning && temperature < 300) {
            return 0;
        }
        return temperature < 800 ? 1 : temperature < 1150 ? 2 : 3;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GLOW, FILL, ASH);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ForgeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, Smithing.FORGE_ENTITY.get(), ForgeBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ForgeBlockEntity forge)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        long now = level.getGameTime();
        if (stack.is(ItemTags.SHOVELS)) {
            // a layer of the bed dug out: coal from the top while there is coal, then the ash under it
            ItemStack dug = forge.dig();
            if (dug.isEmpty()) {
                Smithing.tell(player, forge.burning() ? "smithing.iaf.forge_burning" : "smithing.iaf.forge_empty");
            } else {
                stack.hurtAndBreak(1, player, hand);
                player.getInventory().placeItemBackInInventory(dug);
                forge.showBed();
                level.playSound(null, pos, dug.is(Items.CHARCOAL) ? SoundEvents.GRAVEL_BREAK : SoundEvents.SAND_BREAK,
                        SoundSource.BLOCKS, 0.7F, 1.1F);
                ((ServerLevel) level).sendParticles(ParticleTypes.ASH, pos.getX() + 0.5,
                        pos.getY() + 0.9, pos.getZ() + 0.5, 12, 0.25, 0.05, 0.25, 0.01);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if (stack.is(ItemTags.COALS)) {
            if (forge.addFuel()) {
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.6F, 0.8F);
                forge.showBed();
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
            if (forge.burning() || forge.fuel() <= 0) {
                Smithing.tell(player, forge.burning() ? "smithing.iaf.forge_burning" : "smithing.iaf.forge_no_fuel");
                return InteractionResult.SUCCESS_SERVER;
            }
            // striking a light is not sure: a novice gets it two times in five, a master nearly always (a fire charge always)
            float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
            boolean caught = stack.is(Items.FIRE_CHARGE) || level.getRandom().nextFloat() < 0.4F + 0.45F * skill;
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            if (stack.is(Items.FIRE_CHARGE)) {
                stack.consume(1, player);
            } else {
                stack.hurtAndBreak(1, player, hand);
            }
            if (caught) {
                forge.light();
                forge.showBed();
            } else {
                ((ServerLevel) level).sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.9,
                        pos.getZ() + 0.5, 4, 0.2, 0.05, 0.2, 0.01);
                Smithing.tell(player, "smithing.iaf.light_failed");
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        // a crucible standing in the quarter looked at takes what it can of the hand's charge
        ItemStack crucible = forge.at(forge.quarterAt(hit.getLocation()));
        if (Crucibles.is(crucible) && !stack.isEmpty() && Crucibles.add(crucible, stack)) {
            stack.consume(1, player);
            forge.touch();
            level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.6F, 1.3F);
            return InteractionResult.SUCCESS_SERVER;
        }
        ItemStack tongs = TongsItem.in(player, stack);
        if (tongs != null) {
            ItemStack held = TongsItem.held(tongs);
            if (!held.isEmpty()) {
                if (forge.put(held, forge.quarterAt(hit.getLocation()))) {
                    TongsItem.hold(tongs, ItemStack.EMPTY);
                    level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.6F, 1.2F);
                }
            } else {
                ItemStack piece = forge.take(forge.quarterAt(hit.getLocation()));
                if (!piece.isEmpty()) {
                    TongsItem.hold(tongs, piece);
                }
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if ((Metals.of(stack) != null || Crucibles.is(stack) || Salvage.burnable(stack)) && !Heat.burns(stack, now)) {
            if (forge.put(stack.split(1), forge.quarterAt(hit.getLocation()))) {
                level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.6F, 1.2F);
            } else {
                stack.grow(1);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (TongsItem.in(player, ItemStack.EMPTY) != null) {
            return useItemOn(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, hit);  // tongs in the other hand
        }
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof ForgeBlockEntity forge)) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            // a bare hand into the fire: a cold piece comes out, a hot one burns
            ItemStack piece = forge.take(forge.quarterAt(hit.getLocation()));
            if (!piece.isEmpty()) {
                if (Heat.burns(piece, level.getGameTime())) {
                    forge.put(piece);
                    Smithing.burn(player);
                } else {
                    player.getInventory().placeItemBackInInventory(piece);
                }
                return InteractionResult.SUCCESS_SERVER;
            }
        }
        // reading the fire
        player.sendOverlayMessage(Component.translatable("smithing.iaf.forge_state",
                Math.round(forge.temperature()), forge.fuel(), forge.ash()));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int glow = state.getValue(GLOW);
        if (glow > 0 && random.nextInt(4 - glow + 1) == 0) {
            level.addParticle(glow == 3 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, pos.getX() + 0.2 + random.nextDouble() * 0.6,
                    pos.getY() + 0.95, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.02, 0);
        }
        if (glow > 0 && random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 0, 0.04, 0);
        }
        if (glow > 0 && Features.smoke && random.nextInt(5 - glow) == 0) {
            // the smoke of the fire rising high over the forge, as over a campfire
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, pos.getX() + 0.35 + random.nextDouble() * 0.3,
                    pos.getY() + 1.0, pos.getZ() + 0.35 + random.nextDouble() * 0.3, 0, 0.06, 0);
        }
        if (glow > 0 && random.nextInt(40) == 0) {
            level.playLocalSound(pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.6F, 0.9F, false);
        }
    }
}
