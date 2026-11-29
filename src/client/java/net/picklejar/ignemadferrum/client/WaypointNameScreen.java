package net.picklejar.ignemadferrum.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

final class WaypointNameScreen extends Screen {
    private final Screen parent;
    private final String initialName;
    private final Consumer<String> onConfirm;
    private EditBox nameField;

    WaypointNameScreen(Screen parent, String initialName, Consumer<String> onConfirm) {
        super(Component.translatable("map.iaf.waypoint.dialog_title"));
        this.parent = parent;
        this.initialName = initialName;
        this.onConfirm = onConfirm;
    }

    @Override
    protected void init() {
        int dialogWidth = Math.min(280, width - 24);
        int left = (width - dialogWidth) / 2;
        int top = height / 2 - 42;
        nameField = new EditBox(font, left + 12, top + 24, dialogWidth - 24, 20,
                Component.translatable("map.iaf.waypoint.name"));
        nameField.setMaxLength(40);
        nameField.setValue(initialName);
        addRenderableWidget(nameField);
        int buttonWidth = (dialogWidth - 36) / 2;
        addRenderableWidget(Button.builder(Component.translatable("map.iaf.waypoint.save"), button -> confirm())
                .bounds(left + 12, top + 54, buttonWidth, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("map.iaf.waypoint.cancel"), button -> onClose())
                .bounds(left + 24 + buttonWidth, top + 54, buttonWidth, 20)
                .build());
        setInitialFocus(nameField);
    }

    private void confirm() {
        String name = nameField.getValue().trim();
        if (name.isEmpty()) {
            return;
        }
        onConfirm.accept(name);
        minecraft.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x99000000);
        int dialogWidth = Math.min(280, width - 24);
        int left = (width - dialogWidth) / 2;
        int top = height / 2 - 42;
        graphics.fill(left - 2, top - 2, left + dialogWidth + 2, top + 80, 0xFF17110C);
        graphics.fill(left - 1, top - 1, left + dialogWidth + 1, top + 79, 0xFF987344);
        graphics.fill(left, top, left + dialogWidth, top + 78, 0xFF21180F);
        graphics.centeredText(font, title.getString(), width / 2, top + 7, 0xFFFFE6B0);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}