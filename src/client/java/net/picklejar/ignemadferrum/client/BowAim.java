package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.BowItem;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * Aiming a bow, as in Kingdom Come: there is no crosshair while drawing (the archer aims down the arrow), and the
 * aim sways: a little at first, more the longer the full draw is held, much more when tired or winded. The sway moves
 * the real aim, not only the picture. A lock on a foe lets go when the bow is drawn.
 */
public final class BowAim {
    private static final float FULL_DRAW_SECONDS = 1.0F;

    private static float lastYawOffset;
    private static float lastPitchOffset;
    private static boolean drawing;

    private BowAim() {
    }

    private static boolean drawingBow(LocalPlayer player) {
        return player != null && player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem;
    }

    public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.CROSSHAIR) && drawingBow(Minecraft.getInstance().player)) {
            event.setCanceled(true);
        }
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!drawingBow(player) || player.isCreative()) {
            drawing = false;
            lastYawOffset = 0;
            lastPitchOffset = 0;
            return;
        }
        if (!drawing) {
            drawing = true;
            LockOn.letGo();
        }
        float seconds = player.getTicksUsingItem() / 20.0F + (float) event.getPartialTick() / 20.0F;
        float held = Math.max(0, seconds - FULL_DRAW_SECONDS);
        float tiredness = (float) (1 + 2 * (1 - Math.min(1, StaminaHud.ratio() / 0.6)));
        if (StaminaHud.winded()) {
            tiredness *= 2;
        }
        // an unpractised archer sways twice as much, a master a third
        float amplitude = Math.min(5.0F, 0.25F + held * 0.7F) * tiredness
                * (float) Skills.bowSway(player);
        double time = System.currentTimeMillis() / 1000.0;
        float yawOffset = (float) (Math.sin(time * 1.3) * 0.7 + Math.sin(time * 2.9 + 1.0) * 0.3) * amplitude;
        float pitchOffset = (float) (Math.sin(time * 1.7 + 0.5) * 0.6 + Math.sin(time * 3.7) * 0.25) * amplitude;
        // move the real aim by the change of the sway since the last frame
        float dYaw = yawOffset - lastYawOffset;
        float dPitch = pitchOffset - lastPitchOffset;
        lastYawOffset = yawOffset;
        lastPitchOffset = pitchOffset;
        player.setYRot(player.getYRot() + dYaw);
        player.setXRot(Math.clamp(player.getXRot() + dPitch, -90.0F, 90.0F));
        player.yRotO = player.getYRot();
        player.xRotO = player.getXRot();
        event.setYaw(player.getYRot());
        event.setPitch(player.getXRot());
    }
}
