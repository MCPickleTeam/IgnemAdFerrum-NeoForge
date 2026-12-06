package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.network.StatusS2C;

/**
 * The player's condition on the hud, in the art of the condition system: a row of status icons over the health bar
 * (bleeding, a broken bone, bruises, cold, heat, wet, tired, burdened, noisy, hidden; each calm, or alarming when
 * it matters), and a paper doll at the bottom left (the body's zones coloured by their wounds, with a pip for each
 * worn layer of the zone showing its wear). The doll shows in a fight, when wounded, and for a while after a blow.
 */
public final class StatusHud {
    static final Identifier ICONS = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/hud/status_icons.png");
    static final Identifier DOLL = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/hud/condition.png");
    private static final long DOLL_AFTER_CHANGE_MS = 8000;

    /** The icons of the status atlas, in its order (16 px each; calm row 0, alarming row 1). */
    public enum Icon {
        BLEEDING, FRACTURE, BRUISE, COLD, HEAT, WET, DIRTY, EXHAUSTED, NOISY, HIDDEN, SPOTTED, BURDEN, BLOODY;

        public String key() {
            return "status.iaf." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** A status the player is in, calm or alarming. */
    public record Shown(Icon icon, boolean alarm) {}

    private static StatusS2C status;
    private static long changedAt;

    private StatusHud() {
    }

    public static void install() {
        StatusS2C.clientHandler = packet -> {
            StatusS2C old = status;
            status = packet;
            if (old == null || woundScore(old) != woundScore(packet)) {
                changedAt = System.currentTimeMillis();
            }
        };
    }

    public static StatusS2C status() {
        return status;
    }

    public static void clear() {
        status = null;
    }

    private static int woundScore(StatusS2C s) {
        int score = s.bleeding() * 100;
        for (int zone = 0; zone < s.bruises().length; zone++) {
            score += s.bruises()[zone] + s.cuts()[zone] * 3 + s.fractures()[zone] * 9;
        }
        return score;
    }

    /** What the player is in now, in the order the icons are shown. */
    public static List<Shown> statuses() {
        List<Shown> shown = new ArrayList<>();
        StatusS2C s = status;
        if (s == null) {
            return shown;
        }
        if (s.bleeding() > 0) {
            shown.add(new Shown(Icon.BLEEDING, s.bleeding() >= 2));
        }
        int fractures = 0;
        int bruises = 0;
        for (int zone = 0; zone < s.bruises().length; zone++) {
            fractures += s.fractures()[zone];
            bruises += s.bruises()[zone];
        }
        if (fractures > 0) {
            shown.add(new Shown(Icon.FRACTURE, true));
        }
        if (bruises > 0) {
            shown.add(new Shown(Icon.BRUISE, bruises >= 3));
        }
        if (s.has(StatusS2C.EXHAUSTED)) {
            shown.add(new Shown(Icon.EXHAUSTED, s.has(StatusS2C.SEVERE_EXHAUSTION)));
        }
        if (s.has(StatusS2C.COLD)) {
            shown.add(new Shown(Icon.COLD, s.has(StatusS2C.SEVERE_COLD)));
        }
        if (s.has(StatusS2C.HEAT)) {
            shown.add(new Shown(Icon.HEAT, false));
        }
        if (s.has(StatusS2C.WET)) {
            shown.add(new Shown(Icon.WET, s.has(StatusS2C.COLD)));
        }
        if (s.has(StatusS2C.BLOODY)) {
            shown.add(new Shown(Icon.BLOODY, s.has(StatusS2C.SOAKED_IN_BLOOD)));
        }
        if (s.has(StatusS2C.DIRTY)) {
            shown.add(new Shown(Icon.DIRTY, s.has(StatusS2C.FILTHY)));
        }
        if (s.has(StatusS2C.BURDEN)) {
            shown.add(new Shown(Icon.BURDEN, s.has(StatusS2C.HEAVY_BURDEN)));
        }
        if (s.has(StatusS2C.NOISY)) {
            shown.add(new Shown(Icon.NOISY, false));
        }
        if (s.has(StatusS2C.HIDDEN)) {
            shown.add(new Shown(Icon.HIDDEN, false));
        }
        return shown;
    }

    public static void icon(GuiGraphicsExtractor graphics, Shown shown, int x, int y) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, shown.icon().ordinal() * 16, shown.alarm() ? 16 : 0,
                16, 16, 256, 64);
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        StatusS2C s = status;
        if (player == null || s == null || minecraft.options.hideGui || player.isSpectator()) {
            return;
        }
        // the icons, over the health bar from its left end
        int x = graphics.guiWidth() / 2 - 91;
        int y = graphics.guiHeight() - 58;
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        for (Shown shown : statuses()) {
            if (!shown.alarm() || blink || shown.icon() != Icon.BLEEDING) {
                icon(graphics, shown, x, y);
            }
            x += 17;
        }
        // the paper doll
        boolean wounded = woundScore(s) > 0;
        boolean recent = System.currentTimeMillis() - changedAt < DOLL_AFTER_CHANGE_MS;
        // only while wounded (and a little after a wound changes), not for every fight
        if (ClientSettings.showDoll && (wounded || recent && woundScore(s) > 0)) {
            doll(graphics, 6, graphics.guiHeight() - 54, s);
        }
    }

    /** The wound state of a zone for the doll: 0 ok, 1 bruised, 2 cut (or bleeding), 3 broken. */
    public static int zoneState(StatusS2C s, int zone) {
        if (s.fractures()[zone] > 0) {
            return 3;
        }
        if (s.cuts()[zone] > 0) {
            return 2;
        }
        return s.bruises()[zone] > 0 ? 1 : 0;
    }

    /** The paper doll with its layer pips, 20 x 45 px plus pips to the right. */
    public static void doll(GuiGraphicsExtractor graphics, int x, int y, StatusS2C s) {
        graphics.fill(x - 3, y - 3, x + 47, y + 48, 0xA01A120C);
        graphics.blit(RenderPipelines.GUI_TEXTURED, DOLL, x, y, 40, 0, 20, 45, 256, 256);
        int[] overlayY = {24, 70, 116, 162, 208};
        for (int zone = 0; zone < 5; zone++) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, DOLL, x, y, zoneState(s, zone) * 21, overlayY[zone], 20, 45,
                    256, 256);
        }
        // pips: three layers (clothing, under-armour, armour) at the height of each zone
        int[] pipY = {3, 13, 21, 30, 40};
        int[] pipU = {0, 0, 7, 14, 21};                       // by condition: (none), whole, worn, damaged, broken
        for (int zone = 0; zone < 5; zone++) {
            for (int layer = 0; layer < 3; layer++) {
                int condition = s.layers()[zone * 3 + layer];
                int u = condition == 0 ? 28 : pipU[condition];
                graphics.blit(RenderPipelines.GUI_TEXTURED, DOLL, x + 23 + layer * 7, y + pipY[zone] - 3, u, layer * 7,
                        6, 6, 256, 256);
            }
        }
    }
}
