package net.picklejar.ignemadferrum.client;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.equipment.Carrying;
import net.picklejar.ignemadferrum.equipment.IafInventoryMenu;
import net.picklejar.ignemadferrum.network.OpenInventoryC2S;

/**
 * The inventory key opens the inventory with the layered equipment instead of the vanilla one, in creative mode as
 * well; from it, the vanilla one (for its crafting grid) or, in creative mode, the creative item tabs. In every
 * screen with the player's inventory, the places they cannot carry in are shaded shut.
 */
public final class IafInventoryScreens {
    /** The vanilla container panel colour: a shut place is painted over in it, as if it were never there. */
    private static final int PANEL = 0xFFC6C6C6;
    private static boolean allowVanilla;

    private IafInventoryScreens() {
    }

    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(IafInventoryMenu.TYPE.get(), IafInventoryScreen::new);
    }

    public static void onScreenOpening(ScreenEvent.Opening event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (allowVanilla || minecraft.player == null || event.getNewScreen() == null) {
            return;
        }
        Class<?> type = event.getNewScreen().getClass();
        if (type != InventoryScreen.class && type != CreativeModeInventoryScreen.class) {
            return;
        }
        if (event.getCurrentScreen() instanceof CreativeModeInventoryScreen && type == CreativeModeInventoryScreen.class) {
            return;                                            // the creative screen reopening itself (tab changes)
        }
        event.setCanceled(true);
        ClientPacketDistributor.sendToServer(OpenInventoryC2S.INSTANCE);
    }

    /** Closes the equipment inventory and opens the vanilla one (crafting) or, in creative mode, the item tabs. */
    public static void openVanillaInventory() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        minecraft.player.closeContainer();
        allowVanilla = true;
        try {
            if (minecraft.player.isCreative()) {
                minecraft.setScreen(new CreativeModeInventoryScreen(minecraft.player,
                        minecraft.player.connection.enabledFeatures(), minecraft.options.operatorItemsTab().get()));
            } else {
                minecraft.setScreen(new InventoryScreen(minecraft.player));
            }
        } finally {
            allowVanilla = false;
        }
    }

    /** Shades the player's shut places (those no other slot shows over), in any container screen. */
    public static void onForeground(ContainerScreenEvent.Render.Foreground event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if (screen instanceof IafInventoryScreen) {
            return;                                            // it draws its own rows to fit
        }
        Set<Long> shown = new HashSet<>();
        for (Slot slot : screen.getMenu().slots) {
            if (slot.isActive()) {
                shown.add(((long) slot.x << 32) | (slot.y & 0xFFFFFFFFL));
            }
        }
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container instanceof Inventory inventory && !Carrying.open(inventory.player, slot.getContainerSlot())
                    && shown.add(((long) slot.x << 32) | (slot.y & 0xFFFFFFFFL))) {
                event.getGuiGraphics().fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17, PANEL);
            }
        }
    }
}
