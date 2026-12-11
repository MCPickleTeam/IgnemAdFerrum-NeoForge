package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A clay ingot mould with the ingot poured into it, glowing as it sets and cools. */
public class MouldBlockEntity extends BlockEntity {
    private ItemStack ingot = ItemStack.EMPTY;
    /** Client time (ms) it was poured, for the pour to settle. */
    public long laidAt;
    private boolean loadedOnce;

    public MouldBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.MOULD_ENTITY.get(), pos, state);
    }

    public ItemStack ingot() {
        return ingot;
    }

    public void setIngot(ItemStack ingot) {
        this.ingot = ingot;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        boolean was = ingot.isEmpty();
        ingot = input.read("Ingot", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        if (loadedOnce && was && !ingot.isEmpty()) {
            laidAt = System.currentTimeMillis();
        }
        loadedOnce = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Ingot", ItemStack.OPTIONAL_CODEC, ingot);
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
        if (level != null && !ingot.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), ingot);
        }
    }
}
