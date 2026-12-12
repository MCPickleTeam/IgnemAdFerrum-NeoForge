package net.picklejar.ignemadferrum.client;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.CombatDamage;
import net.picklejar.ignemadferrum.combat.DamageProfile;
import net.picklejar.ignemadferrum.combat.Wounds;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.network.StatusS2C;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * The condition screen ("Стан"), in the art made for it: the player in the niche; for each zone of the body (head,
 * torso, arms, legs, feet) its three worn layers with a bar of their wear and what wounds the zone carries; the
 * statuses the player is in (hover for what they mean); how much is worn against what can be carried; and the
 * bleeding. Opened with its key (K by default).
 */
public final class ConditionScreen extends Screen {
    private static final Identifier HITFLOW =
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/hud/hitflow.png");
    private static final Identifier BACKGROUND =
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/condition_screen.png");
    private static final int WIDTH = 244;
    private static final int HEIGHT = 210;
    private static final int[] ROW_Y = {24, 50, 76, 102, 128};
    private static final int[] SLOT_X = {117, 135, 153};
    private static final int BONE = 0xFFE8D5B0;
    private static final int FADED = 0xFF9C8A6A;
    private static final int OXBLOOD = 0xFFC0473A;

    private int left;
    private int top;

    public ConditionScreen() {
        super(Component.translatable("condition.iaf.title"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        Player player = minecraft.player;
        StatusS2C s = StatusHud.status();
        if (player == null) {
            return;
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, left, top, 0, 0, WIDTH, HEIGHT, 256, 256);
        graphics.text(font, title, left + (WIDTH - font.width(title)) / 2, top + 6, BONE, false);
        InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, left + 12, top + 30, left + 80, top + 150, 48,
                0.0625F, mouseX, mouseY, player);

        for (int zone = 0; zone < Wounds.ZONES; zone++) {
            int rowY = top + ROW_Y[zone];
            for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
                if (kind.row != zone) {
                    continue;
                }
                int x = left + SLOT_X[kind.column];
                ItemStack stack = Wounds.worn(player, kind);
                if (stack.isEmpty()) {
                    continue;
                }
                graphics.item(stack, x, rowY + 3);
                double whole = stack.isDamageableItem()
                        ? 1.0 - stack.getDamageValue() / (double) Math.max(1, stack.getMaxDamage()) : 1.0;
                int barColour = whole > 0.75 ? 0xFFB8A27A : whole > 0.4 ? 0xFFC9A66B : whole > 0 ? 0xFFB0503C : 0xFF6E2018;
                graphics.fill(x + 1, rowY + 20, x + 1 + (int) Math.round(14 * whole), rowY + 21, barColour);
                if (mouseX >= x && mouseX < x + 16 && mouseY >= rowY + 3 && mouseY < rowY + 19) {
                    graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                }
            }
            // the zone's defense against cuts, stabs and blows, as the combat rule counts it (worn layers less)
            DamageProfile defense = CombatDamage
                    .defenseOf(CombatDamage.worn(player),
                            CombatDamage.partsOfZone(zone));
            int[] kindU = {0, 12, 24};
            double[] values = {defense.slash(), defense.thrust(), defense.strike()};
            // drawn at two thirds, so three-figure values fit the box
            graphics.pose().pushMatrix();
            graphics.pose().translate(left + 175, rowY + 7);
            graphics.pose().scale(2.0F / 3.0F, 2.0F / 3.0F);
            for (int k = 0; k < 3; k++) {
                int x = k * 30;
                graphics.blit(RenderPipelines.GUI_TEXTURED, HITFLOW, x, 0, kindU[k], 62, 11, 11, 160, 80);
                graphics.text(font, String.valueOf(Math.round(values[k])), x + 12, 2, BONE, false);
            }
            graphics.pose().popMatrix();
            if (s != null) {
                int state = StatusHud.zoneState(s, zone);
                if (state > 0) {
                    // a wound mark by the zone's picture
                    int colour = state == 1 ? 0xFF8A5AA0 : state == 2 ? OXBLOOD : 0xFFE8D5B0;
                    graphics.fill(left + 95, rowY + 18, left + 111, rowY + 20, colour);
                }
                if (mouseX >= left + 93 && mouseX < left + 236 && mouseY >= rowY && mouseY < rowY + 24
                        && !(mouseX >= left + 117 && mouseX < left + 171)) {
                    graphics.setTooltipForNextFrame(font, font.split(Component.translatable("condition.iaf.zone." + zone)
                            .append("\n").append(woundText(s, zone)).append("\n")
                            .append(Component.translatable("condition.iaf.defense", Math.round(defense.slash()),
                                    Math.round(defense.thrust()), Math.round(defense.strike()))), 200), mouseX, mouseY);
                }
            }
        }

        // statuses, two rows of eight
        List<StatusHud.Shown> statuses = StatusHud.statuses();
        for (int i = 0; i < Math.min(16, statuses.size()); i++) {
            int x = left + 93 + (i % 8) * 18 + 1;
            int y = top + (i < 8 ? 159 : 179) + 1;
            StatusHud.Shown shown = statuses.get(i);
            StatusHud.icon(graphics, shown, x, y);
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                graphics.setTooltipForNextFrame(font, font.split(Component.translatable(shown.icon().key())
                        .append("\n").append(Component.translatable(shown.icon().key() + ".desc")), 180), mouseX, mouseY);
            }
        }

        if (s != null) {
            // what is worn against what can be carried well
            double carry = Skills.carryFactor(player);  // strength bears more
            double load = Math.min(1.0, s.weight() / (Wounds.HEAVY_BURDEN_AT * carry));
            int barColour = s.weight() > Wounds.HEAVY_BURDEN_AT * carry ? OXBLOOD
                    : s.weight() > Wounds.BURDEN_AT * carry ? 0xFFC9A66B : 0xFFB8A27A;
            graphics.fill(left + 31, top + 169, left + 31 + (int) Math.round(50 * load), top + 177, barColour);
            StatusHud.icon(graphics, new StatusHud.Shown(StatusHud.Icon.BURDEN, s.has(StatusS2C.HEAVY_BURDEN)),
                    left + 9, top + 165);
            if (mouseX >= left + 9 && mouseX < left + 82 && mouseY >= top + 163 && mouseY < top + 182) {
                graphics.setTooltipForNextFrame(font, Component.translatable("condition.iaf.load",
                        String.format(Locale.ROOT, "%.1f", s.weight()),
                        String.format(Locale.ROOT, "%.0f", Wounds.BURDEN_AT * carry),
                        String.format(Locale.ROOT, "%.0f", s.warmth())), mouseX, mouseY);
            }
            Component bleeding = Component.translatable("condition.iaf.bleeding." + Math.min(3, s.bleeding()));
            graphics.text(font, bleeding, left + 13, top + 190, s.bleeding() > 0 ? OXBLOOD : FADED, false);
        }
        ScreenTabs.render(graphics, font, ScreenTabs.Page.CONDITION, left, top, WIDTH, HEIGHT, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && ScreenTabs.click(ScreenTabs.Page.CONDITION, event.x(), event.y(), left, top, WIDTH, HEIGHT)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ScreenTabs.key(ScreenTabs.Page.CONDITION, event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    // the worst of a zone's wounds, in words
    private static Component woundText(StatusS2C s, int zone) {
        if (s.fractures()[zone] > 0) {
            return Component.translatable("condition.iaf.wound.broken");
        }
        if (s.cuts()[zone] > 0) {
            return Component.translatable("condition.iaf.wound.cut", s.cuts()[zone]);
        }
        if (s.bruises()[zone] > 0) {
            return Component.translatable("condition.iaf.wound.bruise", s.bruises()[zone]);
        }
        return Component.translatable("condition.iaf.wound.none");
    }
}
