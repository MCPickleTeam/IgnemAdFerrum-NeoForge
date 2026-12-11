package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.Guard;
import net.picklejar.ignemadferrum.combat.MobSwing;
import net.picklejar.ignemadferrum.combat.Swing;

/**
 * The warning of an incoming blow, as in Kingdom Come: when a foe close by, facing the player, winds up a swing, a
 * mark by the crosshair shows the side it comes from: red as it winds up, yellow with the guard on that side, green in the moment to
 * raise the guard for a perfect block (it then parries the blow and opens a master strike).
 */
public final class IncomingAttack {
    private static final double WARN_RANGE = 6.0;
    private static final long AFTER_MS = 350;

    private static int attacker = -1;
    private static AttackDirection direction;
    private static long hitAtMs;
    private static long startMs;

    private IncomingAttack() {
    }

    public static void onSwing(int entityId, AttackDirection swing, int durationTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return;
        }
        Entity entity = minecraft.level.getEntity(entityId);
        if (!(entity instanceof LivingEntity foe) || foe.distanceTo(player) > WARN_RANGE) {
            return;
        }
        Vec3 look = foe.getViewVector(1.0F).multiply(1, 0, 1).normalize();
        Vec3 toPlayer = player.position().subtract(foe.position()).multiply(1, 0, 1).normalize();
        if (look.dot(toPlayer) < 0.5) {
            return;                                            // not aimed at the player
        }
        double hitShare = foe instanceof Player ? Swing.HIT_AT : MobSwing.HIT_AT;
        attacker = entityId;
        direction = swing;
        CombatFeedback.incoming(swing);
        startMs = System.currentTimeMillis();
        hitAtMs = startMs + Math.round(durationTicks * 50 * hitShare);
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (attacker < 0 || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now > hitAtMs + AFTER_MS) {
            attacker = -1;
            return;
        }
        int cx = graphics.guiWidth() / 2;
        int cy = graphics.guiHeight() / 2;
        float fade = now > hitAtMs ? 1 - (now - hitAtMs) / (float) AFTER_MS : 1;
        int alpha = Math.round(255 * fade);
        // where it comes from, as seen facing the foe: their swing from the right arrives on our left
        double degrees = switch (direction) {
            case TOP -> 90;
            case RIGHT -> 180;
            case LEFT -> 0;
            case THRUST -> 270;
        };
        double angle = Math.toRadians(degrees);
        // the wedge itself tells the moment: red while the blow winds up, green in the moment for a parry if the
        // guard (the rose pick) is on its side, blinking red in that moment if the guard is on the wrong side
        // with a shield in the other hand any side is right, and the moment is longer by the shield's measure
        var player = net.minecraft.client.Minecraft.getInstance().player;
        var shield = net.picklejar.ignemadferrum.combat.CombatData.shield(player.getOffhandItem());
        boolean shielded = net.picklejar.ignemadferrum.combat.CombatData.isShield(player.getOffhandItem())
                && !net.picklejar.ignemadferrum.combat.Shields.twoHanded(player.getMainHandItem());
        long windowStart = hitAtMs - Math.round(net.picklejar.ignemadferrum.skills.Skills.perfectWindow(player)
                * (shielded ? shield.perfectWindow() : 1.0)) * 50L;
        boolean window = now >= windowStart && now <= hitAtMs + 50;
        boolean rightSide = shielded || CombatRose.chosen() == direction.asSeenByDefender();
        boolean blink = (now / 70) % 2 == 0;
        int colour = window && rightSide ? 0x5FD04A : window ? (blink ? 0xFF5A40 : 0x8A2018) : rightSide ? 0xD8A040 : 0xC0473A;
        int red = alpha << 24 | colour;
        int outline = (alpha * 3 / 4) << 24 | 0x1A120C;
        for (int i = 0; i < 6; i++) {
            // a thick wedge pointing at the centre
            double radius = 26 - i;
            int half = 6 - i;
            double ox = Math.cos(angle);
            double oy = -Math.sin(angle);
            for (int k = -half; k <= half; k++) {
                int x = (int) Math.round(cx + ox * radius - oy * k);
                int y = (int) Math.round(cy + oy * radius + ox * k);
                graphics.fill(x - 1, y - 1, x + 2, y + 2, outline);
            }
        }
        for (int i = 0; i < 6; i++) {
            double radius = 26 - i;
            int half = 5 - i;
            double ox = Math.cos(angle);
            double oy = -Math.sin(angle);
            for (int k = -half; k <= half; k++) {
                int x = (int) Math.round(cx + ox * radius - oy * k);
                int y = (int) Math.round(cy + oy * radius + ox * k);
                graphics.fill(x, y, x + 1, y + 1, red);
            }
        }
    }

    private static void shield(GuiGraphicsExtractor graphics, int cx, int top, int fill, int outline) {
        int[] widths = {9, 9, 9, 9, 7, 5, 3, 1};
        for (int row = 0; row < widths.length; row++) {
            int half = widths[row] / 2;
            graphics.fill(cx - half - 1, top + row - 1, cx + half + 2, top + row + 2, outline);
        }
        for (int row = 0; row < widths.length; row++) {
            int half = widths[row] / 2;
            graphics.fill(cx - half, top + row, cx + half + 1, top + row + 1, fill);
        }
    }
}
