package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.picklejar.ignemadferrum.network.ThreatS2C;

/**
 * The danger sign at the top of the screen, as in Kingdom Come: an eye when a foe has noticed the player and is coming
 * (even unseen, from behind), red and pulsing when one is on them; a small mark round it points to where the nearest
 * comes from, and a word says it the moment it changes ("You have been noticed", "You are attacked").
 */
public final class ThreatHud {
    private static final long WORD_MS = 2500;

    private static int level;
    private static int foes;
    private static float bearing;
    private static long changedAt;

    private ThreatHud() {
    }

    public static void install() {
        ThreatS2C.clientHandler = packet -> {
            if (packet.level() > level) {
                changedAt = System.currentTimeMillis();
            }
            level = packet.level();
            foes = packet.foes();
            bearing = packet.bearing();
        };
    }

    public static void clear() {
        level = 0;
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (level == ThreatS2C.NONE || minecraft.options.hideGui || minecraft.player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        int cx = graphics.guiWidth() / 2;
        // under the locked foe's name and bars when there is one
        int top = LockOn.active() ? 34 : 6;
        boolean attacked = level == ThreatS2C.ATTACKED;
        boolean pulse = attacked && (now / 250) % 2 == 0;
        int x = cx - 8;
        StatusHud.icon(graphics, new StatusHud.Shown(StatusHud.Icon.SPOTTED, attacked), x, top);
        if (pulse) {
            graphics.fill(x - 1, top - 1, x + 17, top + 17, 0x40FF4030);
        }
        // where the nearest comes from: a mark on a ring round the eye (up = ahead)
        double angle = Math.toRadians(bearing);
        int mx = (int) Math.round(cx + Math.sin(angle) * 13);
        int my = (int) Math.round(top + 8 - Math.cos(angle) * 13);
        int colour = attacked ? 0xFFE0503A : 0xFFE8C060;
        graphics.fill(mx - 2, my - 2, mx + 2, my + 2, 0xFF1A120C);
        graphics.fill(mx - 1, my - 1, mx + 1, my + 1, colour);
        if (foes > 1) {
            String count = "×" + foes;
            graphics.text(minecraft.font, count, cx + 11, top + 4, colour, true);
        }
        if (now - changedAt < WORD_MS) {
            Component word = Component.translatable(attacked ? "combat.iaf.threat_attacked" : "combat.iaf.threat_noticed");
            graphics.text(minecraft.font, word, cx - minecraft.font.width(word) / 2, top + 19, colour, true);
        }
    }
}
