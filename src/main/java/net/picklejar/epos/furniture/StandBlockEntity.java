package net.picklejar.epos.furniture;

import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.equipment.Carried;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
import net.picklejar.epos.entity.Theft;
import net.picklejar.epos.equipment.WornSync;

public final class StandBlockEntity extends BlockEntity {
    private final List<ItemStack> items;
    private List<String> worn;
    private List<ItemStack> carried;

    public StandBlockEntity(BlockPos pos, BlockState state) {
        super(Furniture.STAND_ENTITY.get(), pos, state);
        items = new ArrayList<>(Collections.nCopies(((Stand) state.getBlock()).places(), ItemStack.EMPTY));
    }

    public List<ItemStack> items() {
        return items;
    }

    public ItemStack item(int place) {
        return items.get(place);
    }

    public List<String> worn() {
        if (worn == null) {
            worn = WornSync.entries(items);
        }
        return worn;
    }

    public List<ItemStack> carried() {
        if (carried == null) {
            carried = Carried.hung(item(EquipmentSlotKind.BAG.ordinal()), item(EquipmentSlotKind.BELT.ordinal()), ItemStack.EMPTY);
        }
        return carried;
    }

    public ItemStack set(int place, ItemStack stack) {
        ItemStack before = items.set(place, stack);
        changed();
        return before;
    }

    public void changed() {
        worn = null;
        carried = null;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        List<ItemStack> kept = input.read("Items", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < items.size(); i++) {
            items.set(i, i < kept.size() ? kept.get(i) : ItemStack.EMPTY);
        }
        worn = null;
        carried = null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Items", ItemStack.OPTIONAL_CODEC.listOf(), items);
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
            items.forEach(stack -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), Theft.free(stack)));
        }
    }
}
