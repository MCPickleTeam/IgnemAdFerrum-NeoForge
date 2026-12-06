package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.network.HitFlowS2C;

/**
 * The strip of a blow over the hotbar: the kind of damage, then the armour, the under-armour and the clothing of the
 * part that was struck, each showing what it did (a tick: stopped; dots: gave way worn; a cross: pierced; dashes: not
 * worn), with arrows lit as far as the blow got, and at the end what reached the body. It shows for the blows the
 * player deals and takes, and fades after a few seconds.
 */
public final class HitFlowHud {
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/hud/hitflow.png");
    private static final int ATLAS_W = 160;
    private static final int ATLAS_H = 80;
    private static final int CELL = 14;
    private static final long SHOW_MS = 3000;
    private static final long FADE_MS = 600;

    private static HitFlowS2C shown;
    private static long shownAt;

    private HitFlowHud() {
    }

    public static void install() {
        HitFlowS2C.clientHandler = packet -> {
            // the view jolts: hard when struck, a little when striking
            if (packet.taken()) {
                CombatFeedback.taken(packet.damage(), packet.wound() > 0);
            } else {
                CombatFeedback.landed(CombatRose.chosen(), packet.damage());
            }
            shown = packet;
            shownAt = System.currentTimeMillis();
        };
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        HitFlowS2C hit = shown;
        ClientSettings.load();
        if (hit == null || minecraft.options.hideGui || !ClientSettings.showHitStrip) {
            return;
        }
        long age = System.currentTimeMillis() - shownAt;
        if (age > SHOW_MS) {
            shown = null;
            return;
        }
        float alpha = age < SHOW_MS - FADE_MS ? 1 : (SHOW_MS - age) / (float) FADE_MS;
        int a = Math.round(alpha * 255);
        int width = 4 + CELL + 4 * 11 + 4 * CELL + 4;
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() - 102;

        Component title = Component.translatable(hit.taken() ? "hud.iaf.hitflow.taken" : "hud.iaf.hitflow.dealt",
                Component.translatable("combat.iaf.part." + hit.part()));
        int textWidth = minecraft.font.width(title);
        graphics.text(minecraft.font, title, (graphics.guiWidth() - textWidth) / 2, y - 11,
                a << 24 | (hit.taken() ? 0xE07A62 : 0xE8D5B0), true);
        graphics.fill(x - 1, y - 1, x + width + 1, y + CELL + 9, a * 7 / 8 << 24 | 0x4A2A22);
        graphics.fill(x, y, x + width, y + CELL + 8, a * 7 / 8 << 24 | 0x1E1412);

        int cx = x + 4;
        int cy = y + 4;
        int kindU = switch (hit.kind()) {
            case 1 -> 12;                                      // thrust
            case 2 -> 24;                                      // strike
            default -> 0;                                      // slash
        };
        blit(graphics, cx + 1, cy + 1, kindU, 62, 11, 11, alpha);
        cx += CELL;
        boolean through = true;
        int[] results = {hit.armour(), hit.underArmour(), hit.clothing()};
        int[] rows = {30, 15, 0};                              // layer3 armour, layer2 under-armour, layer1 clothing
        for (int i = 0; i < 3; i++) {
            cx = chevron(graphics, cx, cy, through, alpha);
            int column = switch (results[i]) {
                case 0 -> 0;
                case 1 -> 15;
                case 2 -> 30;
                default -> 45;
            };
            blit(graphics, cx, cy, column, rows[i], CELL, CELL, through ? alpha : alpha * 0.45F);
            if (results[i] == 0) {
                through = false;
            }
            cx += CELL;
        }
        cx = chevron(graphics, cx, cy, through, alpha);
        int bodyU = switch (hit.wound()) {
            case 1 -> 15;
            case 2 -> 30;
            case 3 -> 45;
            default -> 0;
        };
        blit(graphics, cx, cy, bodyU, 45, CELL, CELL, alpha);
    }

    private static int chevron(GuiGraphicsExtractor graphics, int cx, int cy, boolean hot, float alpha) {
        blit(graphics, cx + 3, cy + 2, hot ? 77 : 70, 45, 5, 9, alpha);
        return cx + 11;
    }

    private static void blit(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int w, int h, float alpha) {
        int colour = Math.round(Math.clamp(alpha, 0, 1) * 255) << 24 | 0xFFFFFF;
        graphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, u, v, w, h, ATLAS_W, ATLAS_H, colour);
    }
}
