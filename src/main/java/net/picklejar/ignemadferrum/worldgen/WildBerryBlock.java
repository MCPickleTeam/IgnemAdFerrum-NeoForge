package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WildBerryBlock extends SweetBerryBushBlock {
    private static final int RIPE = 2;
    private static final int PICKED = 1;
    private static final int SAPLING_HEIGHT = 8;

    private final MapCodec<SweetBerryBushBlock> codec;
    private final VoxelShape sapling;
    private final VoxelShape grown;
    private final boolean thorny;

    public WildBerryBlock(Properties properties, int height, boolean thorny) {
        super(properties);
        this.codec = simpleCodec(other -> new WildBerryBlock(other, height, thorny));
        this.sapling = Block.column(10.0, 0.0, Math.min(height, SAPLING_HEIGHT));
        this.grown = Block.column(14.0, 0.0, height);
        this.thorny = thorny;
    }

    @Override
    public MapCodec<SweetBerryBushBlock> codec() {
        return codec;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(this);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AGE) == 0 ? sapling : grown;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier,
                                boolean precise) {
        if (thorny) {
            super.entityInside(state, level, pos, entity, applier, precise);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) < RIPE) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            dropFromBlockInteractLootTable(server, harvest(), state, null, null, player,
                    (where, stack) -> popResource(where, pos, stack));
            server.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F,
                    0.8F + server.getRandom().nextFloat() * 0.4F);
            BlockState picked = state.setValue(AGE, PICKED);
            server.setBlock(pos, picked, 2);
            server.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, picked));
        }
        return InteractionResult.SUCCESS;
    }

    private ResourceKey<LootTable> harvest() {
        Identifier id = BuiltInRegistries.BLOCK.getKey(this);
        return ResourceKey.create(Registries.LOOT_TABLE, id.withPrefix("harvest/"));
    }
}
