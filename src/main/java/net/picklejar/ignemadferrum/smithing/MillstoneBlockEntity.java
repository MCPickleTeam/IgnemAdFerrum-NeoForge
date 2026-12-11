package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A hand millstone with what is put in it to grind, and how far the turning has got with the piece being ground. */
public class MillstoneBlockEntity extends BlockEntity {
    public static final int MAX = 16;
    /** Ticks of grinding one turn of the handle is worth. */
    public static final int TURN = 25;
    private ItemStack input = ItemStack.EMPTY;
    private int progress;
    /** Client time (ms) of the last turn, for the upper stone to spin. */
    public long turnedAt;
    public float angle;

    public MillstoneBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.MILLSTONE_ENTITY.get(), pos, state);
    }

    public ItemStack input() {
        return input;
    }

    /** Puts some of a stack in (the same kind only); how many went in. */
    public int add(ItemStack stack) {
        if (Milling.of(stack) == null || (!input.isEmpty() && !ItemStack.isSameItemSameComponents(input, stack))) {
            return 0;
        }
        int room = MAX - input.getCount();
        int moved = Math.min(room, stack.getCount());
        if (moved <= 0) {
            return 0;
        }
        if (input.isEmpty()) {
            input = stack.copyWithCount(moved);
        } else {
            input.grow(moved);
        }
        changed();
        return moved;
    }

    public ItemStack takeAll() {
        ItemStack out = input;
        input = ItemStack.EMPTY;
        progress = 0;
        changed();
        return out;
    }

    /** A turn of the handle: the grinding goes on; a piece ground through drops what it gives. */
    void turn() {
        Milling.Grind grind = Milling.of(input);
        if (grind == null || level == null) {
            return;
        }
        progress += TURN;
        level.blockEvent(worldPosition, getBlockState().getBlock(), 1, 0);
        if (progress >= grind.time()) {
            progress = 0;
            input.shrink(1);
            for (ItemStack out : grind.roll(level.getRandom())) {
                Block.popResource(level, worldPosition.above(), out);
            }
            if (input.isEmpty()) {
                input = ItemStack.EMPTY;
            }
        }
        changed();
    }

    @Override
    public boolean triggerEvent(int id, int data) {
        if (id == 1) {
            turnedAt = System.currentTimeMillis();
            return true;
        }
        return super.triggerEvent(id, data);
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        input = in.read("Input", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        progress = in.getIntOr("Progress", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("Input", ItemStack.OPTIONAL_CODEC, input);
        out.putInt("Progress", progress);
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
        if (level != null && !input.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY() + 0.5, pos.getZ(), input);
        }
    }
}
