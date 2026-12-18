package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.network.CraftC2S;
import net.picklejar.ignemadferrum.network.CraftS2C;
import net.picklejar.ignemadferrum.network.TimerModulesS2C;

public final class CraftingClient {
    private static final Identifier ARROW = Identifier.withDefaultNamespace("container/furnace/burn_progress");
    private static int container = -1;
    private static int slot = -1;
    private static long start;
    private static int ticks;

    private CraftingClient() {
    }

    public static void install() {
        CraftS2C.clientHandler = CraftingClient::receive;
    }

    private static boolean applies(Minecraft minecraft) {
        return TimerModulesS2C.craftingOn && minecraft.player != null && !minecraft.player.getAbilities().instabuild
                && minecraft.getConnection() != null && minecraft.getConnection().hasChannel(CraftC2S.TYPE);
    }

    private static Slot result(AbstractContainerScreen<?> screen) {
        Slot hovered = screen.getSlotUnderMouse();
        return hovered instanceof ResultSlot && hovered.hasItem() ? hovered : null;
    }

    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !applies(minecraft)) {
            return;
        }
        Slot hovered = result(screen);
        if (hovered == null) {
            return;
        }
        event.setCanceled(true);
        if (event.getButton() != 0 && event.getButton() != 1) {
            return;
        }
        int id = screen.getMenu().containerId;
        if (container == id && slot == hovered.index) {
            return;
        }
        container = id;
        slot = hovered.index;
        ticks = 0;
        ClientPacketDistributor.sendToServer(new CraftC2S(id, hovered.index, event.getMouseButtonEvent().hasShiftDown(), true));
    }

    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen && applies(minecraft) && result(screen) != null) {
            var key = event.getKeyEvent();
            boolean swap = minecraft.options.keySwapOffhand.matches(key) || minecraft.options.keyDrop.matches(key);
            for (var hotbar : minecraft.options.keyHotbarSlots) {
                swap |= hotbar.matches(key);
            }
            if (swap) {
                event.setCanceled(true);
            }
        }
    }

    public static void onClose(ScreenEvent.Closing event) {
        if (container >= 0) {
            ClientPacketDistributor.sendToServer(new CraftC2S(container, slot, false, false));
        }
        container = -1;
        slot = -1;
        ticks = 0;
    }

    private static void receive(int newTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (newTicks <= 0 || minecraft.level == null) {
            container = -1;
            slot = -1;
            ticks = 0;
            return;
        }
        start = minecraft.level.getGameTime();
        ticks = newTicks;
    }

    public static void onRender(ScreenEvent.Render.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ticks <= 0 || minecraft.level == null || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || screen.getMenu().containerId != container || slot < 0 || slot >= screen.getMenu().slots.size()) {
            return;
        }
        Slot output = screen.getMenu().slots.get(slot);
        int gridRight = Integer.MIN_VALUE;
        for (Slot other : screen.getMenu().slots) {
            if (other.container instanceof CraftingContainer && other.x < output.x) {
                gridRight = Math.max(gridRight, other.x + 18);
            }
        }
        int x = gridRight == Integer.MIN_VALUE ? output.x - 28 : (gridRight + output.x) / 2 - 12;
        int y = output.y;
        float progress = Math.min(1F, (minecraft.level.getGameTime() - start + event.getPartialTick()) / ticks);
        int width = (int) Math.ceil(progress * 24);
        event.getGuiGraphics().blitSprite(RenderPipelines.GUI_TEXTURED, ARROW, 24, 16, 0, 0,
                screen.getGuiLeft() + x, screen.getGuiTop() + y, width, 16);
    }
}
