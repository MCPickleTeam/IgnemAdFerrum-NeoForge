package net.picklejar.ignemadferrum.client.smithing;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.picklejar.ignemadferrum.smithing.CrateMenu;

/** The crate's places (6 by 6) over the smith's own, in the colours of the mod's inventory: a dark panel, recessed places. */
public class CrateScreen extends AbstractContainerScreen<CrateMenu> {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 222;
    private static final int PANEL = 0xFF221615;
    private static final int EDGE = 0xFF3A2A22;
    private static final int RECESS = 0xFF120B0A;
    private static final int RIM = 0xFF4A382C;
    private static final int TEXT = 0xFFE8D5B0;

    public CrateScreen(CrateMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        inventoryLabelY = CrateMenu.PLAYER_Y - 11;
        titleLabelX = (WIDTH - 108) / 2 - 1;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, EDGE);
        graphics.fill(x + 2, y + 2, x + WIDTH - 2, y + HEIGHT - 2, PANEL);
        for (Slot slot : menu.slots) {
            // each place a recess: a dark well with a lighter rim below and to the right
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, RIM);
            graphics.fill(sx, sy, sx + 17, sy + 17, RECESS);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
    }
}
