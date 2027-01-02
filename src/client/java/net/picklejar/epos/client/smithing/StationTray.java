package net.picklejar.epos.client.smithing;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.client.HandsHotbar;
import net.picklejar.epos.client.PaperUi;
import net.picklejar.epos.equipment.RightHand;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.network.StationActionC2S;
import net.picklejar.epos.smithing.AssemblyBenchBlockEntity;

public final class StationTray {
    private static final int COLUMNS = 5;
    private static final int CELL = 20;
    private static final int PAD = 10;
    private static final int HEAD = 26;
    private static final int FOOT = 26;
    private static final int EDGE = 14;
    private static final int LIFT = 32;
    private static final int FROM_TABLE = -2;
    private static final int NOTHING = -1;
    private static final double CLICK = 4;

    private record Cell(int slot, int x, int y) {
        boolean has(double mx, double my) {
            return mx >= x && my >= y && mx < x + CELL && my < y + CELL;
        }
    }

    private static int carried = NOTHING;
    private static int chosen = NOTHING;
    private static double pressX;
    private static double pressY;
    private static boolean pressing;

    private StationTray() {
    }

    static void forget() {
        carried = NOTHING;
        chosen = NOTHING;
        pressing = false;
    }

    private static boolean fits(int slot) {
        ItemStack stack = Minecraft.getInstance().player.getInventory().getItem(slot);
        return !stack.isEmpty() && AssemblyBenchBlockEntity.workable(stack);
    }

    static boolean scroll(int by) {
        AssemblyBenchBlockEntity bench = shown() ? bench() : null;
        if (bench == null || !bench.piece().isEmpty() || carried != NOTHING) {
            return false;
        }
        List<Integer> slots = cells().stream().map(Cell::slot).filter(StationTray::fits).toList();
        if (slots.isEmpty()) {
            return false;
        }
        int at = slots.indexOf(chosen);
        chosen = slots.get(at < 0 ? by > 0 ? 0 : slots.size() - 1 : Math.floorMod(at + by, slots.size()));
        return true;
    }

    public static ItemStack ready() {
        AssemblyBenchBlockEntity bench = chosen == NOTHING || carried != NOTHING || !shown() ? null : bench();
        return bench != null && bench.piece().isEmpty() && fits(chosen)
                ? Minecraft.getInstance().player.getInventory().getItem(chosen) : ItemStack.EMPTY;
    }

    static boolean layReady() {
        if (ready().isEmpty()) {
            return false;
        }
        send("lay", chosen);
        chosen = NOTHING;
        return true;
    }

    private static boolean shown() {
        Minecraft mc = Minecraft.getInstance();
        return StationView.working() && !StationView.isAnvil() && mc.player != null && mc.screen == null && !mc.options.hideGui
                && (carried != NOTHING || BenchMark.motion() == null && !(bench() != null && BenchScene.of(bench()) != null));
    }

    private static int places() {
        return TooHeavyTho.mainPlaces(Minecraft.getInstance().player);
    }

    private static int rows() {
        return (places() + COLUMNS - 1) / COLUMNS;
    }

    private static int left() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth() - EDGE - COLUMNS * CELL - 2 * PAD;
    }

    private static int height() {
        return HEAD + rows() * CELL + FOOT;
    }

    private static int top() {
        return Math.max(EDGE, Minecraft.getInstance().getWindow().getGuiScaledHeight() - LIFT - height());
    }

    private static List<Cell> cells() {
        var player = Minecraft.getInstance().player;
        List<Cell> cells = new ArrayList<>();
        int x = Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2 - HandsHotbar.width() / 2;
        int y = Minecraft.getInstance().getWindow().getGuiScaledHeight() - 21;
        for (int i = 0; i < TooHeavyTho.hands(); i++) {
            cells.add(new Cell(i, x + 1 + i * CELL, y));
        }
        if (!player.getOffhandItem().isEmpty()) {
            cells.add(new Cell(Inventory.SLOT_OFFHAND, player.getMainArm() == HumanoidArm.LEFT ? x + HandsHotbar.width() + 8 : x - 28, y));
        }
        if (!RightHand.free(player)) {
            cells.add(new Cell(RightHand.PLACE, player.getMainArm() == HumanoidArm.LEFT ? x - 28 : x + HandsHotbar.width() + 8, y));
        }
        for (int i = 0; i < places(); i++) {
            cells.add(new Cell(TooHeavyTho.BAG_START + i, left() + PAD + i % COLUMNS * CELL, top() + HEAD + i / COLUMNS * CELL));
        }
        return cells;
    }

    private static Cell cellAt(double mx, double my) {
        return cells().stream().filter(cell -> cell.has(mx, my)).findFirst().orElse(null);
    }

    static boolean over(double mx, double my) {
        return shown() && (cellAt(mx, my) != null || bag(mx, my));
    }

    private static boolean bag(double mx, double my) {
        return places() > 0 && mx >= left() && my >= top() && mx < left() + COLUMNS * CELL + 2 * PAD && my < top() + height();
    }

    private static AssemblyBenchBlockEntity bench() {
        return Minecraft.getInstance().level.getBlockEntity(StationView.station()) instanceof AssemblyBenchBlockEntity bench ? bench : null;
    }

    private static ItemStack stack() {
        AssemblyBenchBlockEntity bench = bench();
        return carried == FROM_TABLE ? bench == null ? ItemStack.EMPTY : bench.piece()
                : carried == NOTHING ? ItemStack.EMPTY : Minecraft.getInstance().player.getInventory().getItem(carried);
    }

    static boolean wouldLay() {
        AssemblyBenchBlockEntity bench = bench();
        return bench != null && bench.piece().isEmpty()
                && AssemblyBenchBlockEntity.workable(Minecraft.getInstance().player.getMainHandItem());
    }

    static boolean carrying() {
        return carried != NOTHING;
    }

    public static boolean lifted(BlockPos bench) {
        return carried == FROM_TABLE && moved() && bench.equals(StationView.station());
    }

    public static boolean offering() {
        return carried >= 0 && !stack().isEmpty();
    }

    private static boolean moved() {
        return !pressing || Math.hypot(StationView.mouseX() - pressX, StationView.mouseY() - pressY) > CLICK;
    }

    static boolean press() {
        if (!shown()) {
            return false;
        }
        double mx = StationView.mouseX();
        double my = StationView.mouseY();
        if (carried != NOTHING) {
            drop(mx, my);
            return true;
        }
        AssemblyBenchBlockEntity bench = bench();
        if (over(mx, my)) {
            Cell cell = cellAt(mx, my);
            ItemStack stack = cell == null ? ItemStack.EMPTY : Minecraft.getInstance().player.getInventory().getItem(cell.slot());
            if (!stack.isEmpty()) {
                if (AssemblyBenchBlockEntity.workable(stack)) {
                    pick(cell.slot(), mx, my);
                } else {
                    tell("smithing.epos.bench_wont");
                }
            }
            return true;
        }
        if (bench != null && !bench.piece().isEmpty() && StationView.hoveredPlace >= 0) {
            pick(FROM_TABLE, mx, my);
            return true;
        }
        return false;
    }

    private static void pick(int from, double mx, double my) {
        carried = from;
        pressX = mx;
        pressY = my;
        pressing = true;
    }

    static void release() {
        if (!pressing) {
            return;
        }
        boolean moved = moved();
        pressing = false;
        if (moved) {
            drop(StationView.mouseX(), StationView.mouseY());
        } else if (carried == FROM_TABLE) {
            carried = NOTHING;
            StationBook.activate();
        }
    }

    private static void drop(double mx, double my) {
        int from = carried;
        ItemStack stack = stack();
        forget();
        AssemblyBenchBlockEntity bench = bench();
        if (bench == null || stack.isEmpty()) {
            return;
        }
        if (from == FROM_TABLE) {
            if (over(mx, my)) {
                Cell cell = cellAt(mx, my);
                send("take", cell == null ? NOTHING : cell.slot());
            }
        } else if (!over(mx, my) && StationView.hoveredPlace >= 0) {
            if (bench.piece().isEmpty()) {
                send("lay", from);
            } else {
                tell("smithing.epos.bench_busy");
            }
        }
    }

    private static void send(String action, int slot) {
        ClientPacketDistributor.sendToServer(new StationActionC2S(StationView.station(), action, Integer.toString(slot)));
    }

    private static void tell(String key) {
        Minecraft.getInstance().player.sendOverlayMessage(Component.translatable(key));
    }

    public static void render(GuiGraphicsExtractor graphics) {
        if (!shown()) {
            carried = NOTHING;
            chosen = NOTHING;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (carried != NOTHING && stack().isEmpty()) {
            forget();
        }
        double mx = StationView.mouseX();
        double my = StationView.mouseY();
        boolean bag = places() > 0;
        int left = left();
        int top = top();
        int right = left + COLUMNS * CELL + 2 * PAD;
        int bottom = top + height();
        if (bag) {
            PaperUi.sheet(graphics, "tray", left, top, right, bottom);
            PaperUi.heading(graphics, mc.font, Component.translatable("smithing.epos.tray").getString(), (left + right) / 2, top + 7, left + 10, right - 10);
            PaperUi.band(graphics, left + 2, right - 2, top + 20);
        }
        List<Cell> cells = cells();
        Cell pointed = carried == NOTHING ? cellAt(mx, my) : null;
        for (Cell cell : cells) {
            ItemStack stack = mc.player.getInventory().getItem(cell.slot());
            boolean fits = !stack.isEmpty() && AssemblyBenchBlockEntity.workable(stack);
            boolean inBag = cell.slot() >= TooHeavyTho.BAG_START && cell.slot() != Inventory.SLOT_OFFHAND;
            if (inBag) {
                graphics.outline(cell.x() + 1, cell.y() + 1, CELL - 2, CELL - 2, PaperUi.faded(0x50));
                if (!stack.isEmpty() && cell.slot() != carried) {
                    graphics.item(stack, cell.x() + 2, cell.y() + 2);
                    graphics.itemDecorations(mc.font, stack, cell.x() + 2, cell.y() + 2);
                }
            }
            if (fits) {
                graphics.outline(cell.x() + 1, cell.y() + 1, CELL - 2, CELL - 2, PaperUi.accent());
                PaperUi.diamond(graphics, cell.x() + CELL / 2, cell.y() + 1, PaperUi.accent());
                if (cell.equals(pointed) || cell.slot() == carried || cell.slot() == chosen && !ready().isEmpty()) {
                    graphics.fill(cell.x() + 2, cell.y() + 2, cell.x() + CELL - 2, cell.y() + CELL - 2, 0x50 << 24 | PaperUi.accent() & 0xFFFFFF);
                }
            }
        }
        ItemStack held = stack();
        if (bag) {
            ItemStack named = !held.isEmpty() ? held : pointed == null ? ItemStack.EMPTY : mc.player.getInventory().getItem(pointed.slot());
            Component foot = !named.isEmpty() ? named.getHoverName() : Component.translatable("smithing.epos.tray_hint");
            int y = bottom - FOOT + 7;
            for (var line : mc.font.split(foot, right - left - 12).stream().limit(2).toList()) {
                graphics.text(mc.font, line, (left + right) / 2 - mc.font.width(line) / 2, y, PaperUi.faded(0xD0), false);
                y += 9;
            }
        }
        if (!held.isEmpty() && (carried != FROM_TABLE || moved())) {
            graphics.nextStratum();
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) mx, (float) my);
            graphics.pose().scale(1.5F, 1.5F);
            graphics.item(held, -8, -8);
            graphics.pose().popMatrix();
        }
    }
}
