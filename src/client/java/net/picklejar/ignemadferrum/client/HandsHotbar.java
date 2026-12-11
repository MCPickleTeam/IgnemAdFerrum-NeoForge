package net.picklejar.ignemadferrum.client;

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
import net.picklejar.ignemadferrum.equipment.Carrying;

/**
 * The hotbar of what is carried at hand: five places instead of nine (the rest goes in bags, see {@link Carrying}),
 * with the off hand beside them. The wheel and the number keys only pick among the five.
 */
public final class HandsHotbar {
    private static final Identifier HOTBAR = Identifier.withDefaultNamespace("hud/hotbar");
    private static final Identifier SELECTION = Identifier.withDefaultNamespace("hud/hotbar_selection");
    private static final Identifier OFFHAND_LEFT = Identifier.withDefaultNamespace("hud/hotbar_offhand_left");
    private static final Identifier OFFHAND_RIGHT = Identifier.withDefaultNamespace("hud/hotbar_offhand_right");
    /** The width of the five-place bar (the vanilla bar cut after the fifth place). */
    /** The hotbar's width for the places in hand (182, the vanilla bar, with nine). */
    public static int width() {
        return 1 + Carrying.hands() * 20 + 1;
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
        int selected = Math.min(Carrying.hands() - 1, player.getInventory().getSelectedSlot());
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SELECTION, x - 1 + selected * 20, y - 1, 24, 23);
        ItemStack offhand = player.getOffhandItem();
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        if (!offhand.isEmpty()) {
            int ox = leftHanded ? x + width() : x - 29;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, leftHanded ? OFFHAND_RIGHT : OFFHAND_LEFT, ox, y - 1, 29, 24);
            item(graphics, minecraft, player, offhand, ox + (leftHanded ? 10 : 3), y + 3, 0);
        }
        for (int i = 0; i < Carrying.hands(); i++) {
            item(graphics, minecraft, player, player.getInventory().getItem(i), x + 3 + i * 20, y + 3, i + 1);
        }
    }

    private static void item(GuiGraphicsExtractor graphics, Minecraft minecraft, LocalPlayer player, ItemStack stack,
            int x, int y, int seed) {
        if (stack.isEmpty()) {
            return;
        }
        graphics.item(player, stack, x, y, seed);
        graphics.itemDecorations(minecraft.font, stack, x, y);
    }

    /** The wheel turns among the five places. */
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null || player.isSpectator() || event.getScrollDeltaY() == 0) {
            return;
        }
        event.setCanceled(true);
        int step = event.getScrollDeltaY() > 0 ? -1 : 1;
        int selected = Math.min(Carrying.hands() - 1, player.getInventory().getSelectedSlot());
        player.getInventory().setSelectedSlot(Math.floorMod(selected + step, Carrying.hands()));
    }

    /** The number keys past the fifth pick nothing. */
    public static void clampSelection() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.getInventory().getSelectedSlot() >= Carrying.hands()) {
            player.getInventory().setSelectedSlot(Carrying.hands() - 1);
        }
    }
}
