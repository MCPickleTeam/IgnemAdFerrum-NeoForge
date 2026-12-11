package net.picklejar.ignemadferrum.client.smithing;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingMenu;

/**
 * The bench's workbench, while one works at the bench: the vanilla crafting grid and recipe book as they are, but over
 * the bench itself (the view stays leaning in over it, nothing darkened or blurred behind). The station's mode key
 * (Tab) turns back to the assembly bench; Escape too.
 */
public class BenchCraftingScreen extends CraftingScreen {
    public BenchCraftingScreen(CraftingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractTransparentBackground(GuiGraphicsExtractor graphics) {
        // the bench seen as it is behind the grid
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (StationView.MODE_KEY.matches(event)) {
            onClose();                                         // back to the assembly bench
            return true;
        }
        return super.keyPressed(event);
    }
}
