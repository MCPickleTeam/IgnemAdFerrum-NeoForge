package net.picklejar.epos.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.mixin.ClientInputAccessor;
import net.picklejar.epos.network.StringC2S;
import net.picklejar.epos.smithing.Stringing;

public final class StringView {
    private static final int TALL = 46;
    private static final int BLACK = 0xC0000000;
    private static final int WOOD = 0xFFB9854F;
    private static final int STRING = 0xFFE6E0CC;
    private static final int GREY = 0xFF3A3A3A;
    private static final int BREATH = 0xFFE8D5B0;
    private static final int LAST = 0xFFC8553D;

    private StringView() {
    }

    private static boolean going() {
        return Stringing.going(Minecraft.getInstance().player);
    }

    public static void onTick(ClientTickEvent.Pre event) {
        Minecraft client = Minecraft.getInstance();
        if (client.level != null && client.screen == null && going()) {
            while (client.options.keyUse.consumeClick()) {
                ClientPacketDistributor.sendToServer(StringC2S.CLICK);
            }
        }
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (going()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    public static void onMovement(MovementInputUpdateEvent event) {
        if (Stringing.going(event.getEntity())) {
            ((ClientInputAccessor) event.getInput()).epos$setMoveVector(Vec2.ZERO);
        }
    }

    public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.CROSSHAIR) && going()) {
            event.setCanceled(true);
        }
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (client.options.hideGui || !Stringing.going(player)) {
            return;
        }
        float bend = Stringing.bend(player);
        int middle = graphics.guiWidth() / 2;
        int top = (graphics.guiHeight() - TALL) / 2;
        for (int y = 0; y <= TALL; y++) {
            float away = 2F * y / TALL - 1;
            int limb = middle - 4 - Math.round((2 + 12 * bend) * (1 - away * away));
            graphics.fill(limb - 1, top + y, limb + 1, top + y + 1, WOOD);
            if (1F - (float) y / TALL <= 0.2F + 0.8F * bend) {
                graphics.fill(middle - 4, top + y, middle - 3, top + y + 1, STRING);
            }
        }
        float breath = (float) Math.clamp(StaminaHud.ratio(), 0, 1);
        int left = middle + 8;
        graphics.fill(left - 1, top - 1, left + 5, top + TALL + 1, BLACK);
        graphics.fill(left, top, left + 4, top + TALL, GREY);
        graphics.fill(left, top + TALL - Math.round(TALL * breath), left + 4, top + TALL, breath < 0.25F ? LAST : BREATH);
    }
}
