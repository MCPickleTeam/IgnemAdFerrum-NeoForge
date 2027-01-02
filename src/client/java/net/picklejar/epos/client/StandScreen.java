package net.picklejar.epos.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.picklejar.epos.equipment.EposInventoryMenu;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.equipment.StandMenu;
import net.picklejar.epos.furniture.StandBlockEntity;

public final class StandScreen extends EposInventoryScreen<StandMenu> {
    private static final int LEFT = 8;
    private static final int RIGHT = 89;
    private static final int WHOSE_Y = 23;

    public StandScreen(StandMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void extractPlaces(GuiGraphicsExtractor graphics) {
        int top = topPos + EposInventoryMenu.EQUIPMENT_Y - 1;
        graphics.fill(leftPos + LEFT, top, leftPos + RIGHT, top + 5 * EposInventoryMenu.EQUIPMENT_STEP_Y + 18, PANEL);
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            extractRecess(graphics, menu.slotOf(kind), kind);
            extractGhost(graphics, menu.slotOf(kind), kind);
            extractGhost(graphics, menu.hungSlot(kind), kind);
        }
        whose(graphics, "furniture.epos.stand.own", StandMenu.OWN_X);
        whose(graphics, "furniture.epos.stand.hung", EposInventoryMenu.EQUIPMENT_X);
    }

    private void whose(GuiGraphicsExtractor graphics, String key, int x) {
        Component text = Component.translatable(key);
        int middle = leftPos + x + 26;
        graphics.fill(middle - 27, topPos + WHOSE_Y - 1, middle + 27, topPos + WHOSE_Y + 8, PANEL);
        graphics.text(font, text, middle - font.width(text) / 2, topPos + WHOSE_Y, TEXT_DIM, false);
    }

    @Override
    protected void extractMiddle(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level != null && minecraft.level.getBlockEntity(menu.pos()) instanceof StandBlockEntity stand) {
            float turn = (float) Math.atan((leftPos + 132 - mouseX) / 40.0F) * 40;
            StandFigure.show(graphics, stand, turn, leftPos + 94, topPos + 24, leftPos + 170, topPos + 160);
        }
    }

    @Override
    protected boolean tabs() {
        return false;
    }
}
