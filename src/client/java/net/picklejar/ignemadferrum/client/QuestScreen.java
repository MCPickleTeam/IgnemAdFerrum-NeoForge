package net.picklejar.ignemadferrum.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.network.GuideS2C;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

public final class QuestScreen extends Screen {
    private static final int WIDTH = 252;
    private static final int HEIGHT = 214;
    private static final int FRAME = 0xFF5A4030;
    private static final int PANEL = 0xF0221615;
    private static final int BONE = 0xFFE8D5B0;
    private static final int FADED = 0xFF9C8A6A;
    private static final int DIM = 0xFF5E5040;
    private static final int GOLD = 0xFFD9B44A;
    private static final int LIST_X = 10;
    private static final int LIST_W = 92;
    private static final int PAGE_X = 112;
    private static final int PAGE_W = 130;
    private static final int BODY_TOP = 26;
    private static final int BODY_BOTTOM = HEIGHT - 24;
    private static final int LINE = 10;

    private int left;
    private int top;
    private String chosen;
    private int scroll;
    private int listHeight;
    private String link;
    private String linkBook;
    private int linkX;
    private int linkY;
    private int linkWidth;

    public QuestScreen() {
        super(Component.translatable("screen.iaf.page.quests"));
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(net.picklejar.ignemadferrum.network.OpenedC2S.QUESTS);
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
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, FRAME);
        graphics.fill(left + 2, top + 2, left + WIDTH - 2, top + HEIGHT - 2, PANEL);
        graphics.text(font, title, left + (WIDTH - font.width(title)) / 2, top + 7, BONE, false);
        graphics.fill(left + 8, top + 18, left + WIDTH - 8, top + 19, FRAME);

        GuideS2C guide = GuideS2C.shown;
        if (guide.quests().isEmpty()) {
            String why = !Features.on(Features.Feature.GUIDE) ? "guide.iaf.off_server" : guide.skipped() ? "guide.iaf.off" : "guide.iaf.none";
            int y = top + 80;
            for (FormattedCharSequence line : font.split(Component.translatable(why), WIDTH - 60)) {
                graphics.text(font, line, left + (WIDTH - font.width(line)) / 2, y, FADED, false);
                y += LINE;
            }
        } else {
            GuideS2C.Quest current = guide.current();
            graphics.fill(left + LIST_X + LIST_W + 4, top + BODY_TOP, left + LIST_X + LIST_W + 5, top + BODY_BOTTOM, FRAME);
            list(graphics, guide, current, mouseX, mouseY);
            page(graphics, guide, picked(guide), current, mouseX, mouseY);
        }
        if (Features.on(Features.Feature.GUIDE)) {
            Component text = switchText();
            graphics.text(font, text, left + WIDTH - 10 - font.width(text), top + HEIGHT - 15,
                    overSwitch(mouseX, mouseY) ? GOLD : FADED, false);
        }
        ScreenTabs.render(graphics, font, ScreenTabs.Page.QUESTS, left, top, WIDTH, HEIGHT, mouseX, mouseY);
    }

    private GuideS2C.Quest picked(GuideS2C guide) {
        for (GuideS2C.Quest quest : guide.quests()) {
            if (quest.title().equals(chosen)) {
                return quest;
            }
        }
        return guide.current() != null ? guide.current() : guide.quests().getLast();
    }

    private List<FormattedCharSequence> name(GuideS2C.Quest quest) {
        return font.split(Component.translatable(quest.title()), LIST_W - 12);
    }

    private void list(GuiGraphicsExtractor graphics, GuideS2C guide, GuideS2C.Quest current, int mouseX, int mouseY) {
        GuideS2C.Quest picked = picked(guide);
        GuideS2C.Quest hovered = questAt(mouseX, mouseY);
        graphics.enableScissor(left + LIST_X - 2, top + BODY_TOP - 2, left + LIST_X + LIST_W + 2, top + BODY_BOTTOM);
        int y = top + BODY_TOP - scroll;
        for (GuideS2C.Quest quest : ordered(guide)) {
            if (quest == null) {
                graphics.text(font, Component.translatable("guide.iaf.finished"), left + LIST_X, y + 2, DIM, false);
                graphics.fill(left + LIST_X, y + LINE + 2, left + LIST_X + LIST_W, y + LINE + 3, FRAME);
                y += LINE + 8;
                continue;
            }
            List<FormattedCharSequence> lines = name(quest);
            int bottom = y + lines.size() * LINE + 2;
            if (quest == picked || quest == hovered) {
                graphics.fill(left + LIST_X - 2, y - 2, left + LIST_X + LIST_W + 2, bottom, quest == picked ? 0x30FFFFFF : 0x18FFFFFF);
            }
            int colour = quest.done() ? FADED : quest == current ? GOLD : DIM;
            GuideHud.box(graphics, left + LIST_X, y, quest.done(), colour);
            for (FormattedCharSequence line : lines) {
                graphics.text(font, line, left + LIST_X + 11, y, colour, false);
                y += LINE;
            }
            y += 5;
        }
        listHeight = y + scroll - top - BODY_TOP;
        graphics.disableScissor();
    }

    private static List<GuideS2C.Quest> ordered(GuideS2C guide) {
        List<GuideS2C.Quest> list = new java.util.ArrayList<>();
        guide.quests().stream().filter(quest -> !quest.done()).forEach(list::add);
        List<GuideS2C.Quest> finished = guide.quests().stream().filter(GuideS2C.Quest::done).toList();
        if (!finished.isEmpty()) {
            list.add(null);
            list.addAll(finished);
        }
        return list;
    }

    private GuideS2C.Quest questAt(double mouseX, double mouseY) {
        if (mouseX < left + LIST_X - 2 || mouseX >= left + LIST_X + LIST_W + 2 || mouseY < top + BODY_TOP - 2
                || mouseY >= top + BODY_BOTTOM) {
            return null;
        }
        int y = top + BODY_TOP - scroll;
        for (GuideS2C.Quest quest : ordered(GuideS2C.shown)) {
            if (quest == null) {
                y += LINE + 8;
                continue;
            }
            int next = y + name(quest).size() * LINE + 5;
            if (mouseY >= y - 2 && mouseY < next - 2) {
                return quest;
            }
            y = next;
        }
        return null;
    }

    private void page(GuiGraphicsExtractor graphics, GuideS2C guide, GuideS2C.Quest quest, GuideS2C.Quest current, int mouseX, int mouseY) {
        link = null;
        int x = left + PAGE_X;
        int y = text(graphics, quest.heading(), x, top + BODY_TOP, PAGE_W, GOLD) + 4;
        for (GuideS2C.Step step : quest.steps()) {
            if (step.done()) {
                continue;
            }
            int colour = step.done() ? FADED : BONE;
            GuideHud.box(graphics, x, y, step.done(), colour);
            y = text(graphics, Component.translatable(step.text()), x + 11, y, PAGE_W - 11, colour) + 4;
            for (GuideS2C.Part part : step.parts()) {
                y = text(graphics, Component.literal("- " + KeyNames.fill(part.text())), x + 17, y - 2, PAGE_W - 17,
                        part.done() ? FADED : BONE) + 3;
            }
            break;
        }
        Skill skill = Skill.byId(quest.skill());
        if (skill != null) {
            y = text(graphics, Component.translatable("guide.iaf.reward", Math.round(quest.xp()), Skills.name(skill)), x, y + 4, PAGE_W,
                    quest.done() ? DIM : FADED);
        }
        String target = quest.info();
        int hash = target.indexOf('#');
        InfoChapters.Chapter chapter = target.isEmpty() ? null : InfoChapters.get(hash < 0 ? target : target.substring(0, hash));
        if (chapter != null) {
            Component text = Component.translatable("guide.iaf.info_link", Component.translatable(chapter.title()));
            linkX = x;
            linkY = y + 6;
            linkWidth = Math.min(PAGE_W, font.width(text));
            boolean over = mouseX >= linkX && mouseX < linkX + linkWidth && mouseY >= linkY - 1 && mouseY < linkY + LINE;
            text(graphics, text.copy().withStyle(style -> style.withUnderlined(true)), x, linkY, PAGE_W, over ? GOLD : FADED);
            link = target;
            linkBook = chapter.book();
        }
    }

    private int text(GuiGraphicsExtractor graphics, Component text, int x, int y, int width, int colour) {
        for (FormattedCharSequence line : font.split(text, width)) {
            graphics.text(font, line, x, y, colour, false);
            y += LINE;
        }
        return y;
    }

    private static Component switchText() {
        return Component.translatable(GuideS2C.shown.skipped() ? "guide.iaf.turn_on" : "guide.iaf.turn_off");
    }

    private boolean overSwitch(double mouseX, double mouseY) {
        return mouseX >= left + WIDTH - 10 - font.width(switchText()) && mouseX < left + WIDTH - 10
                && mouseY >= top + HEIGHT - 17 && mouseY < top + HEIGHT - 5;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (Features.on(Features.Feature.GUIDE) && overSwitch(event.x(), event.y())) {
                minecraft.player.connection.sendCommand(GuideS2C.shown.skipped() ? "iaf guide resume" : "iaf guide skip");
                return true;
            }
            if (link != null && event.x() >= linkX && event.x() < linkX + linkWidth && event.y() >= linkY - 1 && event.y() < linkY + LINE) {
                minecraft.setScreen(new InfoScreen(this, linkBook, link));
                return true;
            }
            GuideS2C.Quest quest = questAt(event.x(), event.y());
            if (quest != null) {
                chosen = quest.title();
                return true;
            }
            if (ScreenTabs.click(ScreenTabs.Page.QUESTS, event.x(), event.y(), left, top, WIDTH, HEIGHT)) {
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.clamp(scroll - (int) (scrollY * 12), 0, Math.max(0, listHeight - (BODY_BOTTOM - BODY_TOP)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ScreenTabs.key(ScreenTabs.Page.QUESTS, event)) {
            return true;
        }
        if (IgnemAdFerrumClient.QUESTS_KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
