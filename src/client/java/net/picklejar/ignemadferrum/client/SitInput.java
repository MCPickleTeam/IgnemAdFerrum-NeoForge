package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.network.SitC2S;
import org.lwjgl.glfw.GLFW;

public final class SitInput {
    public static final KeyMapping SIT_KEY = new KeyMapping("key.iaf.sit", FightKeys.PEACE,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, IgnemAdFerrumClient.KEYS);

    private SitInput() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        boolean pressed = false;
        while (SIT_KEY.consumeClick()) {
            pressed = true;
        }
        if (pressed && Minecraft.getInstance().getConnection() != null && Minecraft.getInstance().getConnection().hasChannel(SitC2S.TYPE)) {
            ClientPacketDistributor.sendToServer(SitC2S.INSTANCE);
        }
    }
}
