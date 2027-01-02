package net.picklejar.epos.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.network.GrindC2S;
import net.picklejar.epos.smithing.Edge;
import net.picklejar.epos.smithing.GrindstoneBlock;
import net.picklejar.epos.smithing.GrindstoneBlockEntity;

public final class GrindView {
    private static final float SWEEP = 50;
    private static final int CELL = 11;
    private static final int TALL = 4;
    private static final int BLACK = 0xC0000000;
    private static final int GREY = 0xFF8A8A8A;
    private static final int GOOD = 0xFF9DB36A;
    private static final int HOT = 0xFFC8553D;
    private static final int WHITE = 0xFFFFFFFF;
    private static boolean pushed;

    private GrindView() {
    }

    public static GrindstoneBlockEntity stone() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && Edge.has(player.getMainHandItem()) ? GrindstoneBlock.at(player) : null;
    }

    static float along(GrindstoneBlockEntity stone, float yaw) {
        float ahead = stone.getBlockState().getValue(GrindstoneBlock.FACING).getOpposite().toYRot();
        return Mth.clamp(0.5F - Mth.wrapDegrees(yaw - ahead) / SWEEP, 0, 1);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        GrindstoneBlockEntity stone = stone();
        if (stone == null || client.screen != null || client.getConnection() == null || !client.getConnection().hasChannel(GrindC2S.TYPE)) {
            pushed = false;
            return;
        }
        boolean forward = client.options.keyUp.isDown();
        boolean push = forward && !pushed;
        pushed = forward;
        boolean press = client.options.keyUse.isDown();
        if (push || (press || stone.pressed()) && client.level.getGameTime() % 2 == 0) {
            ClientPacketDistributor.sendToServer(new GrindC2S(along(stone, client.player.getYRot()), press, push));
        }
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (stone() != null) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    public static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && stone() != null) {
            event.setCanceled(true);
        }
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        GrindstoneBlockEntity stone = stone();
        if (stone == null || client.options.hideGui) {
            return;
        }
        List<Float> places = Edge.places(client.player.getMainHandItem());
        int wide = CELL * places.size();
        int left = (graphics.guiWidth() - wide) / 2;
        int top = graphics.guiHeight() / 2 + 34;
        graphics.fill(left - 1, top - 1, left + wide + 1, top + TALL + 1, BLACK);
        for (int i = 0; i < places.size(); i++) {
            int light = Math.round(70 + 185 * places.get(i));
            int x = left + wide - (i + 1) * CELL;
            graphics.fill(x, top, x + CELL - 1, top + TALL, 0xFF000000 | light << 16 | light << 8 | light);
        }
        int at = left + wide - Math.round(along(stone, client.player.getYRot()) * wide);
        graphics.fill(at - 1, top - 4, at + 1, top - 1, WHITE);
        float most = GrindstoneBlockEntity.HOT * 1.25F;
        int under = top + TALL + 4;
        graphics.fill(left - 1, under - 1, left + wide + 1, under + 3, BLACK);
        int good = left + Math.round(wide * GrindstoneBlockEntity.BEST / most);
        int hot = left + Math.round(wide * GrindstoneBlockEntity.HOT / most);
        graphics.fill(left, under, good, under + 2, GREY);
        graphics.fill(good, under, hot, under + 2, GOOD);
        graphics.fill(hot, under, left + wide, under + 2, HOT);
        int turn = left + Math.round(wide * Math.min(1, stone.speed() / most));
        graphics.fill(turn - 1, under - 2, turn + 1, under + 4, WHITE);
    }
}
