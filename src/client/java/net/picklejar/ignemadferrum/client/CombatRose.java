package net.picklejar.ignemadferrum.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.network.AttackDirectionC2S;
import org.lwjgl.glfw.GLFW;

/**
 * The combat rose around the crosshair, as in Kingdom Come. While a weapon is in hand, the way the mouse moves picks
 * the direction of the next blow: up for an overhead blow, left or right for a blow from that side, down for a thrust.
 * A click with the weapon then swings it that way (not at blocks: those are still mined). The picked direction is
 * lit on the rose and sent to the server, which uses it for the blow.
 */
public final class CombatRose {
    /** Combat readiness (R by default): the weapon or fists come up in a stance, with the rose, even with no foe picked. */
    public static final KeyMapping READY_KEY = new KeyMapping("key.iaf.ready", GLFW.GLFW_KEY_R, KeyMapping.Category.GAMEPLAY);
    private static boolean ready;

    /** In a fight: a foe picked (locked on), or ready for one. */
    public static boolean inFight() {
        return LockOn.active() || ready;
    }

    public static boolean ready() {
        return ready;
    }

    /** How far (in degrees, smoothed) the view must swing to pick a new direction. */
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

    /** Mouse movement handed over while locked on a foe (the view does not turn then). */
    public static void feed(float yaw, float pitchUp) {
        swingX += yaw;
        swingY += pitchUp;
    }

    /** Back to the plain blow from the right (when the fight is over). */
    public static void reset() {
        chosen = AttackDirection.RIGHT;
        swingX = 0;
        swingY = 0;
    }

    public static AttackDirection chosen() {
        return chosen;
    }

    /** A click to attack with a weapon in hand (not at a block) swings it instead of the vanilla jab. */
    public static void onInteraction(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (!event.isAttack() || player == null || !armed(player) || player.isSpectator()
                || minecraft.hitResult != null && minecraft.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            return;
        }
        // a thing that is not alive (a frame, a boat, a cart, an armour stand) is struck the vanilla way, to break it
        if (minecraft.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                && (!(hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity)
                        || hit.getEntity() instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
            return;
        }
        if (minecraft.getConnection() == null || !minecraft.getConnection().hasChannel(
                net.picklejar.ignemadferrum.network.AttackStartC2S.TYPE)) {
            return;                                            // a server without the mod: vanilla attacks
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        // striking first at someone starts the fight with them
        if (!LockOn.active() && minecraft.crosshairPickEntity instanceof net.minecraft.world.entity.LivingEntity foe) {
            LockOn.lockOnto(foe);
        }
        if (player.isUsingItem() || StaminaHud.winded()
                || net.picklejar.ignemadferrum.client.anim.CombatAnimator.swinging(player.getId())) {
            if (StaminaHud.winded()) {
                ClientPacketDistributor.sendToServer(new net.picklejar.ignemadferrum.network.AttackStartC2S(chosen.ordinal()));
            }
            return;
        }
        ClientPacketDistributor.sendToServer(new net.picklejar.ignemadferrum.network.AttackStartC2S(chosen.ordinal()));
        net.picklejar.ignemadferrum.client.anim.CombatAnimator.start(player.getId(),
                net.picklejar.ignemadferrum.network.SwingS2C.ATTACK, chosen,
                net.picklejar.ignemadferrum.combat.Swing.durationTicks(player.getMainHandItem(), StaminaHud.ratio(), player.getOffhandItem()) / 20F,
                net.picklejar.ignemadferrum.combat.Swing.style(player.getMainHandItem()));
    }

    /** Whatever is in hand fights: a weapon as itself, anything else (or nothing) as fists. */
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
                // locked on: R moves to the next foe; with none left, it lets go
                if (!LockOn.switchTarget()) {
                    minecraft.gui.setOverlayMessage(net.minecraft.network.chat.Component.translatable("combat.iaf.lock_released"), false);
                }
            } else {
                ready = !ready;
                minecraft.gui.setOverlayMessage(net.minecraft.network.chat.Component.translatable(
                        ready ? "combat.iaf.ready_on" : "combat.iaf.ready_off"), false);
            }
        }
        if (player == null) {
            lastYaw = Float.NaN;
            sent = null;
            return;
        }
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        // the mouse picks a direction in a fight: locked on a foe (LockOn hands its movement over by feed), or ready
        // with no foe picked, when the view turns as usual and its turning is read too
        if (LockOn.active() && minecraft.screen == null) {
            swingX *= 0.6F;
            swingY *= 0.6F;
        } else if (ready && minecraft.screen == null && !Float.isNaN(lastYaw)) {
            swingX = swingX * 0.6F + net.minecraft.util.Mth.wrapDegrees(yaw - lastYaw);
            swingY = swingY * 0.6F - (pitch - lastPitch);
        } else {
            swingX = 0;
            swingY = 0;
        }
        lastYaw = yaw;
        lastPitch = pitch;

        AttackDirection picked = chosen;
        if (swingX * swingX + swingY * swingY > PICK_THRESHOLD * PICK_THRESHOLD) {
            double angle = Math.toDegrees(Math.atan2(swingY, swingX));    // 0 right, 90 up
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
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.DIRECTIONAL_COMBAT)) {
            return;                                            // no rose when directional combat is off
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.screen != null || player.isSpectator()
                || !minecraft.options.getCameraType().isFirstPerson() || !armed(player) || !inFight()) {
            return;
        }
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2;
        // the side the locked foe guards: a blow from there will be blocked
        net.picklejar.ignemadferrum.combat.AttackDirection guarded = LockOn.target() == null ? null
                : net.picklejar.ignemadferrum.client.anim.CombatAnimator.guardOf(LockOn.target().getId());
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

    /** A mark of the rose: a small bar across its ray, lit and larger when picked (it swells for a moment). */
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
        // outlines first, so the lit pixels are not covered by their neighbours' outlines
        for (int pass = lit ? 0 : 1; pass < 2; pass++) {
            for (int i = -half; i <= half + (lit ? 1 : 0); i++) {
                boolean tip = i > half;                       // a point toward the centre: the blow comes from here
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
