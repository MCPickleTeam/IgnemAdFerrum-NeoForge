package net.picklejar.epos.equipment;

import java.util.function.Predicate;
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
import net.picklejar.epos.Epos;

public class EposInventoryMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Epos.MODID);
    public static final Supplier<MenuType<EposInventoryMenu>> TYPE = MENUS.register("inventory",
            () -> IMenuTypeExtension.create((id, inventory, buffer) -> new EposInventoryMenu(id, inventory)));

    public static final int HOTBAR_START = 0;
    public static final int MAIN_START = 9;
    public static final int OFFHAND = 36;
    public static final int RIGHT_HAND = 37;
    public static final int EQUIPMENT_START = 38;
    public static final int PAGES = 3;
    public static final int BUTTON_PREVIOUS_PAGE = 0;
    public static final int BUTTON_NEXT_PAGE = 1;

    public static final int EQUIPMENT_X = 191;
    public static final int EQUIPMENT_Y = 34;
    public static final int EQUIPMENT_STEP_X = 18;
    public static final int EQUIPMENT_STEP_Y = 26;
    public static final int ROW_X = 46;
    public static final int MAIN_Y = 188;
    public static final int HOTBAR_Y = 210;
    public static final int OFFHAND_X = 16;
    public static final int RIGHT_HAND_X = 256;

    private final Player player;
    private int page;

    public static final Supplier<MenuType<StandMenu>> STAND_TYPE = MENUS.register("armour_stand",
            () -> IMenuTypeExtension.create((id, inventory, buffer) -> new StandMenu(id, inventory, buffer.readBlockPos())));

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }

    public EposInventoryMenu(int id, Inventory inventory) {
        this(TYPE.get(), id, inventory, EQUIPMENT_X);
    }

    protected EposInventoryMenu(MenuType<?> type, int id, Inventory inventory, int equipmentX) {
        super(type, id);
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
        addSlot(new Slot(inventory, RightHand.PLACE, RIGHT_HAND_X, HOTBAR_Y) {
            @Override
            public boolean isActive() {
                return hasItem();
            }
        });
        PlayerEquipment kept = PlayerEquipment.of(player);
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            int x = equipmentX + kind.column * EQUIPMENT_STEP_X;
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

    public int pages() {
        return Math.max(1, Math.min(PAGES, (TooHeavyTho.mainPlaces(player) + 8) / 9));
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

    public Slot slotOf(EquipmentSlotKind kind) {
        return slots.get(EQUIPMENT_START + kind.ordinal());
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (index >= EQUIPMENT_START) {
            takeOff(clicker, slot, stack -> moveItemStackTo(stack, MAIN_START, OFFHAND, false) || moveItemStackTo(stack, HOTBAR_START, MAIN_START, false));
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index >= OFFHAND) {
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

    protected static void takeOff(Player clicker, Slot slot, Predicate<ItemStack> move) {
        if (!slot.mayPickup(clicker)) {
            return;
        }
        ItemStack stack = slot.remove(slot.getItem().getCount());
        ItemStack original = stack.copy();
        if (!move.test(stack)) {
            slot.set(stack);
            return;
        }
        slot.setByPlayer(ItemStack.EMPTY, original);
        slot.onTake(clicker, original);
    }

    @Override
    public boolean stillValid(Player clicker) {
        return clicker.isAlive();
    }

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
                return false;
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
