package net.picklejar.epos.equipment;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.entity.Theft;
import net.picklejar.epos.furniture.StandBlockEntity;

public final class StandMenu extends EposInventoryMenu {
    public static final int OWN_X = 22;
    public static final int STAND_START = EQUIPMENT_START + EquipmentSlotKind.values().length;
    private final BlockPos pos;
    private final Container hung;

    StandMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, pos, new SimpleContainer(EquipmentSlotKind.values().length));
    }

    public StandMenu(int id, Inventory inventory, StandBlockEntity stand) {
        this(id, inventory, stand.getBlockPos(), new Hung(stand));
    }

    private StandMenu(int id, Inventory inventory, BlockPos pos, Container hung) {
        super(STAND_TYPE.get(), id, inventory, OWN_X);
        this.pos = pos;
        this.hung = hung;
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            addSlot(new Slot(hung, kind.ordinal(), EQUIPMENT_X + kind.column * EQUIPMENT_STEP_X, EQUIPMENT_Y + kind.row * EQUIPMENT_STEP_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return kind.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public void onTake(Player taker, ItemStack stack) {
                    Theft.taken(taker, stack);
                    super.onTake(taker, stack);
                }
            });
        }
    }

    public BlockPos pos() {
        return pos;
    }

    public Slot hungSlot(EquipmentSlotKind kind) {
        return slots.get(STAND_START + kind.ordinal());
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (index >= STAND_START) {
            EquipmentSlotKind kind = EquipmentSlotKind.values()[index - STAND_START];
            takeOff(clicker, slot, stack -> {
                Theft.taken(clicker, stack);
                Slot own = slotOf(kind);
                return !own.hasItem() && own.mayPlace(stack) && moveItemStackTo(stack, EQUIPMENT_START + kind.ordinal(), EQUIPMENT_START + kind.ordinal() + 1, false)
                        || moveItemStackTo(stack, MAIN_START, OFFHAND, false) || moveItemStackTo(stack, HOTBAR_START, MAIN_START, false);
            });
            return ItemStack.EMPTY;
        }
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (!hungSlot(kind).hasItem() && kind.accepts(slot.getItem())) {
                int place = STAND_START + kind.ordinal();
                takeOff(clicker, slot, stack -> moveItemStackTo(stack, place, place + 1, false));
                return ItemStack.EMPTY;
            }
        }
        return super.quickMoveStack(clicker, index);
    }

    @Override
    public boolean stillValid(Player clicker) {
        return hung.stillValid(clicker);
    }

    private record Hung(StandBlockEntity stand) implements Container {
        @Override
        public int getContainerSize() {
            return stand.items().size();
        }

        @Override
        public boolean isEmpty() {
            return stand.items().stream().allMatch(ItemStack::isEmpty);
        }

        @Override
        public ItemStack getItem(int slot) {
            return stand.item(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return amount <= 0 ? ItemStack.EMPTY : stand.set(slot, ItemStack.EMPTY);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return stand.set(slot, ItemStack.EMPTY);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            stand.set(slot, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            stand.changed();
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(stand, player);
        }

        @Override
        public void clearContent() {
            for (int i = 0; i < getContainerSize(); i++) {
                stand.set(i, ItemStack.EMPTY);
            }
        }
    }
}
