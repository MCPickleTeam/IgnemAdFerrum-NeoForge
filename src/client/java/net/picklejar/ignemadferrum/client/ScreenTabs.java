package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.network.OpenInventoryC2S;
import org.lwjgl.glfw.GLFW;

/**
 * The character's pages, turned with arrows beside the panel (or the left and right keys): the inventory, the
 * condition and the skills, in a ring.
 */
public final class ScreenTabs {
    public enum Page {
        INVENTORY, CONDITION, SKILLS;

        Page step(int by) {
            Page[] all = values();
            return all[Math.floorMod(ordinal() + by, all.length)];
        }

        Component title() {
            return Component.translatable("screen.iaf.page." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private static final int ARROW_W = 14;
    private static final int ARROW_H = 26;
    private static final int GAP = 4;
    private static final int FRAME = 0xFF5A4030;
    private static final int FILL = 0xF0221615;
    private static final int BONE = 0xFFE8D5B0;
    private static final int GOLD = 0xFFFFD86B;

    private ScreenTabs() {
    }

    /** Opens a page in place of the one shown. */
    public static void open(Page page) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        if (minecraft.screen instanceof AbstractContainerScreen<?> container) {
            if (!container.getMenu().getCarried().isEmpty()) {
                return;                                        // something in hand: put it down first
            }
            if (page != Page.INVENTORY) {
                minecraft.player.closeContainer();
            }
        }
        switch (page) {
            case INVENTORY -> ClientPacketDistributor.sendToServer(OpenInventoryC2S.INSTANCE);
            case CONDITION -> minecraft.setScreen(new ConditionScreen());
            case SKILLS -> minecraft.setScreen(new SkillsScreen());
        }
    }

    private static int leftX(int left) {
        return left - GAP - ARROW_W;
    }

    private static int rightX(int left, int width) {
        return left + width + GAP;
    }

    private static int arrowY(int top, int height) {
        return top + (height - ARROW_H) / 2;
    }

    private static boolean inside(double x, double y, int ax, int ay) {
        return x >= ax && x < ax + ARROW_W && y >= ay && y < ay + ARROW_H;
    }

    /** The two arrows beside a panel, and the next page's name over the one hovered. */
    public static void render(GuiGraphicsExtractor graphics, Font font, Page current, int left, int top, int width,
            int height, int mouseX, int mouseY) {
        int y = arrowY(top, height);
        arrow(graphics, font, "‹", leftX(left), y, inside(mouseX, mouseY, leftX(left), y));
        arrow(graphics, font, "›", rightX(left, width), y, inside(mouseX, mouseY, rightX(left, width), y));
        if (inside(mouseX, mouseY, leftX(left), y)) {
            graphics.setTooltipForNextFrame(font, current.step(-1).title(), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, rightX(left, width), y)) {
            graphics.setTooltipForNextFrame(font, current.step(1).title(), mouseX, mouseY);
        }
    }

    private static void arrow(GuiGraphicsExtractor graphics, Font font, String glyph, int x, int y, boolean hovered) {
        graphics.fill(x, y, x + ARROW_W, y + ARROW_H, FRAME);
        graphics.fill(x + 1, y + 1, x + ARROW_W - 1, y + ARROW_H - 1, FILL);
        graphics.text(font, glyph, x + (ARROW_W - font.width(glyph)) / 2 + 1, y + (ARROW_H - 8) / 2,
                hovered ? GOLD : BONE, false);
    }

    /** Turns the page if an arrow was clicked. */
    public static boolean click(Page current, double x, double y, int left, int top, int width, int height) {
        int ay = arrowY(top, height);
        if (inside(x, y, leftX(left), ay)) {
            open(current.step(-1));
            return true;
        }
        if (inside(x, y, rightX(left, width), ay)) {
            open(current.step(1));
            return true;
        }
        return false;
    }

    /** Turns the page with the left and right keys. */
    public static boolean key(Page current, KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_LEFT) {
            open(current.step(-1));
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_RIGHT) {
            open(current.step(1));
            return true;
        }
        return false;
    }
}
