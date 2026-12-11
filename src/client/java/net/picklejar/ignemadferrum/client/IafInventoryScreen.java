package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.ArmorStats;
import net.picklejar.ignemadferrum.combat.BodyPart;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.equipment.EquipmentItem;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.equipment.IafInventoryMenu;

/**
 * The inventory with the layered equipment: the player in the middle niche; to the right what they wear, clothing,
 * under-armour and armour for each part of the body, and the accessories; to the left how well they are protected,
 * how warm and how laden; below, the backpack (turned page by page), the hotbar, the off hand and the way to the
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
    /** Stat rows: atlas u of the icon, translation key. */
    private static final int[] STAT_ICON_U = {96, 0, 16, 32, 48, 64};
    private static final String[] STAT_KEYS = {"defense", "slash", "pierce", "blunt", "weight", "warmth"};
    /** The big boxes at the ends of the two rows: page back, page on, (off hand), crafting. */
    private static final int BOX_LEFT_X = 8;
    private static final int BOX_RIGHT_X = 212;
    private static final int BOX_WIDTH = 31;
    private static final int BOX_HEIGHT = 17;
    private static final int BOX_MAIN_Y = 187;
    private static final int BOX_HOTBAR_Y = 209;
    /** Weight at which the bar is full (only shown for now). */
    private static final double FULL_LOAD_KG = 40.0;
    /** The places in the order the combat rule applies them: armour, then under-armour, then clothing. */
    private static final EquipmentSlotKind[] LAYER_ORDER = java.util.Arrays.stream(EquipmentSlotKind.values())
            .sorted(java.util.Comparator.comparingInt((EquipmentSlotKind kind) -> -kind.layer)).toArray(EquipmentSlotKind[]::new);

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
        extractStats(graphics);
        extractRows(graphics);
        extractBoxes(graphics, mouseX, mouseY);
    }

    /** The panel colour between the recesses. */
    private static final int PANEL = 0xFF221615;
    private static final int STRIP_X = 45;
    private static final int STRIP_END = 207;

    /**
     * The two rows below: as many places as can be carried, the bag's on top (none without a bag) and the five at
     * hand below; where there are none the row is plain panel.
     */
    private void extractRows(GuiGraphicsExtractor graphics) {
        int places = net.picklejar.ignemadferrum.equipment.Carrying.mainPlaces(minecraft.player);
        int onPage = Math.max(0, Math.min(9, places - menu.page() * 9));
        recess(graphics, BOX_MAIN_Y, onPage);
        recess(graphics, BOX_HOTBAR_Y, net.picklejar.ignemadferrum.equipment.Carrying.hands());
        if (places == 0) {
            Component none = Component.translatable("equipment.iaf.no_bag_short");
            graphics.text(font, none, leftPos + (STRIP_X + STRIP_END - font.width(none)) / 2, topPos + BOX_MAIN_Y + 5,
                    TEXT_DIM, false);
        }
    }

    /** A row's recess cut to so many places, the rest of the row panel. */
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

    /** Protection, warmth and load, from what is worn. */
    private void extractStats(GuiGraphicsExtractor graphics) {
        // the layers worn, outermost first, as the combat rule sees them
        EquipmentItem.Stats worn = EquipmentItem.Stats.NONE;
        java.util.List<net.picklejar.ignemadferrum.combat.CombatDamage.WornLayer> layers = new java.util.ArrayList<>();
        double armourWeight = 0;
        for (EquipmentSlotKind kind : LAYER_ORDER) {
            ItemStack stack = menu.slotOf(kind).getItem();
            if (stack.getItem() instanceof EquipmentItem item) {
                worn = worn.plus(item.stats());
            }
            ArmorStats stats = CombatData.armor(stack);
            if (!stats.parts().isEmpty()) {
                layers.add(new net.picklejar.ignemadferrum.combat.CombatDamage.WornLayer(stats, kind.layer, stack));
                if (!(stack.getItem() instanceof EquipmentItem)) {
                    armourWeight += stats.defense().total() / 30.0;   // vanilla pieces have no weight of their own
                }
            }
        }
        // defense against each kind, averaged over the body, worn things counting less as they wear
        net.picklejar.ignemadferrum.combat.DamageProfile defense = net.picklejar.ignemadferrum.combat.CombatDamage
                .defenseOf(layers, java.util.List.of(BodyPart.values()));
        double thrust = defense.thrust();
        double strike = defense.strike();
        double slash = defense.slash();
        double weight = worn.weight() + armourWeight;
        double[] values = {Math.round((thrust + strike + slash) / 3), Math.round(slash), Math.round(thrust),
                Math.round(strike), weight, worn.warmth()};
        for (int row = 0; row < values.length; row++) {
            int y = topPos + 28 + row * 22;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS, leftPos + 9, y, STAT_ICON_U[row], 0, 16, 16, 16, 16,
                    TEXTURE, TEXTURE);
            String label = Component.translatable("equipment.iaf.stat." + STAT_KEYS[row]).getString();
            String value = row == 4 ? Component.translatable("equipment.iaf.kg", EquipmentItem.format(values[row])).getString()
                    : EquipmentItem.format(values[row]);
            graphics.text(font, font.plainSubstrByWidth(label, 34), leftPos + 31, y + 4, TEXT_DIM, false);
            graphics.text(font, value, leftPos + 85 - font.width(value), y + 4, TEXT, false);
        }
        // load bar
        double load = Math.min(1.0, values[4] / FULL_LOAD_KG);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS, leftPos + 9, topPos + 161, 48, 0, 16, 16, 16, 16, TEXTURE, TEXTURE);
        int barWidth = (int) Math.round(54 * load);
        if (barWidth > 0) {
            graphics.fill(leftPos + 31, topPos + 165, leftPos + 31 + barWidth, topPos + 173,
                    load < 0.6 ? 0xFF8C7A4A : load < 0.85 ? 0xFFA8702E : 0xFFA33A2C);
        }
    }

    /** Page arrows and page number, the crafting button. */
    private void extractBoxes(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int page = menu.page() + 1;
        int places = net.picklejar.ignemadferrum.equipment.Carrying.mainPlaces(minecraft.player);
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
                if (!minecraft.player.getInventory().getItem(net.picklejar.ignemadferrum.equipment.Carrying.BAG_START + i).isEmpty()) {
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
                && net.picklejar.ignemadferrum.equipment.Carrying.mainPlaces(minecraft.player) == 0 && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font, Component.translatable("equipment.iaf.no_bag"), mouseX, mouseY);
        }
        if (over(mouseX, mouseY, BOX_RIGHT_X, BOX_HOTBAR_Y) && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font, Component.translatable(minecraft.player.isCreative()
                    ? "equipment.iaf.creative" : "equipment.iaf.crafting"), mouseX, mouseY);
        }
    }

    /**
     * Why a worn thing cannot go on or come off here (the layering rule): hovering a place with something in hand that
     * needs its base first, or a base with something worn over it.
     */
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
            EquipmentSlotKind base = net.picklejar.ignemadferrum.equipment.Layering.missingBase(minecraft.player, kind, menu.getCarried());
            if (base != null && kind.accepts(menu.getCarried())) {
                hint = Component.translatable("equipment.iaf.needs_base",
                        Component.translatable("equipment.iaf.place." + base.ghost()));
            }
        } else if (menu.slotOf(kind).hasItem()) {
            EquipmentSlotKind over = net.picklejar.ignemadferrum.equipment.Layering.wornOver(minecraft.player, kind);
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
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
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

    /** Where an empty-slot picture lies in ghosts.png. */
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
