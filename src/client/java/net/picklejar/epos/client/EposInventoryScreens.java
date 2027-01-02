package net.picklejar.epos.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.client.smithing.CrateScreen;
import net.picklejar.epos.entity.SearchMenu;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.equipment.EposInventoryMenu;
import net.picklejar.epos.mixin.SlotPositionAccessor;
import net.picklejar.epos.network.OpenInventoryC2S;
import net.picklejar.epos.smithing.Smithing;

public final class EposInventoryScreens {
    private static final int PANEL = 0xFFC6C6C6;
    private static boolean allowVanilla;

    private EposInventoryScreens() {
    }

    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(EposInventoryMenu.TYPE.get(), EposInventoryScreen<EposInventoryMenu>::new);
        event.register(EposInventoryMenu.STAND_TYPE.get(), StandScreen::new);
        event.register(Smithing.CRATE_MENU.get(), CrateScreen::new);
        event.register(SearchMenu.TYPE.get(), SearchScreen::new);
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
            return;
        }
        event.setCanceled(true);
        ClientPacketDistributor.sendToServer(OpenInventoryC2S.INSTANCE);
    }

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

    private static final Map<Slot, int[]> ORIGINAL = new WeakHashMap<>();

    public static void onBackground(ScreenEvent.Render.Background event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (screen instanceof EposInventoryScreen<?> || screen instanceof CreativeModeInventoryScreen || minecraft.player == null) {
            return;
        }
        List<Slot> hotbar = new ArrayList<>();
        List<Slot> main = new ArrayList<>();
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container instanceof Inventory inventory && inventory.player == minecraft.player && slot.getContainerSlot() < Inventory.INVENTORY_SIZE) {
                ORIGINAL.computeIfAbsent(slot, s -> new int[] {s.x, s.y});
                (slot.getContainerSlot() < Inventory.SELECTION_SIZE ? hotbar : main).add(slot);
            }
        }
        if (hotbar.size() != Inventory.SELECTION_SIZE || main.size() != Inventory.INVENTORY_SIZE - Inventory.SELECTION_SIZE) {
            return;
        }
        int x0 = Integer.MAX_VALUE;
        int hotY = 0;
        int mainTop = Integer.MAX_VALUE;
        for (Slot slot : hotbar) {
            x0 = Math.min(x0, ORIGINAL.get(slot)[0]);
            hotY = ORIGINAL.get(slot)[1];
        }
        for (Slot slot : main) {
            mainTop = Math.min(mainTop, ORIGINAL.get(slot)[1]);
        }
        var graphics = event.getGuiGraphics();
        int left = screen.getLeftPos();
        int top = screen.getTopPos();
        graphics.fill(left + x0 - 1, top + mainTop - 1, left + x0 + 9 * 18 - 1, top + mainTop + 3 * 18 - 1, PANEL);
        graphics.fill(left + x0 - 1, top + hotY - 1, left + x0 + 9 * 18 - 1, top + hotY + 17, PANEL);
        int hands = TooHeavyTho.hands();
        for (Slot slot : hotbar) {
            int i = slot.getContainerSlot();
            if (i < hands) {
                place(graphics, slot, left, top, x0 + (9 - hands) * 9 + i * 18, hotY);
            }
        }
        int open = TooHeavyTho.mainPlaces(minecraft.player);
        for (Slot slot : main) {
            int k = slot.getContainerSlot() - Inventory.SELECTION_SIZE;
            if (k < open) {
                int row = k / 9;
                int inRow = Math.min(9, open - row * 9);
                place(graphics, slot, left, top, x0 + (9 - inRow) * 9 + (k % 9) * 18, mainTop + row * 18);
            }
        }
        if (open == 0) {
            var none = Component.translatable("equipment.epos.no_bag_short");
            graphics.text(minecraft.font, none, left + x0 + (9 * 18 - minecraft.font.width(none)) / 2, top + mainTop + 23, 0xFF6A6A6A, false);
        }
    }

    private static void place(GuiGraphicsExtractor graphics, Slot slot, int left, int top, int x, int y) {
        ((SlotPositionAccessor) slot).epos$setX(x);
        ((SlotPositionAccessor) slot).epos$setY(y);
        int sx = left + x;
        int sy = top + y;
        graphics.fill(sx - 1, sy - 1, sx + 17, sy, 0xFF373737);
        graphics.fill(sx - 1, sy - 1, sx, sy + 17, 0xFF373737);
        graphics.fill(sx, sy + 16, sx + 17, sy + 17, 0xFFFFFFFF);
        graphics.fill(sx + 16, sy, sx + 17, sy + 17, 0xFFFFFFFF);
        graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
    }

    public static void onForeground(ScreenEvent.Render.Foreground event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || screen instanceof EposInventoryScreen<?>) {
            return;
        }
        Set<Long> shown = new HashSet<>();
        for (Slot slot : screen.getMenu().slots) {
            if (slot.isActive()) {
                shown.add(((long) slot.x << 32) | (slot.y & 0xFFFFFFFFL));
            }
        }
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container instanceof Inventory inventory && !TooHeavyTho.open(inventory.player, slot.getContainerSlot())
                    && shown.add(((long) slot.x << 32) | (slot.y & 0xFFFFFFFFL))) {
                int x = screen.getLeftPos() + slot.x;
                int y = screen.getTopPos() + slot.y;
                event.getGuiGraphics().fill(x - 1, y - 1, x + 17, y + 17, PANEL);
            }
        }
    }
}
