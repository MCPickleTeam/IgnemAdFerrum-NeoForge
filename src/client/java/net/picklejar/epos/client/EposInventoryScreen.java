package net.picklejar.epos.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatDamage;
import net.picklejar.epos.combat.DamageProfile;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.equipment.EquipmentItem;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.equipment.EposInventoryMenu;
import net.picklejar.epos.equipment.Layering;
import net.picklejar.epos.equipment.Looks;
import net.picklejar.epos.network.StatusS2C;
import net.picklejar.epos.skills.Skills;

public class EposInventoryScreen<M extends EposInventoryMenu> extends AbstractContainerScreen<M> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/gui/inventory/equipment.png");
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/gui/inventory/atlas.png");
    private static final Identifier GHOSTS = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/gui/inventory/ghosts.png");
    private static final int WIDTH = 252;
    private static final int HEIGHT = 234;
    private static final int TEXTURE = 256;
    private static final int TEXT = 0xFFE8D5B0;
    protected static final int TEXT_DIM = 0xFF9A8670;
    private static final Identifier ZONES = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/gui/condition_screen.png");
    private static final Identifier HITFLOW = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/gui/hud/hitflow.png");
    private static final int LOOKS_X = 143;
    private static final int LOOKS_Y = 172;
    private static final int LOOKS_REACH = 40;
    private static final int BOX_LEFT_X = 8;
    private static final int BOX_RIGHT_X = 212;
    private static final int BOX_WIDTH = 31;
    private static final int BOX_HEIGHT = 17;
    private static final int BOX_MAIN_Y = 187;
    private static final int BOX_HOTBAR_Y = 209;

    public EposInventoryScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
        titleLabelY = 11;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0, 0, WIDTH, HEIGHT, TEXTURE, TEXTURE);
        extractPlaces(graphics);
        extractMiddle(graphics, mouseX, mouseY, partialTick);
        extractRows(graphics);
        extractRightHand(graphics);
        extractBoxes(graphics, mouseX, mouseY);
    }

    public java.util.List<net.minecraft.client.renderer.Rect2i> rightHand() {
        Slot hand = menu.slots.get(EposInventoryMenu.RIGHT_HAND);
        return hand.isActive() ? java.util.List.of(new net.minecraft.client.renderer.Rect2i(leftPos + hand.x - 6, topPos + hand.y - 6, 28, 28)) : java.util.List.of();
    }

    private void extractRightHand(GuiGraphicsExtractor graphics) {
        Slot hand = menu.slots.get(EposInventoryMenu.RIGHT_HAND);
        if (hand.isActive()) {
            int x = leftPos + hand.x;
            int y = topPos + hand.y;
            graphics.fill(x - 6, y - 6, x + 22, y + 22, 0xFF0E0807);
            graphics.fill(x - 6, y - 5, x + 21, y + 21, PANEL);
            graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x - 1, y - 1, STRIP_X, BOX_HOTBAR_Y, 18, 18, TEXTURE, TEXTURE);
        }
    }

    protected void extractPlaces(GuiGraphicsExtractor graphics) {
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            extractGhost(graphics, menu.slotOf(kind), kind);
        }
    }

    protected final void extractGhost(GuiGraphicsExtractor graphics, Slot slot, EquipmentSlotKind kind) {
        if (!slot.hasItem()) {
            int[] uv = ghost(kind.ghost());
            graphics.blit(RenderPipelines.GUI_TEXTURED, GHOSTS, leftPos + slot.x, topPos + slot.y, uv[0], uv[1],
                    16, 16, 16, 16, 96, 48, 0x90FFFFFF);
        }
    }

    protected final void extractRecess(GuiGraphicsExtractor graphics, Slot slot, EquipmentSlotKind kind) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos + slot.x - 1, topPos + slot.y - 1,
                EposInventoryMenu.EQUIPMENT_X - 1 + kind.column * EposInventoryMenu.EQUIPMENT_STEP_X,
                EposInventoryMenu.EQUIPMENT_Y - 1 + kind.row * EposInventoryMenu.EQUIPMENT_STEP_Y, 18, 18, TEXTURE, TEXTURE);
    }

    protected void extractMiddle(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, leftPos + 94, topPos + 24, leftPos + 170,
                topPos + 160, 54, 0.0625F, mouseX, mouseY, minecraft.player);
        extractBody(graphics, mouseX, mouseY);
        extractLooks(graphics, mouseX, mouseY);
    }

    protected static final int PANEL = 0xFF221615;
    private static final int STRIP_X = 45;
    private static final int STRIP_END = 207;

    private void extractRows(GuiGraphicsExtractor graphics) {
        int places = TooHeavyTho.mainPlaces(minecraft.player);
        int onPage = Math.max(0, Math.min(9, places - menu.page() * 9));
        recess(graphics, BOX_MAIN_Y, onPage);
        recess(graphics, BOX_HOTBAR_Y, TooHeavyTho.hands());
        extractHolders(graphics, onPage);
        if (places == 0) {
            Component none = Component.translatable("equipment.epos.no_bag_short");
            graphics.text(font, none, leftPos + (STRIP_X + STRIP_END - font.width(none)) / 2, topPos + BOX_MAIN_Y + 5,
                    TEXT_DIM, false);
        }
    }

    private void extractHolders(GuiGraphicsExtractor graphics, int onPage) {
        for (int i = 0; i < onPage; i++) {
            int place = TooHeavyTho.BAG_START + menu.page() * 9 + i;
            if (TooHeavyTho.onlyFor(minecraft.player, place) && minecraft.player.getInventory().getItem(place).isEmpty()) {
                int x = leftPos + EposInventoryMenu.ROW_X + i * 18;
                int y = topPos + EposInventoryMenu.MAIN_Y;
                graphics.item(TooHeavyTho.holder(minecraft.player, place), x, y);
                graphics.fill(x, y, x + 16, y + 16, 0xB0221615);
            }
        }
    }

    private void recess(GuiGraphicsExtractor graphics, int y, int count) {
        int width = count > 0 ? count * 18 + 1 : 0;
        if (width > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos + STRIP_X, topPos + y, STRIP_X, y, width, 18,
                    TEXTURE, TEXTURE);
        }
        graphics.fill(leftPos + STRIP_X + width, topPos + y, leftPos + STRIP_END, topPos + y + 18, PANEL);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, titleLabelX, titleLabelY, TEXT, false);
    }

    private void extractLooks(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int looks = Looks.of(minecraft.player);
        int middle = leftPos + LOOKS_X;
        int y = topPos + LOOKS_Y;
        int at = middle + Math.round((float) looks * LOOKS_REACH / Looks.MOST);
        int color = looks < 0 ? 0xFFC0473A : looks > 0 ? 0xFFE0B860 : TEXT_DIM;
        graphics.fill(Math.min(middle, at), y, Math.max(middle, at) + 1, y + 1, color);
        graphics.fill(middle, y - 1, middle + 1, y + 2, TEXT_DIM);
        graphics.fill(at - 1, y - 2, at + 2, y + 3, color);
        String value = looks > 0 ? "+" + looks : String.valueOf(looks);
        graphics.text(font, value, at - font.width(value) / 2, y - 11, color, true);
        if (Math.abs(mouseX - middle) <= LOOKS_REACH + 3 && mouseY >= y - 11 && mouseY <= y + 4) {
            graphics.setTooltipForNextFrame(font, font.split(Component.translatable("condition.epos.looks", value), 200), mouseX, mouseY);
        }
    }

    private void extractBody(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        StatusS2C s = StatusHud.status();
        List<CombatDamage.WornLayer> worn = CombatDamage.worn(minecraft.player);
        for (int zone = 0; zone < Wounds.ZONES; zone++) {
            int y = topPos + EposInventoryMenu.EQUIPMENT_Y + zone * EposInventoryMenu.EQUIPMENT_STEP_Y;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ZONES, leftPos + 9, y, 95, 27 + zone * 26, 16, 16, TEXTURE, TEXTURE);
            DamageProfile defense = CombatDamage.defenseOf(worn, CombatDamage.partsOfZone(zone));
            double[] values = {defense.slash(), defense.thrust(), defense.strike()};
            graphics.pose().pushMatrix();
            graphics.pose().translate(leftPos + 30, y + 4);
            graphics.pose().scale(2.0F / 3.0F, 2.0F / 3.0F);
            for (int k = 0; k < 3; k++) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, HITFLOW, k * 29, 0, k * 12, 62, 11, 11, 160, 80);
                graphics.text(font, String.valueOf(Math.round(values[k])), k * 29 + 12, 2, TEXT, false);
            }
            graphics.pose().popMatrix();
            int state = s == null ? 0 : StatusHud.zoneState(s, zone);
            if (state > 0) {
                graphics.fill(leftPos + 9, y + 14, leftPos + 25, y + 16,
                        state == 1 ? 0xFF8A5AA0 : state == 2 ? 0xFFC0473A : TEXT);
            }
            if (overRow(mouseX, mouseY, y)) {
                Component text = Component.translatable("condition.epos.zone." + zone);
                if (s != null) {
                    text = text.copy().append("\n").append(woundText(s, zone));
                }
                graphics.setTooltipForNextFrame(font, font.split(text.copy().append("\n").append(Component.translatable(
                        "condition.epos.defense", Math.round(defense.slash()), Math.round(defense.thrust()),
                        Math.round(defense.strike()))), 200), mouseX, mouseY);
            }
        }
        if (s == null) {
            return;
        }
        double carry = Skills.carryFactor(minecraft.player);
        int y = topPos + EposInventoryMenu.EQUIPMENT_Y + Wounds.ZONES * EposInventoryMenu.EQUIPMENT_STEP_Y;
        StatusHud.icon(graphics, new StatusHud.Shown(StatusHud.Icon.BURDEN, s.has(StatusS2C.HEAVY_BURDEN)), leftPos + 9, y);
        graphics.fill(leftPos + 31, y + 4, leftPos + 31 + (int) Math.round(25 * Math.min(1.0, s.weight() / (Wounds.HEAVY_BURDEN_AT * carry))),
                y + 12, s.weight() > Wounds.HEAVY_BURDEN_AT * carry ? 0xFFC0473A : s.weight() > Wounds.BURDEN_AT * carry ? 0xFFC9A66B : 0xFFB8A27A);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS, leftPos + 57, y, 64, 0, 16, 16, 16, 16, TEXTURE, TEXTURE);
        graphics.text(font, String.valueOf(Math.round(s.warmth())), leftPos + 74, y + 4, TEXT, false);
        if (overRow(mouseX, mouseY, y)) {
            graphics.setTooltipForNextFrame(font, font.split(Component.translatable("condition.epos.load",
                    EquipmentItem.format(s.weight()), Math.round(Wounds.BURDEN_AT * carry), Math.round(s.warmth())), 200), mouseX, mouseY);
        }

        List<StatusHud.Shown> statuses = StatusHud.statuses();
        for (int i = 0; i < statuses.size(); i++) {
            StatusHud.Shown shown = statuses.get(i);
            int x = leftPos + (i < 5 ? 97 : 151);
            y = topPos + 134 - (i < 5 ? i : i - 5) * 17;
            StatusHud.icon(graphics, shown, x, y);
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                String name = shown.icon() == StatusHud.Icon.BLEEDING ? "condition.epos.bleeding." + Math.min(3, s.bleeding()) : shown.icon().key();
                graphics.setTooltipForNextFrame(font, font.split(Component.translatable(name).append("\n")
                        .append(Component.translatable(shown.icon().key() + ".desc")), 180), mouseX, mouseY);
            }
        }
    }

    private boolean overRow(int mouseX, int mouseY, int y) {
        return mouseX >= leftPos + 9 && mouseX < leftPos + 88 && mouseY >= y && mouseY < y + 17;
    }

    private static Component woundText(StatusS2C s, int zone) {
        if (s.fractures()[zone] > 0) {
            return Component.translatable("condition.epos.wound.broken");
        }
        if (s.cuts()[zone] > 0) {
            return Component.translatable("condition.epos.wound.cut", s.cuts()[zone]);
        }
        if (s.bruises()[zone] > 0) {
            return Component.translatable("condition.epos.wound.bruise", s.bruises()[zone]);
        }
        return Component.translatable("condition.epos.wound.none");
    }

    private void extractBoxes(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int page = menu.page() + 1;
        int places = TooHeavyTho.mainPlaces(minecraft.player);
        if (menu.pages() > 1) {
            centred(graphics, "‹", BOX_LEFT_X, BOX_MAIN_Y, over(mouseX, mouseY, BOX_LEFT_X, BOX_MAIN_Y));
            centred(graphics, "›", BOX_RIGHT_X, BOX_MAIN_Y, over(mouseX, mouseY, BOX_RIGHT_X, BOX_MAIN_Y));
            String pages = page + "/" + menu.pages();
            graphics.text(font, pages, leftPos + BOX_LEFT_X + BOX_WIDTH - font.width(pages) - 2, topPos + BOX_MAIN_Y + 9,
                    TEXT_DIM, false);
        } else if (places > 0) {
            ItemStack bag = menu.slotOf(menu.slotOf(EquipmentSlotKind.BAG).hasItem() ? EquipmentSlotKind.BAG : EquipmentSlotKind.BELT).getItem();
            graphics.item(bag, leftPos + BOX_LEFT_X + (BOX_WIDTH - 16) / 2, topPos + BOX_MAIN_Y + 1);
            int used = 0;
            for (int i = 0; i < places; i++) {
                if (!minecraft.player.getInventory().getItem(TooHeavyTho.BAG_START + i).isEmpty()) {
                    used++;
                }
            }
            centred(graphics, used + "/" + places, BOX_RIGHT_X, BOX_MAIN_Y, false);
        }
        boolean craftHovered = over(mouseX, mouseY, BOX_RIGHT_X, BOX_HOTBAR_Y);
        graphics.item(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(
                minecraft.player.isCreative() ? "compass" : "crafting_table"))), leftPos + BOX_RIGHT_X + (BOX_WIDTH - 16) / 2,
                topPos + BOX_HOTBAR_Y + 1);
        if (craftHovered) {
            graphics.fill(leftPos + BOX_RIGHT_X, topPos + BOX_HOTBAR_Y, leftPos + BOX_RIGHT_X + BOX_WIDTH,
                    topPos + BOX_HOTBAR_Y + BOX_HEIGHT, 0x30FFFFFF);
        }
    }

    private void centred(GuiGraphicsExtractor graphics, String text, int boxX, int boxY, boolean hovered) {
        graphics.text(font, text, leftPos + boxX + (BOX_WIDTH - font.width(text)) / 2, topPos + boxY + 5,
                hovered ? 0xFFFFD86B : TEXT, false);
    }

    private boolean over(double mouseX, double mouseY, int boxX, int boxY) {
        return mouseX >= leftPos + boxX && mouseX < leftPos + boxX + BOX_WIDTH
                && mouseY >= topPos + boxY && mouseY < topPos + boxY + BOX_HEIGHT;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        layeringHint(graphics, mouseX, mouseY);
        bagHint(graphics, mouseX, mouseY);
        if (tabs()) {
            ScreenTabs.render(graphics, font, ScreenTabs.Page.INVENTORY, leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
        }
        if (mouseY >= topPos + EposInventoryMenu.MAIN_Y && mouseY < topPos + EposInventoryMenu.MAIN_Y + 16
                && mouseX >= leftPos + EposInventoryMenu.ROW_X && mouseX < leftPos + EposInventoryMenu.ROW_X + 162
                && TooHeavyTho.mainPlaces(minecraft.player) == 0 && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font, Component.translatable("equipment.epos.no_bag"), mouseX, mouseY);
        }
        if (over(mouseX, mouseY, BOX_RIGHT_X, BOX_HOTBAR_Y) && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font, Component.translatable(minecraft.player.isCreative()
                    ? "equipment.epos.creative" : "equipment.epos.crafting"), mouseX, mouseY);
        }
    }

    private void bagHint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int column = Math.floorDiv(mouseX - leftPos - EposInventoryMenu.ROW_X, 18);
        int y = topPos + EposInventoryMenu.MAIN_Y;
        int place = TooHeavyTho.BAG_START + menu.page() * 9 + column;
        if (menu.getCarried().isEmpty() || column < 0 || column > 8 || mouseY < y || mouseY >= y + 16 || !TooHeavyTho.open(minecraft.player, place)
                || TooHeavyTho.takes(minecraft.player, place, menu.getCarried())) {
            return;
        }
        graphics.setTooltipForNextFrame(font, font.split(TooHeavyTho.onlyFor(minecraft.player, place)
                ? Component.translatable("equipment.epos.not_for", TooHeavyTho.holder(minecraft.player, place).getHoverName())
                : Component.translatable("equipment.epos.bulky"), 180), mouseX, mouseY);
    }

    private void layeringHint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        EquipmentSlotKind kind = null;
        for (EquipmentSlotKind each : EquipmentSlotKind.values()) {
            Slot slot = menu.slotOf(each);
            if (mouseX >= leftPos + slot.x && mouseX < leftPos + slot.x + 16 && mouseY >= topPos + slot.y
                    && mouseY < topPos + slot.y + 16) {
                kind = each;
            }
        }
        if (kind == null) {
            return;
        }
        Component hint = null;
        if (!menu.getCarried().isEmpty()) {
            EquipmentSlotKind base = Layering.missingBase(minecraft.player, kind, menu.getCarried());
            if (base != null && kind.accepts(menu.getCarried())) {
                hint = Component.translatable("equipment.epos.needs_base",
                        Component.translatable("equipment.epos.place." + base.ghost()));
            }
        } else if (menu.slotOf(kind).hasItem()) {
            EquipmentSlotKind over = Layering.wornOver(minecraft.player, kind);
            if (over != null) {
                hint = Component.translatable("equipment.epos.worn_over",
                        Component.translatable("equipment.epos.place." + over.ghost()));
            }
        }
        if (hint != null) {
            graphics.setTooltipForNextFrame(font, font.split(hint, 180), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (tabs() && menu.getCarried().isEmpty()
                    && ScreenTabs.click(ScreenTabs.Page.INVENTORY, event.x(), event.y(), leftPos, topPos, imageWidth, imageHeight)) {
                return true;
            }
            if (menu.pages() > 1 && over(event.x(), event.y(), BOX_LEFT_X, BOX_MAIN_Y)) {
                turnPage(EposInventoryMenu.BUTTON_PREVIOUS_PAGE);
                return true;
            }
            if (menu.pages() > 1 && over(event.x(), event.y(), BOX_RIGHT_X, BOX_MAIN_Y)) {
                turnPage(EposInventoryMenu.BUTTON_NEXT_PAGE);
                return true;
            }
            if (over(event.x(), event.y(), BOX_RIGHT_X, BOX_HOTBAR_Y) && menu.getCarried().isEmpty()) {
                EposInventoryScreens.openVanillaInventory();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (tabs() && menu.getCarried().isEmpty() && ScreenTabs.key(ScreenTabs.Page.INVENTORY, event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && menu.pages() > 1 && mouseY >= topPos + BOX_MAIN_Y && mouseY < topPos + BOX_MAIN_Y + BOX_HEIGHT) {
            turnPage(scrollY > 0 ? EposInventoryMenu.BUTTON_PREVIOUS_PAGE : EposInventoryMenu.BUTTON_NEXT_PAGE);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void turnPage(int button) {
        menu.clickMenuButton(minecraft.player, button);
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    protected boolean tabs() {
        return true;
    }

    private static int[] ghost(String name) {
        return switch (name) {
            case "hat" -> new int[] {0, 0};
            case "coif" -> new int[] {16, 0};
            case "helmet" -> new int[] {32, 0};
            case "shirt" -> new int[] {48, 0};
            case "chainmail" -> new int[] {64, 0};
            case "cuirass" -> new int[] {80, 0};
            case "gloves" -> new int[] {0, 16};
            case "sleeve" -> new int[] {16, 16};
            case "vambrace" -> new int[] {32, 16};
            case "trousers" -> new int[] {48, 16};
            case "chausses" -> new int[] {64, 16};
            case "greaves" -> new int[] {80, 16};
            case "shoes" -> new int[] {0, 32};
            case "socks" -> new int[] {16, 32};
            case "boots" -> new int[] {32, 32};
            case "tabard" -> new int[] {80, 32};
            default -> new int[] {64, 32};
        };
    }
}
