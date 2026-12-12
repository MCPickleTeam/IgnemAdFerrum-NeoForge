package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * a drying rack on the wall: three pegs, a bunch of green fiber on each. it dries in a few minutes (not while rain
 * falls on it, quicker in a dry hot place), then you take it off and twist it into twine.
 */
public class FiberRackBlockEntity extends BlockEntity {
    public static final int PEGS = 3;
    // how long a bunch takes to dry, ticks (3 min)
    private static final int DRY_TICKS = 3600;

    private final NonNullList<ItemStack> hung = NonNullList.withSize(PEGS, ItemStack.EMPTY);
    private final int[] drying = new int[PEGS];
    // client time (ms) each peg was last hung on (the bunch swings a bit)
    public final long[] hungAt = new long[PEGS];
    private boolean synced;

    public FiberRackBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.FIBER_RACK_ENTITY.get(), pos, state);
    }

    public NonNullList<ItemStack> hung() {
        return hung;
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("iaf", id)));
    }

    public static boolean green(ItemStack stack) {
        return stack.is(item("plant_fiber").getItem());
    }

    // hangs one bunch of green fiber on the first free peg; false if they're all taken
    public boolean hang(ItemStack fiber) {
        for (int i = 0; i < PEGS; i++) {
            if (hung.get(i).isEmpty()) {
                hung.set(i, fiber.split(1));
                drying[i] = 0;
                changed();
                return true;
            }
        }
        return false;
    }

    // takes the last bunch hung (dry or not), or empty
    public ItemStack take() {
        for (int i = PEGS - 1; i >= 0; i--) {
            if (!hung.get(i).isEmpty()) {
                ItemStack was = hung.get(i);
                hung.set(i, ItemStack.EMPTY);
                drying[i] = 0;
                changed();
                return was;
            }
        }
        return ItemStack.EMPTY;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FiberRackBlockEntity rack) {
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        if (level.isRainingAt(pos) || level.isRainingAt(pos.above())) {
            return;  // rained on: it won't dry
        }
        int step = 20 * (level.getBiome(pos).value().getBaseTemperature() > 1.0F ? 2 : 1);  // hot and dry: twice as quick
        for (int i = 0; i < PEGS; i++) {
            if (!green(rack.hung.get(i))) {
                continue;
            }
            rack.drying[i] += step;
            if (rack.drying[i] >= DRY_TICKS) {
                rack.hung.set(i, item("dried_fiber"));
                rack.drying[i] = 0;
                rack.changed();
            } else {
                rack.setChanged();
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        boolean[] wasEmpty = new boolean[PEGS];
        for (int i = 0; i < PEGS; i++) {
            wasEmpty[i] = hung.get(i).isEmpty();
        }
        for (int i = 0; i < PEGS; i++) {
            hung.set(i, input.read("Peg" + i, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
            drying[i] = input.getIntOr("Drying" + i, 0);
            if (synced && wasEmpty[i] && !hung.get(i).isEmpty()) {
                hungAt[i] = System.currentTimeMillis();
            }
        }
        synced = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        for (int i = 0; i < PEGS; i++) {
            output.store("Peg" + i, ItemStack.OPTIONAL_CODEC, hung.get(i));
            output.putInt("Drying" + i, drying[i]);
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(output);
        return output.buildResult();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, hung);
        }
    }
}
