package net.picklejar.epos.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.picklejar.epos.equipment.RightHand;
import net.picklejar.epos.equipment.TooHeavyTho;

public final class HandsHotbar {
    private static final Identifier HOTBAR = Identifier.withDefaultNamespace("hud/hotbar");
    private static final Identifier SELECTION = Identifier.withDefaultNamespace("hud/hotbar_selection");
    private static final Identifier OFFHAND_LEFT = Identifier.withDefaultNamespace("hud/hotbar_offhand_left");
    private static final Identifier OFFHAND_RIGHT = Identifier.withDefaultNamespace("hud/hotbar_offhand_right");
    public static int width() {
        return 1 + TooHeavyTho.hands() * 20 + 1;
    }

    private HandsHotbar() {
    }

    public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.HOTBAR)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        event.setCanceled(true);
        render(event.getGuiGraphics(), minecraft, player);
    }

    private static void render(GuiGraphicsExtractor graphics, Minecraft minecraft, LocalPlayer player) {
        int x = graphics.guiWidth() / 2 - width() / 2;
        int y = graphics.guiHeight() - 22;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 0, 0, x, y, width() - 1, 22);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR, 182, 22, 181, 0, x + width() - 1, y, 1, 22);
        int selected = player.getInventory().getSelectedSlot();
        if (selected != RightHand.PLACE) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SELECTION, x - 1 + Math.min(TooHeavyTho.hands() - 1, selected) * 20, y - 1, 24, 23);
        }
        ItemStack offhand = player.getOffhandItem();
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        if (!offhand.isEmpty()) {
            beside(graphics, minecraft, player, offhand, x, y, leftHanded, false);
        }
        if (RightHand.open(player)) {
            beside(graphics, minecraft, player, player.getInventory().getItem(RightHand.PLACE), x, y, !leftHanded, selected == RightHand.PLACE);
        }
        for (int i = 0; i < TooHeavyTho.hands(); i++) {
            item(graphics, minecraft, player, player.getInventory().getItem(i), x + 3 + i * 20, y + 3, i + 1);
        }
    }

    private static void beside(GuiGraphicsExtractor graphics, Minecraft minecraft, LocalPlayer player, ItemStack stack, int x, int y, boolean right, boolean chosen) {
        int left = right ? x + width() : x - 29;
        int at = left + (right ? 10 : 3);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, right ? OFFHAND_RIGHT : OFFHAND_LEFT, left, y - 1, 29, 24);
        if (chosen) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SELECTION, at - 4, y - 1, 24, 23);
        }
        item(graphics, minecraft, player, stack, at, y + 3, 0);
    }

    private static void item(GuiGraphicsExtractor graphics, Minecraft minecraft, LocalPlayer player, ItemStack stack,
            int x, int y, int seed) {
        if (stack.isEmpty()) {
            return;
        }
        graphics.item(player, stack, x, y, seed);
        graphics.itemDecorations(minecraft.font, stack, x, y);
    }

    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null || player.isSpectator() || event.getScrollDeltaY() == 0) {
            return;
        }
        event.setCanceled(true);
        int step = event.getScrollDeltaY() > 0 ? -1 : 1;
        player.getInventory().setSelectedSlot(RightHand.next(player.getInventory().getSelectedSlot(), step, TooHeavyTho.hands(), !RightHand.free(player)));
    }

    public static void clampSelection() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.getInventory().getSelectedSlot() >= TooHeavyTho.hands() && player.getInventory().getSelectedSlot() != RightHand.PLACE) {
            player.getInventory().setSelectedSlot(TooHeavyTho.hands() - 1);
        }
    }
}
