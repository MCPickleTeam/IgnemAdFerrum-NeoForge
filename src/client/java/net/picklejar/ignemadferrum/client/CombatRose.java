package net.picklejar.ignemadferrum.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.client.anim.CombatAnimator;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.Swing;
import net.picklejar.ignemadferrum.network.AttackDirectionC2S;
import net.picklejar.ignemadferrum.network.AttackStartC2S;
import net.picklejar.ignemadferrum.network.SwingS2C;
import net.picklejar.ignemadferrum.settings.Features;
import org.lwjgl.glfw.GLFW;

public final class CombatRose {
    public static final KeyMapping READY_KEY = new KeyMapping("key.iaf.ready", GLFW.GLFW_KEY_R, IgnemAdFerrumClient.KEYS);
    private static boolean ready;

    public static boolean inFight() {
        return LockOn.active() || ready;
    }

    public static boolean ready() {
        return ready;
    }

    private static final float PICK_THRESHOLD = 2.5F;
    private static final int RADIUS = 13;
    private static final int LIT = 0xFFE8D5B0;
    private static final int DIM = 0x70E8D5B0;
    private static final int OUTLINE = 0xC01A120C;

    private static AttackDirection chosen = AttackDirection.RIGHT;
    private static AttackDirection sent = null;
    private static float lastYaw = Float.NaN;
    private static float lastPitch;
    private static float swingX;
    private static float swingY;
    private static long pickedAt;

    private CombatRose() {
    }

    public static void feed(float yaw, float pitchUp) {
        swingX += yaw;
        swingY += pitchUp;
    }

    public static void clear() {
        ready = false;
        reset();
    }

    public static void reset() {
        chosen = AttackDirection.RIGHT;
        swingX = 0;
        swingY = 0;
    }

    public static AttackDirection chosen() {
        return chosen;
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (!event.isAttack() || player == null || !armed(player) || player.isSpectator()
                || minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.BLOCK) {
            return;
        }
        if (minecraft.hitResult instanceof EntityHitResult hit
                && (!(hit.getEntity() instanceof LivingEntity)
                        || hit.getEntity() instanceof ArmorStand)) {
            return;
        }
        if (minecraft.getConnection() == null || !minecraft.getConnection().hasChannel(
                AttackStartC2S.TYPE)) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!LockOn.active() && minecraft.crosshairPickEntity instanceof LivingEntity foe) {
            LockOn.lockOnto(foe);
        }
        if (player.isUsingItem() || StaminaHud.winded()
                || CombatAnimator.swinging(player.getId())) {
            return;
        }
        ClientPacketDistributor.sendToServer(new AttackStartC2S(chosen.ordinal()));
        CombatAnimator.start(player.getId(),
                SwingS2C.ATTACK, chosen,
                Swing.durationTicks(player.getMainHandItem(), StaminaHud.ratio(), player.getOffhandItem()) / 20F,
                Swing.style(player.getMainHandItem()));
    }

    private static boolean armed(Player player) {
        return true;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        boolean toggled = false;
        while (READY_KEY.consumeClick()) {
            toggled = !toggled;
        }
        if (toggled && player != null) {
            if (LockOn.active()) {
                LockOn.switchTarget();
            } else {
                ready = !ready;
            }
        }
        if (player == null) {
            lastYaw = Float.NaN;
            sent = null;
            return;
        }
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        if (LockOn.active() && minecraft.screen == null) {
            swingX *= 0.6F;
            swingY *= 0.6F;
        } else if (ready && minecraft.screen == null && !Float.isNaN(lastYaw)) {
            swingX = swingX * 0.6F + Mth.wrapDegrees(yaw - lastYaw);
            swingY = swingY * 0.6F - (pitch - lastPitch);
        } else {
            swingX = 0;
            swingY = 0;
        }
        lastYaw = yaw;
        lastPitch = pitch;

        AttackDirection picked = chosen;
        if (swingX * swingX + swingY * swingY > PICK_THRESHOLD * PICK_THRESHOLD) {
            double angle = Math.toDegrees(Math.atan2(swingY, swingX));
            if (angle < 0) {
                angle += 360;
            }
            if (angle >= 55 && angle < 125) {
                picked = AttackDirection.TOP;
            } else if (angle >= 125 && angle < 235) {
                picked = AttackDirection.LEFT;
            } else if (angle >= 235 && angle < 305) {
                picked = AttackDirection.THRUST;
            } else {
                picked = AttackDirection.RIGHT;
            }
        }
        if (picked != chosen) {
            chosen = picked;
            pickedAt = System.currentTimeMillis();
        }
        if (chosen != sent && minecraft.getConnection() != null) {
            sent = chosen;
            ClientPacketDistributor.sendToServer(new AttackDirectionC2S(chosen.ordinal()));
        }
    }

    public static void render(GuiGraphicsExtractor graphics) {
        if (!Features.on(Features.Feature.DIRECTIONAL_COMBAT)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.screen != null || player.isSpectator()
                || !minecraft.options.getCameraType().isFirstPerson() || !armed(player) || !inFight()) {
            return;
        }
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2;
        AttackDirection guarded = LockOn.target() == null ? null
                : CombatAnimator.guardOf(LockOn.target().getId());
        if (guarded != null) {
            double degrees = switch (guarded) {
                case TOP -> 90;
                case LEFT -> 180;
                case RIGHT -> 0;
                case THRUST -> 270;
            };
            double angle = Math.toRadians(degrees);
            int gx = (int) Math.round(x + Math.cos(angle) * (RADIUS + 7));
            int gy = (int) Math.round(y - Math.sin(angle) * (RADIUS + 7));
            graphics.fill(gx - 3, gy - 3, gx + 4, gy + 4, OUTLINE);
            graphics.fill(gx - 2, gy - 2, gx + 3, gy + 3, 0xFFC0473A);
            graphics.fill(gx - 1, gy - 1, gx + 2, gy + 2, 0xFF6E2018);
        }
        mark(graphics, x, y, 90, AttackDirection.TOP);
        mark(graphics, x, y, 180, AttackDirection.LEFT);
        mark(graphics, x, y, 0, AttackDirection.RIGHT);
        mark(graphics, x, y, 270, AttackDirection.THRUST);
    }

    private static void mark(GuiGraphicsExtractor graphics, int cx, int cy, double degrees, AttackDirection direction) {
        boolean lit = direction == chosen;
        double angle = Math.toRadians(degrees);
        int swell = lit && System.currentTimeMillis() - pickedAt < 120 ? 2 : 0;
        double radius = RADIUS + swell;
        double ox = Math.cos(angle);
        double oy = -Math.sin(angle);
        double px = -oy;
        double py = ox;
        int half = lit ? 3 : 2;
        for (int pass = lit ? 0 : 1; pass < 2; pass++) {
            for (int i = -half; i <= half + (lit ? 1 : 0); i++) {
                boolean tip = i > half;
                double along = tip ? radius - 2 : radius;
                double across = tip ? 0 : i;
                int mx = (int) Math.round(cx + ox * along + px * across);
                int my = (int) Math.round(cy + oy * along + py * across);
                if (pass == 0) {
                    graphics.fill(mx - 1, my - 1, mx + 2, my + 2, OUTLINE);
                } else {
                    graphics.fill(mx, my, mx + 1, my + 1, lit ? LIT : DIM);
                }
            }
        }
    }

    private static void dot(GuiGraphicsExtractor graphics, int x, int y, int size, int colour) {
        if (size > 0) {
            graphics.fill(x - 1, y - 1, x + 2, y + 2, OUTLINE);
            graphics.fill(x, y, x + 1, y + 1, colour);
        } else {
            graphics.fill(x, y, x + 1, y + 1, colour);
        }
    }
}
