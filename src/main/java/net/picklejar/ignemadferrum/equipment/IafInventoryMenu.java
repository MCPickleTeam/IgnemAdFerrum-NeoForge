package net.picklejar.ignemadferrum.equipment;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * The player's inventory with the layered equipment: the hotbar, the 27 slots of the backpack (shown nine at a time,
 * turned like pages), the off hand, the vanilla armour slots and the places the mod keeps.
 */
public final class IafInventoryMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, IgnemAdFerrum.MODID);
    public static final Supplier<MenuType<IafInventoryMenu>> TYPE = MENUS.register("inventory",
            () -> IMenuTypeExtension.create((id, inventory, buffer) -> new IafInventoryMenu(id, inventory)));

    public static final int HOTBAR_START = 0;
    public static final int MAIN_START = 9;
    public static final int OFFHAND = 36;
    public static final int EQUIPMENT_START = 37;
    public static final int PAGES = 3;
    public static final int BUTTON_PREVIOUS_PAGE = 0;
    public static final int BUTTON_NEXT_PAGE = 1;

    /** Where things are drawn (item top-left corners, on the 252x234 screen). */
    public static final int EQUIPMENT_X = 191;
    public static final int EQUIPMENT_Y = 34;
    public static final int EQUIPMENT_STEP_X = 18;
    public static final int EQUIPMENT_STEP_Y = 26;
    public static final int ROW_X = 46;
    public static final int MAIN_Y = 188;
    public static final int HOTBAR_Y = 210;
    public static final int OFFHAND_X = 16;

    private final Player player;
    private int page;

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }

    public IafInventoryMenu(int id, Inventory inventory) {
        super(TYPE.get(), id);
        this.player = inventory.player;
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(inventory, i, ROW_X + i * 18, HOTBAR_Y));
        }
        for (int i = 0; i < 27; i++) {
            int pageOfSlot = i / 9;
            addSlot(new Slot(inventory, 9 + i, ROW_X + (i % 9) * 18, MAIN_Y) {
                @Override
                public boolean isActive() {
                    return page() == pageOfSlot && super.isActive();
                }
            });
        }
        addSlot(new Slot(inventory, Inventory.SLOT_OFFHAND, OFFHAND_X, HOTBAR_Y) {
            @Override
            public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
                player.onEquipItem(EquipmentSlot.OFFHAND, oldStack, newStack);
                super.setByPlayer(newStack, oldStack);
            }
        });
        PlayerEquipment kept = PlayerEquipment.of(player);
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            int x = EQUIPMENT_X + kind.column * EQUIPMENT_STEP_X;
            int y = EQUIPMENT_Y + kind.row * EQUIPMENT_STEP_Y;
            if (kind.vanilla != null) {
                addSlot(new ArmorSlot(inventory, kind, x, y));
            } else {
                addSlot(new KeptSlot(kept, kind, x, y, player));
            }
        }
    }

    public int page() {
        return Math.min(page, pages() - 1);
    }

    /** How many pages the worn bag fills (one, empty, with no bag). */
    public int pages() {
        return Math.max(1, Math.min(PAGES, (Carrying.mainPlaces(player) + 8) / 9));
    }

    @Override
    public boolean clickMenuButton(Player clicker, int button) {
        if (button == BUTTON_PREVIOUS_PAGE) {
            page = (page() + pages() - 1) % pages();
            return true;
        }
        if (button == BUTTON_NEXT_PAGE) {
            page = (page() + 1) % pages();
            return true;
        }
        return false;
    }

    /** The slot of an equipment place in this menu. */
    public Slot slotOf(EquipmentSlotKind kind) {
        return slots.get(EQUIPMENT_START + kind.ordinal());
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index >= OFFHAND) {
            // off hand and everything worn goes back into the bags
            if (!moveItemStackTo(stack, MAIN_START, OFFHAND, false) && !moveItemStackTo(stack, HOTBAR_START, MAIN_START, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean equipped = false;
            for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
                Slot target = slotOf(kind);
                if (!target.hasItem() && target.mayPlace(stack)) {
                    int targetIndex = EQUIPMENT_START + kind.ordinal();
                    equipped = moveItemStackTo(stack, targetIndex, targetIndex + 1, false);
                    if (equipped) {
                        break;
                    }
                }
            }
            if (!equipped) {
                boolean moved = index < MAIN_START
                        ? moveItemStackTo(stack, MAIN_START, OFFHAND, false)
                        : moveItemStackTo(stack, HOTBAR_START, MAIN_START, false);
                if (!moved) {
                    return ItemStack.EMPTY;
                }
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY, original);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(clicker, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player clicker) {
        return clicker.isAlive();
    }

    /** A vanilla armour slot shown as the armour layer of its zone. */
    public static final class ArmorSlot extends Slot {
        private final EquipmentSlotKind kind;
        private final Player owner;

        ArmorSlot(Inventory inventory, EquipmentSlotKind kind, int x, int y) {
            super(inventory, inventoryIndex(kind.vanilla), x, y);
            this.kind = kind;
            this.owner = inventory.player;
        }

        private static int inventoryIndex(EquipmentSlot slot) {
            return switch (slot) {
                case HEAD -> 39;
                case CHEST -> 38;
                case LEGS -> 37;
                default -> 36;
            };
        }

        public EquipmentSlotKind kind() {
            return kind;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (Layering.missingBase(owner, kind, stack) != null) {
                return false;                                  // not on bare skin: its base layer first
            }
            return stack.getItem() instanceof EquipmentItem item && item.kind() == kind
                    || owner.isEquippableInSlot(stack, kind.vanilla) || stack.is(kind.tag);
        }

        @Override
        public boolean mayPickup(Player player) {
            return Layering.wornOver(owner, kind) == null && super.mayPickup(player);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
            owner.onEquipItem(kind.vanilla, oldStack, newStack);
            super.setByPlayer(newStack, oldStack);
        }
    }

    /** A place the mod keeps (clothing, under-armour, hand armour, accessories). */
    public static final class KeptSlot extends Slot {
        private final EquipmentSlotKind kind;

        private final Player owner;

        KeptSlot(Container container, EquipmentSlotKind kind, int x, int y, Player owner) {
            super(container, kind.keptIndex(), x, y);
            this.kind = kind;
            this.owner = owner;
        }

        public EquipmentSlotKind kind() {
            return kind;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return kind.accepts(stack) && Layering.missingBase(owner, kind, stack) == null;
        }

        @Override
        public boolean mayPickup(Player player) {
            return Layering.wornOver(owner, kind) == null && super.mayPickup(player);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
