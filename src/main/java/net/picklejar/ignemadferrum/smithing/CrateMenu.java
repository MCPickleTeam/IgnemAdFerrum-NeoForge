package net.picklejar.ignemadferrum.smithing;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A crate's places (6 by 6) over the smith's own things. */
public class CrateMenu extends AbstractContainerMenu {
    /** Where the crate's places and the smith's rows stand on the screen. */
    public static final int CRATE_X = 35;
    public static final int CRATE_Y = 22;
    public static final int PLAYER_X = 8;
    public static final int PLAYER_Y = 140;
    private final Container crate;

    public CrateMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(CrateBlockEntity.SIZE) {
            @Override
            public int getMaxStackSize() {
                return CrateBlockEntity.STACK;
            }
        });
    }

    public CrateMenu(int id, Inventory inventory, Container crate) {
        super(Smithing.CRATE_MENU.get(), id);
        this.crate = crate;
        crate.startOpen(inventory.player);
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 6; col++) {
                addSlot(new Slot(crate, row * 6 + col, CRATE_X + col * 18, CRATE_Y + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, 9 + row * 9 + col, PLAYER_X + col * 18, PLAYER_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, PLAYER_X + col * 18, PLAYER_Y + 58));
        }
    }

    public Container crate() {
        return crate;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int size = CrateBlockEntity.SIZE;
        if (index < size) {
            if (!moveItemStackTo(stack, size, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, size, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return crate.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        crate.stopOpen(player);
    }
}
