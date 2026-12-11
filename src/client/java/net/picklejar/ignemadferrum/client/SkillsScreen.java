package net.picklejar.ignemadferrum.client;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.picklejar.ignemadferrum.combat.WeaponStats;
import net.picklejar.ignemadferrum.skills.Perk;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * The skills page ("Навички"): the attributes of the body on the left, the skills of arms on the right, each with its
 * level and how far it is to the next; the places kept for skills to come below, greyed. Hovering a skill says what it
 * does, what it gives at its level, how it is learned and (for an attribute) what death would take of it.
 */
public final class SkillsScreen extends Screen {
    private static final int WIDTH = 252;
    private static final int HEIGHT = 214;
    private static final int FRAME = 0xFF5A4030;
    private static final int PANEL = 0xF0221615;
    private static final int RECESS = 0xFF160E0D;
    private static final int BONE = 0xFFE8D5B0;
    private static final int FADED = 0xFF9C8A6A;
    private static final int DIM = 0xFF5E5040;
    private static final int GOLD = 0xFFD9B44A;
    private static final int COLUMN_W = 112;
    private static final int LEFT_X = 10;
    private static final int RIGHT_X = 130;
    private static final int ROW_H = 21;

    private int left;
    private int top;
    /** The skill whose perks are shown (null: the list of skills). */
    private Skill opened;
    private Skill hoveredRow;
    private static final int PERK_ROW = 22;
    private static final int PERK_TOP = 40;

    public SkillsScreen() {
        super(Component.translatable("screen.iaf.page.skills"));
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
        if (player == null) {
            return;
        }
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, FRAME);
        graphics.fill(left + 2, top + 2, left + WIDTH - 2, top + HEIGHT - 2, PANEL);
        graphics.text(font, title, left + (WIDTH - font.width(title)) / 2, top + 7, BONE, false);
        graphics.fill(left + 8, top + 18, left + WIDTH - 8, top + 19, FRAME);

        if (opened != null) {
            perkPage(graphics, player, mouseX, mouseY);
            ScreenTabs.render(graphics, font, ScreenTabs.Page.SKILLS, left, top, WIDTH, HEIGHT, mouseX, mouseY);
            return;
        }
        Skill hovered = null;
        int y = header(graphics, "skills.iaf.category.attribute", LEFT_X, 24);
        for (Skill skill : Skill.values()) {
            if (skill.category == Skill.Category.ATTRIBUTE) {
                if (row(graphics, player, skill, LEFT_X, y, mouseX, mouseY)) {
                    hovered = skill;
                }
                y += ROW_H;
            }
        }
        y = header(graphics, "skills.iaf.category.other", LEFT_X, y + 6);
        for (Skill skill : Skill.values()) {
            if (skill.category == Skill.Category.OTHER && skill.active) {
                // a skill that can be learned already (smithing): a full row with its level
                if (row(graphics, player, skill, LEFT_X, y, mouseX, mouseY)) {
                    hovered = skill;
                }
                y += ROW_H;
            } else if (skill.category == Skill.Category.OTHER) {
                graphics.text(font, Skills.name(skill), left + LEFT_X + 4, top + y, DIM, false);
                if (mouseX >= left + LEFT_X && mouseX < left + LEFT_X + COLUMN_W && mouseY >= top + y - 1
                        && mouseY < top + y + 10) {
                    hovered = skill;
                }
                y += 11;
            }
        }
        y = header(graphics, "skills.iaf.category.combat", RIGHT_X, 24);
        for (Skill skill : Skill.values()) {
            if (skill.category == Skill.Category.COMBAT) {
                if (row(graphics, player, skill, RIGHT_X, y, mouseX, mouseY)) {
                    hovered = skill;
                }
                y += ROW_H;
            }
        }
        hoveredRow = hovered != null && hovered.active ? hovered : null;
        if (hovered != null) {
            graphics.setTooltipForNextFrame(font, font.split(tooltip(player, hovered), 210), mouseX, mouseY);
        }
        ScreenTabs.render(graphics, font, ScreenTabs.Page.SKILLS, left, top, WIDTH, HEIGHT, mouseX, mouseY);
    }

    private int header(GuiGraphicsExtractor graphics, String key, int x, int y) {
        graphics.text(font, Component.translatable(key), left + x, top + y, GOLD, false);
        return y + 12;
    }

    /** A skill's row: name, level, and a bar of the way to the next level. True if the mouse is on it. */
    private boolean row(GuiGraphicsExtractor graphics, Player player, Skill skill, int x, int y, int mouseX, int mouseY) {
        int level = Skills.level(player, skill);
        double xp = Skills.xp(player, skill);
        double from = Skills.xpFor(level);
        double to = Skills.xpFor(Math.min(Skills.MAX_LEVEL, level + 1));
        double share = level >= Skills.MAX_LEVEL ? 1.0 : Math.clamp((xp - from) / Math.max(1, to - from), 0, 1);
        int rx = left + x;
        int ry = top + y;
        boolean over = mouseX >= rx && mouseX < rx + COLUMN_W && mouseY >= ry - 1 && mouseY < ry + ROW_H - 2;
        if (over) {
            graphics.fill(rx - 2, ry - 2, rx + COLUMN_W + 2, ry + ROW_H - 3, 0x20FFFFFF);
        }
        graphics.text(font, Skills.name(skill), rx + 2, ry, BONE, false);
        String number = String.valueOf(level);
        graphics.text(font, number, rx + COLUMN_W - font.width(number), ry, level >= 10 ? GOLD : BONE, false);
        int free = Skills.freePoints(player, skill);
        if (free > 0 && Perk.of(skill).stream().anyMatch(perk -> Skills.cannotLearn(player, perk) == null)) {
            // a perk can be chosen: a gold mark by the level
            String mark = "+" + free;
            graphics.text(font, mark, rx + COLUMN_W - font.width(number) - font.width(mark) - 4, ry, 0xFFFFD86B, false);
        }
        graphics.fill(rx + 2, ry + 11, rx + COLUMN_W, ry + 15, RECESS);
        graphics.fill(rx + 2, ry + 11, rx + 2 + (int) Math.round((COLUMN_W - 2) * share), ry + 15, 0xFFB8A27A);
        return over;
    }

    /** The perks of the opened skill: what each does, what it asks for, and which are taken. */
    private void perkPage(GuiGraphicsExtractor graphics, Player player, int mouseX, int mouseY) {
        boolean overBack = mouseX >= left + 8 && mouseX < left + 60 && mouseY >= top + 22 && mouseY < top + 34;
        graphics.text(font, Component.translatable("skills.iaf.perk.back"), left + 10, top + 24, overBack ? GOLD : FADED, false);
        Component head = Skills.name(opened).copy().append(" · ")
                .append(Component.translatable("skills.iaf.perk.header", Skills.level(player, opened), Skills.freePoints(player, opened)));
        graphics.text(font, head, left + WIDTH - 10 - font.width(head), top + 24, GOLD, false);
        Perk hovered = null;
        int y = top + PERK_TOP;
        for (Perk perk : Perk.of(opened)) {
            boolean learned = Skills.learned(player).contains(perk.id());
            boolean active = Skills.active(player, perk);
            String reason = Skills.cannotLearn(player, perk);
            boolean over = mouseX >= left + 8 && mouseX < left + WIDTH - 8 && mouseY >= y - 2 && mouseY < y + PERK_ROW - 4;
            int colour = active ? GOLD : learned ? FADED : reason == null ? BONE : DIM;
            graphics.fill(left + 8, y - 3, left + WIDTH - 8, y + PERK_ROW - 5, over ? 0x30FFFFFF : 0x18FFFFFF);
            if (reason == null) {
                graphics.fill(left + 8, y - 3, left + 10, y + PERK_ROW - 5, GOLD);   // can be taken now
            }
            boolean closed = "skills.iaf.perk.chosen_other".equals(reason);
            graphics.text(font, active ? "✔" : learned ? "·" : closed ? "✕" : "", left + 13, y + 3, closed ? 0xFF7A3A30 : colour, false);
            Perk other = perk.alternative();
            if (other != null && Perk.of(opened).indexOf(other) > Perk.of(opened).indexOf(perk)) {
                // the two offered at one level, joined by a bracket on the left: only one can be taken
                graphics.fill(left + 4, y + 2, left + 6, y + PERK_ROW + 12, FADED);
                graphics.fill(left + 4, y + 2, left + 8, y + 3, FADED);
                graphics.fill(left + 4, y + PERK_ROW + 11, left + 8, y + PERK_ROW + 12, FADED);
            }
            graphics.text(font, Skills.perkName(perk), left + 24, y + 3, colour, false);
            Component level = Component.translatable(perk.alternative() != null ? "skills.iaf.perk.choice"
                    : "skills.iaf.perk.min_level", perk.minLevel());
            graphics.text(font, level, left + WIDTH - 12 - font.width(level), y + 3,
                    Skills.level(player, opened) >= perk.minLevel() ? FADED : 0xFFA33A2C, false);
            if (over) {
                hovered = perk;
            }
            y += PERK_ROW;
        }
        if (hovered != null) {
            graphics.setTooltipForNextFrame(font, font.split(perkTooltip(player, hovered), 220), mouseX, mouseY);
        }
    }

    private Component perkTooltip(Player player, Perk perk) {
        MutableComponent text = Skills.perkName(perk).copy().withStyle(net.minecraft.ChatFormatting.GOLD);
        text.append("\n").append(Component.translatable("perk.iaf." + perk.kind().key() + ".desc"));
        text.append("\n").append(Component.translatable("skills.iaf.perk.min_level", perk.minLevel())
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        if (perk.requires() != null) {
            Perk before = Perk.byId(perk.requires());
            text.append("\n").append(Component.translatable("skills.iaf.perk.requires", Skills.perkName(before))
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        if (perk.alternative() != null) {
            text.append("\n").append(Component.translatable("skills.iaf.perk.or", Skills.perkName(perk), Skills.perkName(perk.alternative()))
                    .withStyle(net.minecraft.ChatFormatting.AQUA));
        }
        String reason = Skills.cannotLearn(player, perk);
        boolean learned = Skills.learned(player).contains(perk.id());
        if (learned && !Skills.active(player, perk)) {
            text.append("\n").append(Component.translatable("skills.iaf.perk.inactive").withStyle(net.minecraft.ChatFormatting.RED));
        } else if (reason == null) {
            text.append("\n").append(Component.translatable("skills.iaf.perk.click").withStyle(net.minecraft.ChatFormatting.YELLOW));
        } else if (!learned) {
            text.append("\n").append(Component.translatable(reason).withStyle(net.minecraft.ChatFormatting.RED));
        }
        return text;
    }

    /** The perk under the mouse on the perk page, or null. */
    private Perk perkAt(double mouseX, double mouseY) {
        int y = top + PERK_TOP;
        for (Perk perk : Perk.of(opened)) {
            if (mouseX >= left + 8 && mouseX < left + WIDTH - 8 && mouseY >= y - 2 && mouseY < y + PERK_ROW - 4) {
                return perk;
            }
            y += PERK_ROW;
        }
        return null;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /** What a skill is, what it gives now and how it is learned. */
    private Component tooltip(Player player, Skill skill) {
        MutableComponent text = Skills.name(skill).copy().withStyle(net.minecraft.ChatFormatting.GOLD);
        if (!skill.active) {
            return text.append("\n").append(Component.translatable("skills.iaf.coming"));
        }
        int level = Skills.level(player, skill);
        text.append("\n").append(Component.translatable("skills.iaf.level_of", level, Skills.MAX_LEVEL,
                Math.round(Skills.xp(player, skill)), Math.round(Skills.xpFor(Math.min(Skills.MAX_LEVEL, level + 1)))));
        text.append("\n").append(Component.translatable("skills.iaf." + skill.id() + ".desc"));
        text.append("\n").append(effect(player, skill).withStyle(net.minecraft.ChatFormatting.YELLOW));
        text.append("\n").append(Component.translatable("skills.iaf.perk.open", Skills.freePoints(player, skill))
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        if (skill.category == Skill.Category.ATTRIBUTE) {
            text.append("\n").append(Component.translatable(level <= Skills.SAFE_LEVEL ? "skills.iaf.death_safe"
                    : "skills.iaf.death_loss", Math.round(Skills.deathLoss(level) * 100), Skills.SAFE_LEVEL)
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        return text;
    }

    private static MutableComponent effect(Player player, Skill skill) {
        return switch (skill) {
            case STRENGTH -> Component.translatable("skills.iaf.effect.strength",
                    format(0.95 + 0.2 * (Skills.level(player, skill) - 1) / 19.0), format(Skills.carryFactor(player)));
            case VITALITY -> Component.translatable("skills.iaf.effect.vitality",
                    Math.round(Skills.staminaPool(player)), format(Skills.woundTaken(player)));
            case AGILITY -> Component.translatable("skills.iaf.effect.agility", format(Skills.dodgeCost(player)));
            case WARFARE -> Component.translatable("skills.iaf.effect.warfare", Skills.perfectWindow(player),
                    format(Skills.blockCost(player)));
            case BOW -> Component.translatable("skills.iaf.effect.bow", format(Skills.bowDamage(player)),
                    format(Skills.bowSway(player)));
            default -> {
                int style = switch (skill) {
                    case LONG_BLADE -> WeaponStats.LONGSWORD;
                    case BLUNT -> WeaponStats.HEAVY;
                    case POLEARM -> WeaponStats.POLEARM;
                    case UNARMED -> WeaponStats.FISTS;
                    default -> WeaponStats.ONE_HANDED;
                };
                yield Component.translatable("skills.iaf.effect.weapon", format(Skills.meleeDamage(player, style)),
                        format(Skills.swingCost(player, style)));
            }
        };
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (opened != null) {
            if (event.button() == 1 || event.button() == 0 && event.x() >= left + 8 && event.x() < left + 60
                    && event.y() >= top + 22 && event.y() < top + 34) {
                opened = null;
                return true;
            }
            Perk perk = event.button() == 0 ? perkAt(event.x(), event.y()) : null;
            if (perk != null && Skills.cannotLearn(minecraft.player, perk) == null) {
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                        new net.picklejar.ignemadferrum.network.LearnPerkC2S(perk.id()));
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1.0F));
                return true;
            }
        } else if (event.button() == 0 && hoveredRow != null) {
            opened = hoveredRow;
            return true;
        }
        if (event.button() == 0 && ScreenTabs.click(ScreenTabs.Page.SKILLS, event.x(), event.y(), left, top, WIDTH, HEIGHT)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (opened != null && event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            opened = null;
            return true;
        }
        if (ScreenTabs.key(ScreenTabs.Page.SKILLS, event)) {
            return true;
        }
        if (net.picklejar.ignemadferrum.IgnemAdFerrumClient.SKILLS_KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
