package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.picklejar.ignemadferrum.combat.AttackDirection;

/**
 * How a blow feels, after Kingdom Come Combat (MIT): a blow that lands stops the swing for a breath (hit stop) and
 * kicks the view the way the blade went; a blow taken rolls the view away from the side it came from and reddens the
 * edges of the sight, more when it got through the armour; a dodge rolls and dips the view towards the side of the
 * throw. All of it short and fading.
 */
public final class CombatFeedback {
    private static final float SHAKE_TICKS = 12;
    private static final float RECOIL_TICKS = 10;
    private static final float RED_TICKS = 11;
    private static final float DODGE_TICKS = 18;

    private static AttackDirection direction = AttackDirection.RIGHT;
    private static float strength = 1;
    private static float shake;
    private static float recoil;
    private static float red;
    private static float dodge;
    private static int dodgeSide;
    private static AttackDirection incoming = AttackDirection.RIGHT;
    private static long incomingMs;

    private CombatFeedback() {
    }

    /** The player's own blow landed. */
    public static void landed(AttackDirection blow, float damage) {
        direction = blow;
        strength = Math.min(1.2F, 0.45F + damage * 0.08F);
        shake = SHAKE_TICKS * 0.5F;
        recoil = RECOIL_TICKS;
        net.picklejar.ignemadferrum.client.anim.CombatAnimator.hitStop(Minecraft.getInstance().player, 70);
    }

    /** A blow was taken; it came from the last foe's swing seen aimed at the player, if recent. */
    public static void taken(float damage, boolean throughArmour) {
        direction = System.currentTimeMillis() - incomingMs < 1500 ? incoming : AttackDirection.RIGHT;
        strength = Math.min(1.6F, (throughArmour ? 0.9F : 0.5F) + damage * 0.06F);
        shake = SHAKE_TICKS;
        recoil = RECOIL_TICKS;
        if (throughArmour) {
            red = RED_TICKS;
        }
    }

    /** A foe's swing aimed at the player, from this side. */
    public static void incoming(AttackDirection side) {
        incoming = side;
        incomingMs = System.currentTimeMillis();
    }

    /** The player threw themselves aside (+1 left, -1 right) or back (0). */
    public static void dodged(int side) {
        dodgeSide = side;
        dodge = DODGE_TICKS;
    }

    public static void tick() {
        shake = Math.max(0, shake - 1);
        recoil = Math.max(0, recoil - 1);
        red = Math.max(0, red - 1);
        dodge = Math.max(0, dodge - 1);
    }

    private static float side() {
        return switch (direction) {
            case LEFT -> -1.0F;
            case RIGHT -> 1.0F;
            case TOP -> 0.45F;
            case THRUST -> -0.45F;
        };
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float partial = (float) event.getPartialTick();
        float roll = 0;
        float yaw = 0;
        float pitch = 0;
        if (shake > 0) {
            float progress = Mth.clamp((shake - partial) / SHAKE_TICKS, 0, 1);
            roll += side() * 6.2F * strength * progress * progress;
        }
        if (recoil > 0) {
            float r = Mth.clamp((recoil - partial) / RECOIL_TICKS, 0, 1);
            float wave = r * r * (3 - 2 * r);
            yaw += side() * 2.4F * strength * wave;
            pitch += switch (direction) {
                case TOP -> -1.4F;
                case THRUST -> 1.4F;
                default -> 0.5F;
            } * strength * wave;
        }
        if (dodge > 0) {
            float age = Mth.clamp(1 - (dodge - partial) / DODGE_TICKS, 0, 1);
            float wave = (float) Math.sin(age * Math.PI);
            roll += (dodgeSide > 0 ? -5.0F : dodgeSide < 0 ? 5.0F : 1.8F) * wave;
            pitch += (dodgeSide == 0 ? -1.5F : 2.0F) * wave;
        }
        if (roll != 0 || yaw != 0 || pitch != 0) {
            event.setRoll(event.getRoll() + roll);
            event.setYaw(event.getYaw() + yaw);
            event.setPitch(event.getPitch() + pitch);
        }
    }

    /** The reddened edges of sight after a wounding blow. */
    public static void render(GuiGraphicsExtractor graphics) {
        if (red <= 0 || Minecraft.getInstance().options.hideGui) {
            return;
        }
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float progress = Mth.clamp((red - partial) / RED_TICKS, 0, 1);
        int alpha = (int) (0.42F * progress * progress * 255);
        int edge = alpha << 24 | 0x8A0E0A;
        int clear = 0x008A0E0A;
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int band = h / 3;
        graphics.fillGradient(0, 0, w, band, edge, clear);
        graphics.fillGradient(0, h - band, w, h, clear, edge);
        graphics.fill(0, 0, w, h, (alpha / 4) << 24 | 0x8A0E0A);
    }
}
