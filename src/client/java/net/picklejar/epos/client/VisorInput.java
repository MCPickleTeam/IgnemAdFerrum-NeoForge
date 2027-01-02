package net.picklejar.epos.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.picklejar.epos.EposClient;
import net.picklejar.epos.network.VisorC2S;
import org.lwjgl.glfw.GLFW;

public final class VisorInput {
    public static final KeyMapping VISOR_KEY = new KeyMapping("key.epos.turn_visor", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, EposClient.KEYS);
    private static final int DARK = 0xF4060708;
    private static final int CLEAR = 0x00060708;

    private VisorInput() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        boolean pressed = false;
        while (VISOR_KEY.consumeClick()) {
            pressed = true;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (pressed && minecraft.getConnection() != null && minecraft.getConnection().hasChannel(VisorC2S.TYPE)) {
            ClientPacketDistributor.sendToServer(VisorC2S.INSTANCE);
        }
    }

    public static void render(GuiGraphicsExtractor gui) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson() || !WornLayer.visorDown(minecraft.player.getId())) {
            return;
        }
        int width = gui.guiWidth();
        int height = gui.guiHeight();
        int top = height * 22 / 100;
        int bottom = height * 72 / 100;
        int soft = height / 24;
        gui.fill(0, 0, width, top, DARK);
        gui.fillGradient(0, top, width, top + soft, DARK, CLEAR);
        gui.fillGradient(0, bottom - soft, width, bottom, CLEAR, DARK);
        gui.fill(0, bottom, width, height, DARK);
    }
}
