package net.picklejar.ignemadferrum.furniture;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public abstract class StockedBlockEntity extends BlockEntity {
    private @Nullable ResourceKey<LootTable> stock;
    private long seed;

    protected StockedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract void fill(List<ItemStack> items, RandomSource random);

    public void stock(ResourceKey<LootTable> table, long seed) {
        this.stock = table;
        this.seed = seed;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (stock != null && level instanceof ServerLevel server) {
            LootTable table = server.getServer().reloadableRegistries().getLootTable(stock);
            stock = null;
            fill(table.getRandomItems(new LootParams.Builder(server).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                    .create(LootContextParamSets.CHEST), seed), RandomSource.create(seed));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        stock = input.read("Stock", ResourceKey.codec(Registries.LOOT_TABLE)).orElse(null);
        seed = input.getLongOr("StockSeed", 0L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (stock != null) {
            output.store("Stock", ResourceKey.codec(Registries.LOOT_TABLE), stock);
            output.putLong("StockSeed", seed);
        }
    }
}
