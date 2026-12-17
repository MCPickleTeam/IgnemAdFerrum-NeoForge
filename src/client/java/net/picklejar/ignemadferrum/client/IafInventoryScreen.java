package net.picklejar.ignemadferrum.client;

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
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.CombatDamage;
import net.picklejar.ignemadferrum.combat.DamageProfile;
import net.picklejar.ignemadferrum.combat.Wounds;
import net.picklejar.ignemadferrum.equipment.Carrying;
import net.picklejar.ignemadferrum.equipment.EquipmentItem;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.equipment.IafInventoryMenu;
import net.picklejar.ignemadferrum.equipment.Layering;
import net.picklejar.ignemadferrum.network.StatusS2C;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * The inventory with the layered equipment: the player in the middle niche; to the right what they wear, clothing,
 * crafting grid.
 */
public class IafInventoryScreen extends AbstractContainerScreen<IafInventoryMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/inventory/equipment.png");
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/inventory/atlas.png");
    private static final Identifier GHOSTS = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/inventory/ghosts.png");
    private static final int WIDTH = 252;
    private static final int HEIGHT = 234;
    private static final int TEXTURE = 256;
    private static final int TEXT = 0xFFE8D5B0;
    private static final int TEXT_DIM = 0xFF9A8670;
    private static final Identifier ZONES = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/condition_screen.png");
    private static final Identifier HITFLOW = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/gui/hud/hitflow.png");
    // the big boxes at the ends of the two rows: page back, page on, (off hand), crafting
    private static final int BOX_LEFT_X = 8;
    private static final int BOX_RIGHT_X = 212;
    private static final int BOX_WIDTH = 31;
    private static final int BOX_HEIGHT = 17;
    private static final int BOX_MAIN_Y = 187;
    private static final int BOX_HOTBAR_Y = 209;

    public IafInventoryScreen(IafInventoryMenu menu, Inventory inventory, Component title) {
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
        // pictures of what each empty place takes
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            Slot slot = menu.slotOf(kind);
            if (!slot.hasItem()) {
                int[] uv = ghost(kind.ghost());
                graphics.blit(RenderPipelines.GUI_TEXTURED, GHOSTS, leftPos + slot.x, topPos + slot.y, uv[0], uv[1],
                        16, 16, 16, 16, 96, 48, 0x90FFFFFF);
            }
        }
        // the player, in the niche
        InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, leftPos + 94, topPos + 24, leftPos + 170,
                topPos + 160, 54, 0.0625F, mouseX, mouseY, minecraft.player);
        extractBody(graphics, mouseX, mouseY);
        extractRows(graphics);
        extractBoxes(graphics, mouseX, mouseY);
    }

    // the panel colour between the recesses
    private static final int PANEL = 0xFF221615;
    private static final int STRIP_X = 45;
    private static final int STRIP_END = 207;

    // the two rows below: as many places as can be carried, the bag's on top (none without a bag) and the five at
    // hand below; where there are none the row is plain panel
    private void extractRows(GuiGraphicsExtractor graphics) {
        int places = Carrying.mainPlaces(minecraft.player);
        int onPage = Math.max(0, Math.min(9, places - menu.page() * 9));
        recess(graphics, BOX_MAIN_Y, onPage);
        recess(graphics, BOX_HOTBAR_Y, Carrying.hands());
        if (places == 0) {
            Component none = Component.translatable("equipment.iaf.no_bag_short");
            graphics.text(font, none, leftPos + (STRIP_X + STRIP_END - font.width(none)) / 2, topPos + BOX_MAIN_Y + 5,
                    TEXT_DIM, false);
        }
    }

    // a row's recess cut to so many places, the rest of the row panel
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

    private void extractBody(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        StatusS2C s = StatusHud.status();
        List<CombatDamage.WornLayer> worn = CombatDamage.worn(minecraft.player);
        for (int zone = 0; zone < Wounds.ZONES; zone++) {
            int y = topPos + IafInventoryMenu.EQUIPMENT_Y + zone * IafInventoryMenu.EQUIPMENT_STEP_Y;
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
                Component text = Component.translatable("condition.iaf.zone." + zone);
                if (s != null) {
                    text = text.copy().append("\n").append(woundText(s, zone));
                }
                graphics.setTooltipForNextFrame(font, font.split(text.copy().append("\n").append(Component.translatable(
                        "condition.iaf.defense", Math.round(defense.slash()), Math.round(defense.thrust()),
                        Math.round(defense.strike()))), 200), mouseX, mouseY);
            }
        }
        if (s == null) {
            return;
        }
        double carry = Skills.carryFactor(minecraft.player);
        int y = topPos + IafInventoryMenu.EQUIPMENT_Y + Wounds.ZONES * IafInventoryMenu.EQUIPMENT_STEP_Y;
        StatusHud.icon(graphics, new StatusHud.Shown(StatusHud.Icon.BURDEN, s.has(StatusS2C.HEAVY_BURDEN)), leftPos + 9, y);
        graphics.fill(leftPos + 31, y + 4, leftPos + 31 + (int) Math.round(25 * Math.min(1.0, s.weight() / (Wounds.HEAVY_BURDEN_AT * carry))),
                y + 12, s.weight() > Wounds.HEAVY_BURDEN_AT * carry ? 0xFFC0473A : s.weight() > Wounds.BURDEN_AT * carry ? 0xFFC9A66B : 0xFFB8A27A);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS, leftPos + 57, y, 64, 0, 16, 16, 16, 16, TEXTURE, TEXTURE);
        graphics.text(font, String.valueOf(Math.round(s.warmth())), leftPos + 74, y + 4, TEXT, false);
        if (overRow(mouseX, mouseY, y)) {
            graphics.setTooltipForNextFrame(font, font.split(Component.translatable("condition.iaf.load",
                    EquipmentItem.format(s.weight()), Math.round(Wounds.BURDEN_AT * carry), Math.round(s.warmth())), 200), mouseX, mouseY);
        }

        List<StatusHud.Shown> statuses = StatusHud.statuses();
        for (int i = 0; i < statuses.size(); i++) {
            StatusHud.Shown shown = statuses.get(i);
            int x = leftPos + (i < 5 ? 97 : 151);
            y = topPos + 134 - (i < 5 ? i : i - 5) * 17;
            StatusHud.icon(graphics, shown, x, y);
            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                String name = shown.icon() == StatusHud.Icon.BLEEDING ? "condition.iaf.bleeding." + Math.min(3, s.bleeding()) : shown.icon().key();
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

    // page arrows and page number, the crafting button
    private void extractBoxes(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int page = menu.page() + 1;
        int places = Carrying.mainPlaces(minecraft.player);
        if (menu.pages() > 1) {
            centred(graphics, "‹", BOX_LEFT_X, BOX_MAIN_Y, over(mouseX, mouseY, BOX_LEFT_X, BOX_MAIN_Y));
            centred(graphics, "›", BOX_RIGHT_X, BOX_MAIN_Y, over(mouseX, mouseY, BOX_RIGHT_X, BOX_MAIN_Y));
            String pages = page + "/" + menu.pages();
            graphics.text(font, pages, leftPos + BOX_LEFT_X + BOX_WIDTH - font.width(pages) - 2, topPos + BOX_MAIN_Y + 9,
                    TEXT_DIM, false);
        } else if (places > 0) {
            // the bag worn, and how full it is
            ItemStack bag = menu.slotOf(EquipmentSlotKind.BAG).getItem();
            graphics.item(bag, leftPos + BOX_LEFT_X + (BOX_WIDTH - 16) / 2, topPos + BOX_MAIN_Y + 1);
            int used = 0;
            for (int i = 0; i < places; i++) {
                if (!minecraft.player.getInventory().getItem(Carrying.BAG_START + i).isEmpty()) {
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
        ScreenTabs.render(graphics, font, ScreenTabs.Page.INVENTORY, leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
        if (mouseY >= topPos + IafInventoryMenu.MAIN_Y && mouseY < topPos + IafInventoryMenu.MAIN_Y + 16
                && mouseX >= leftPos + IafInventoryMenu.ROW_X && mouseX < leftPos + IafInventoryMenu.ROW_X + 162
                && Carrying.mainPlaces(minecraft.player) == 0 && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font, Component.translatable("equipment.iaf.no_bag"), mouseX, mouseY);
        }
        if (over(mouseX, mouseY, BOX_RIGHT_X, BOX_HOTBAR_Y) && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font, Component.translatable(minecraft.player.isCreative()
                    ? "equipment.iaf.creative" : "equipment.iaf.crafting"), mouseX, mouseY);
        }
    }

    // why a worn thing cannot go on or come off here (the layering rule): hovering a place with something in hand that
    // needs its base first, or a base with something worn over it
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
                hint = Component.translatable("equipment.iaf.needs_base",
                        Component.translatable("equipment.iaf.place." + base.ghost()));
            }
        } else if (menu.slotOf(kind).hasItem()) {
            EquipmentSlotKind over = Layering.wornOver(minecraft.player, kind);
            if (over != null) {
                hint = Component.translatable("equipment.iaf.worn_over",
                        Component.translatable("equipment.iaf.place." + over.ghost()));
            }
        }
        if (hint != null) {
            graphics.setTooltipForNextFrame(font, font.split(hint, 180), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (menu.getCarried().isEmpty()
                    && ScreenTabs.click(ScreenTabs.Page.INVENTORY, event.x(), event.y(), leftPos, topPos, imageWidth, imageHeight)) {
                return true;
            }
            if (menu.pages() > 1 && over(event.x(), event.y(), BOX_LEFT_X, BOX_MAIN_Y)) {
                turnPage(IafInventoryMenu.BUTTON_PREVIOUS_PAGE);
                return true;
            }
            if (menu.pages() > 1 && over(event.x(), event.y(), BOX_RIGHT_X, BOX_MAIN_Y)) {
                turnPage(IafInventoryMenu.BUTTON_NEXT_PAGE);
                return true;
            }
            if (over(event.x(), event.y(), BOX_RIGHT_X, BOX_HOTBAR_Y) && menu.getCarried().isEmpty()) {
                IafInventoryScreens.openVanillaInventory();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (menu.getCarried().isEmpty() && ScreenTabs.key(ScreenTabs.Page.INVENTORY, event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && menu.pages() > 1 && mouseY >= topPos + BOX_MAIN_Y && mouseY < topPos + BOX_MAIN_Y + BOX_HEIGHT) {
            turnPage(scrollY > 0 ? IafInventoryMenu.BUTTON_PREVIOUS_PAGE : IafInventoryMenu.BUTTON_NEXT_PAGE);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void turnPage(int button) {
        menu.clickMenuButton(minecraft.player, button);
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    // where an empty-slot picture lies in ghosts.png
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
            case "charm" -> new int[] {48, 32};
            case "tabard" -> new int[] {80, 32};
            default -> new int[] {64, 32};
        };
    }
}
