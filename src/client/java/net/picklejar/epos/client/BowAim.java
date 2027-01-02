package net.picklejar.epos.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.BowItem;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.picklejar.epos.skills.Skills;

public final class BowAim {
    private static float lastYawOffset;
    private static float lastPitchOffset;
    private static boolean drawing;

    private BowAim() {
    }

    private static boolean drawingBow(LocalPlayer player) {
        return player != null && player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem;
    }

    public static void holdsCrossbow(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity holder,
                    net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
                return !holder.swinging && net.minecraft.world.item.CrossbowItem.isCharged(stack)
                        ? net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
            }
        }, net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("epos", "crossbow")));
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
        float held = Math.max(0, seconds - net.picklejar.epos.smithing.Bows.full(player.getUseItem()) / 20);
        float tiredness = (float) (1 + 2 * (1 - Math.min(1, StaminaHud.ratio() / 0.6)));
        if (StaminaHud.winded()) {
            tiredness *= 2;
        }
        float amplitude = Math.min(5.0F, 0.25F + held * 0.7F) * tiredness
                * (float) Skills.bowSway(player);
        double time = System.currentTimeMillis() / 1000.0;
        float yawOffset = (float) (Math.sin(time * 1.3) * 0.7 + Math.sin(time * 2.9 + 1.0) * 0.3) * amplitude;
        float pitchOffset = (float) (Math.sin(time * 1.7 + 0.5) * 0.6 + Math.sin(time * 3.7) * 0.25) * amplitude;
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
