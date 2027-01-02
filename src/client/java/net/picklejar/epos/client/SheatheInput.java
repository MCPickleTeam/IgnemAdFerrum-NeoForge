package net.picklejar.epos.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.picklejar.epos.EposClient;
import net.picklejar.epos.network.SheatheC2S;
import org.lwjgl.glfw.GLFW;

public final class SheatheInput {
    public static final KeyMapping SHEATHE_KEY = new KeyMapping("key.epos.draw", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, EposClient.KEYS);

    private static boolean settled;

    private SheatheInput() {
    }

    private static void settle(Minecraft minecraft) {
        if (settled) {
            return;
        }
        settled = true;
        KeyMapping swap = minecraft.options.keySwapOffhand;
        if (swap.isDefault() && swap.same(SHEATHE_KEY)) {
            swap.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_B));
            KeyMapping.resetMapping();
            minecraft.options.save();
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        settle(Minecraft.getInstance());
        boolean pressed = false;
        while (SHEATHE_KEY.consumeClick()) {
            pressed = true;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (pressed && minecraft.getConnection() != null && minecraft.getConnection().hasChannel(SheatheC2S.TYPE)) {
            ClientPacketDistributor.sendToServer(SheatheC2S.INSTANCE);
        }
    }
}
