package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.picklejar.ignemadferrum.combat.Stamina;
import net.picklejar.ignemadferrum.combat.Vitals;
import net.picklejar.ignemadferrum.network.StaminaS2C;

/**
 * The Kingdom Come-like hud in place of the hearts, the hunger bar and the armour points: a health bar (oxblood, with
 * the part just lost trailing off in bone) and a stamina bar (bone; the part that wounds and hunger hold back is
 * darkened) over the hotbar, and a word for hunger over the health bar whenever the player is not simply fed.
 */
public final class StaminaHud {
    private static final int BAR_WIDTH = 86;
    private static final int BAR_HEIGHT = 5;
    private static final int FRAME = 0xFF1A120C;
    private static final int EMPTY = 0xFF2E2219;
    private static final int HELD_BACK = 0xFF4A3526;
    private static final int HEALTH = 0xFF8E2A22;
    private static final int HEALTH_LIGHT = 0xFFB8453A;
    private static final int TRAIL = 0xFFE8D5B0;
    private static final int STAMINA = 0xFFE8D5B0;
    private static final int STAMINA_LOW = 0xFFC9A66B;
    private static final int ABSORPTION = 0xFFD9B44A;

    private static float stamina = (float) Stamina.MAX;
    private static float maxStamina = (float) Stamina.MAX;
    private static float nourishment = 75;
    private static boolean winded;
    private static float shownStamina = (float) Stamina.MAX;
    private static float trailHealth = -1;

    private StaminaHud() {
    }

    public static void install() {
        StaminaS2C.clientHandler = packet -> {
            stamina = packet.stamina();
            maxStamina = packet.max();
            nourishment = packet.nourishment();
            winded = packet.winded();
        };
    }

    /** Out of breath (stamina ran dry, not yet back to a third): no sprint, no swing. */
    public static boolean winded() {
        return winded;
    }

    /** The breath a rested body holds (it grows with vitality): the whole bar. */
    private static float pool() {
        net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        return player == null ? (float) Stamina.MAX : (float) net.picklejar.ignemadferrum.skills.Skills.staminaPool(player);
    }

    public static float stamina() {
        return stamina;
    }

    public static double ratio() {
        return Math.min(1.0, stamina / pool());
    }

    /** The vanilla hearts, hunger and armour points give way to this hud (outside creative, where none is shown). */
    public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH) || event.getName().equals(VanillaGuiLayers.FOOD_LEVEL)
                || event.getName().equals(VanillaGuiLayers.ARMOR_LEVEL)) {
            event.setCanceled(true);
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            trailHealth = -1;
            return;
        }
        if ((winded || stamina <= 0) && player.isSprinting()) {
            player.setSprinting(false);
        }
        shownStamina += (stamina - shownStamina) * 0.35F;
        float health = player.getHealth();
        if (trailHealth < health) {
            trailHealth = health;
        } else {
            trailHealth = Math.max(health, trailHealth - player.getMaxHealth() * 0.012F);
        }
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isCreative() || player.isSpectator()) {
            return;
        }
        int centre = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 36;

        // health
        int healthX = centre - 91;
        float maxHealth = Math.max(1.0F, player.getMaxHealth());
        float health = player.getHealth();
        frame(graphics, healthX, y);
        int trail = width(Math.max(trailHealth, health) / maxHealth);
        int healthWidth = width(health / maxHealth);
        graphics.fill(healthX, y, healthX + trail, y + BAR_HEIGHT, TRAIL);
        boolean pulse = health / maxHealth < 0.25F && (System.currentTimeMillis() / 400) % 2 == 0;
        graphics.fill(healthX, y, healthX + healthWidth, y + BAR_HEIGHT, pulse ? HEALTH_LIGHT : HEALTH);
        graphics.fill(healthX, y, healthX + healthWidth, y + 1, HEALTH_LIGHT);
        float absorption = player.getAbsorptionAmount();
        if (absorption > 0) {
            graphics.fill(healthX, y - 2, healthX + width(Math.min(1.0F, absorption / maxHealth)), y - 1, ABSORPTION);
        }

        // stamina: what wounds and hunger hold back is darkened
        int staminaX = centre + 91 - BAR_WIDTH;
        frame(graphics, staminaX, y);
        int capWidth = width(maxStamina / pool());
        graphics.fill(staminaX + capWidth, y, staminaX + BAR_WIDTH, y + BAR_HEIGHT, HELD_BACK);
        for (int stripe = staminaX + capWidth; stripe < staminaX + BAR_WIDTH; stripe += 3) {
            graphics.fill(stripe, y, stripe + 1, y + BAR_HEIGHT, FRAME);
        }
        int staminaWidth = width(shownStamina / pool());
        int staminaColour = shownStamina < maxStamina * 0.25F ? STAMINA_LOW : STAMINA;
        if (winded) {
            // out of breath: the bar throbs oxblood until it is back to a third
            staminaColour = (System.currentTimeMillis() / 300) % 2 == 0 ? 0xFFA33A2C : 0xFF6E2018;
            graphics.fill(staminaX + width(0.33F * maxStamina / pool()), y - 2,
                    staminaX + width(0.33F * maxStamina / pool()) + 1, y + BAR_HEIGHT + 2, 0xFFE8D5B0);
        }
        graphics.fill(staminaX, y, staminaX + staminaWidth, y + BAR_HEIGHT, staminaColour);
        graphics.fill(staminaX, y + BAR_HEIGHT - 1, staminaX + staminaWidth, y + BAR_HEIGHT, 0xFFBFA885);

        hungerDial(graphics, healthX - 15, y + 2);
    }

    /**
     * Nourishment as a round dial, as in Kingdom Come: a disc that fills clockwise from the top as the player eats,
     * with a bowl on it; overeating lays a golden ring around it, and the disc goes oxblood (blinking when starving)
     * as hunger grows.
     */
    private static void hungerDial(GuiGraphicsExtractor graphics, int cx, int cy) {
        Vitals.Hunger hunger = Vitals.Hunger.of(nourishment);
        int fill = switch (hunger) {
            case OVERFED, FED -> 0xFFE8D5B0;
            case HUNGRY -> 0xFFC9A66B;
            case FAMISHED -> 0xFFB0503C;
            case STARVING -> (System.currentTimeMillis() / 400) % 2 == 0 ? 0xFFC0473A : 0xFF6E2018;
        };
        double share = Math.clamp(nourishment / Vitals.OVERFED, 0.0, 1.0);
        double over = Math.clamp((nourishment - Vitals.OVERFED) / (Vitals.MAX_NOURISHMENT - Vitals.OVERFED), 0.0, 1.0);
        int radius = 8;
        for (int dy = -radius - 1; dy <= radius + 1; dy++) {
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                double distance = Math.sqrt((dx + 0.5) * (dx + 0.5) + (dy + 0.5) * (dy + 0.5));
                double turn = (Math.atan2(dx + 0.5, -(dy + 0.5)) / (2 * Math.PI) + 1.0) % 1.0;
                int colour;
                if (distance > radius + 1) {
                    continue;
                } else if (distance > radius) {
                    colour = turn < over ? 0xFFD9B44A : FRAME;
                } else if (distance > radius - 1) {
                    colour = FRAME;
                } else {
                    colour = turn < share ? fill : EMPTY;
                }
                graphics.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, colour);
            }
        }
        // a bowl
        int ink = 0xFF1A120C;
        graphics.fill(cx - 4, cy - 1, cx + 4, cy, ink);
        graphics.fill(cx - 3, cy, cx + 3, cy + 2, ink);
        graphics.fill(cx - 2, cy + 2, cx + 2, cy + 3, ink);
        graphics.fill(cx - 1, cy - 4, cx, cy - 2, ink);
        graphics.fill(cx + 1, cy - 5, cx + 2, cy - 2, ink);
    }

    private static void frame(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + BAR_HEIGHT + 1, FRAME);
        graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, EMPTY);
    }

    private static int width(float ratio) {
        return Math.round(BAR_WIDTH * Math.clamp(ratio, 0.0F, 1.0F));
    }
}
