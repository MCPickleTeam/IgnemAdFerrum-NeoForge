package net.picklejar.ignemadferrum.client.smithing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.client.PaperUi;
import net.picklejar.ignemadferrum.network.StationActionC2S;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;
import net.picklejar.ignemadferrum.smithing.AnvilBlockEntity;
import net.picklejar.ignemadferrum.smithing.AnvilWork;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity;
import net.picklejar.ignemadferrum.smithing.Heat;
import net.picklejar.ignemadferrum.smithing.Carving;
import net.picklejar.ignemadferrum.smithing.MailWork;
import net.picklejar.ignemadferrum.smithing.Metals;
import net.picklejar.ignemadferrum.smithing.ModularTools;
import net.picklejar.ignemadferrum.smithing.ToolSlots;
import net.picklejar.ignemadferrum.smithing.Quality;
import net.picklejar.ignemadferrum.smithing.Smithing;
import net.picklejar.ignemadferrum.smithing.Stock;

/**
 * The station's book, lying at the left over the game while one works at a station, drawn in pictures as much as
 * words. On an anvil: the piece, what is welded in and what it becomes (as a picture: piece + plate → head), the state
 * of its heat, what is lacking (in red: the skill, more pieces, the plate to lay on), how far the work is and the grade
 * it has now; the forms it may take, each with its picture. On the assembly bench, as Tetra's workbench: the piece and
 * its slots (head, handle, guard, binding, wrap), each with the part in it; a slot opened shows the parts within reach
 * that fit it and why it is closed if it is; mail and carving show what each work needs, with what is at hand. The
 * mouse wheel marks a row, a left click at the bench takes it.
 */
public final class StationBook {
    private static final int LEFT = 8;
    private static final int TOP = 20;
    private static final int W = 196;
    private static final int GOOD = 0x3A6B2A;
    private static final int BAD = 0x8A2A20;
    private static final int WARM = 0x9A6A20;
    // the slot opened in the bench's book (client only), or null
    private static String openSlot;

    // a line of the book: pictures (items, and words between them: "+", "→") then text; if it can be clicked, what it
    // asks (action, value); its colour (0: the usual)
    private record Entry(List<Object> pictures, Component text, String action, String value, int indent, int colour) {
        static Entry line(Component text) {
            return new Entry(List.of(), text, null, null, 0, 0);
        }

        static Entry line(Component text, int colour) {
            return new Entry(List.of(), text, null, null, 0, colour);
        }

        static Entry picture(List<Object> pictures, Component text, int colour) {
            return new Entry(pictures, text, null, null, 0, colour);
        }

        boolean pictured() {
            return pictures.stream().anyMatch(p -> p instanceof ItemStack);
        }
    }

    // a row to click this frame: where it stands and what it asks
    private record Row(int y, String action, String value) {
    }

    private static final List<Row> ROWS = new ArrayList<>();
    // the row marked (by the mouse wheel)
    private static int selected;
    // the anvil the mark was last put on the picked form at (it is put there once, on coming to it)
    private static BlockPos snapped;
    private static Component footer;

    private StationBook() {
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        ROWS.clear();
        if (!StationView.working() || mc.player == null || mc.options.hideGui || mc.screen instanceof BenchCraftingScreen) {
            return;
        }
        var font = mc.font;
        List<Entry> entries = new ArrayList<>();
        footer = Component.translatable("smithing.iaf.station_keys");
        String title = StationView.isAnvil() ? anvil(entries) : bench(entries);
        // the mark: coming to an anvil it stands on the form picked for the piece (once it is known); then the wheel
        // moves it freely
        long rowCount = entries.stream().filter(entry -> entry.action() != null).count();
        if (StationView.isAnvil() && !StationView.station().equals(snapped)) {
            int i = 0;
            for (Entry entry : entries) {
                if (entry.action() != null) {
                    if (entry.text().getString().startsWith("◆")) {
                        selected = i;
                        snapped = StationView.station();
                    }
                    i++;
                }
            }
        }
        selected = rowCount == 0 ? 0 : (int) Math.min(selected, rowCount - 1);
        // a long list does not run off the screen: the rows to click are shown in a window round the mark, the rest
        // stand as "⋮" (the wheel brings them in)
        int room = mc.getWindow().getGuiScaledHeight() - TOP - 8 - 42;
        int fixed = 0;
        List<Integer> actionHeights = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.action() != null) {
                actionHeights.add(height(font, entry));
            } else {
                fixed += height(font, entry);
            }
        }
        int from = 0;
        int to = actionHeights.size() - 1;
        int used = actionHeights.stream().mapToInt(Integer::intValue).sum();
        if (fixed + used > room && !actionHeights.isEmpty()) {
            from = selected;
            to = selected;
            used = actionHeights.get(selected) + 20;  // the two "⋮"
            while (true) {
                boolean grew = false;
                if (to + 1 < actionHeights.size() && fixed + used + actionHeights.get(to + 1) <= room) {
                    used += actionHeights.get(++to);
                    grew = true;
                }
                if (from > 0 && fixed + used + actionHeights.get(from - 1) <= room) {
                    used += actionHeights.get(--from);
                    grew = true;
                }
                if (!grew) {
                    break;
                }
            }
        }
        boolean windowed = from > 0 || to < actionHeights.size() - 1;
        int height = 26 + 16 + fixed + used;
        PaperUi.sheet(graphics, "info", LEFT, TOP, LEFT + W, TOP + height);
        PaperUi.heading(graphics, font, Component.translatable(title).getString(), LEFT + W / 2, TOP + 8, 14, W - 6);
        int y = TOP + 26;
        int index = -1;
        boolean dotted = false;
        for (Entry entry : entries) {
            int x = LEFT + 8 + entry.indent();
            int h = height(font, entry);
            if (entry.action() != null) {
                index++;
                if (index < from || index > to) {
                    ROWS.add(new Row(-1, entry.action(), entry.value()));
                    if (!dotted) {
                        graphics.text(font, Component.literal("⋮"), LEFT + W / 2, y, PaperUi.faded(0x90), false);
                        y += 10;
                        dotted = true;
                    }
                    continue;
                }
                dotted = false;
            }
            boolean marked = entry.action() != null && index == selected;
            if (marked) {
                graphics.fill(LEFT + 4, y - 2, LEFT + W - 4, y + h - 1, 0x30A0703A);
                graphics.text(font, Component.literal("›"), LEFT + 3, y + (h - 9) / 2 - 1, PaperUi.accent(), false);
            }
            if (entry.action() != null) {
                ROWS.add(new Row(y, entry.action(), entry.value()));
            }
            int colour = marked ? PaperUi.accent() : entry.colour() != 0 ? entry.colour() | 0xFF000000
                    : entry.action() != null ? PaperUi.ink() : PaperUi.faded(0xC0);
            if (entry.pictured()) {
                // the pictures, then the text beside them
                for (Object picture : entry.pictures()) {
                    if (picture instanceof ItemStack stack) {
                        if (!stack.isEmpty()) {
                            graphics.item(stack, x, y);
                            graphics.itemDecorations(font, stack, x, y);
                        }
                        x += 18;
                    } else {
                        String word = picture.toString();
                        graphics.text(font, Component.literal(word), x, y + 4, PaperUi.faded(0xC0), false);
                        x += font.width(word) + 3;
                    }
                }
                int width = LEFT + W - 6 - x;
                var split = font.split(entry.text(), width);
                if (split.size() == 2) {
                    graphics.text(font, split.get(0), x + 1, y, colour, false);
                    graphics.text(font, split.get(1), x + 1, y + 9, colour, false);
                } else {
                    graphics.text(font, fit(font, entry.text(), width), x + 1, y + 4, colour, false);
                }
                y += h;
            } else if (entry.action() != null) {
                graphics.text(font, fit(font, entry.text(), LEFT + W - 6 - x), x, y, colour, false);
                y += h;
            } else {
                for (var text : font.split(entry.text(), W - 16 - entry.indent())) {
                    graphics.text(font, text, x, y, colour, false);
                    y += 10;
                }
            }
        }
        graphics.text(font, footer, LEFT + 8, TOP + height - 14, PaperUi.faded(0x90), false);
    }

    // a line cut to the width it has, with "…" if it is longer (its colours kept while it fits)
    private static Component fit(Font font, Component text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        String s = text.getString();
        while (s.length() > 1 && font.width(s + "…") > width) {
            s = s.substring(0, s.length() - 1);
        }
        return Component.literal(s + "…");
    }

    private static int height(Font font, Entry entry) {
        if (entry.pictured()) {
            return 19;
        }
        return entry.action() != null ? 11 : 10 * Math.max(1, font.split(entry.text(), W - 16 - entry.indent()).size());
    }

    private static ItemStack item(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), count);
    }

    private static String anvil(List<Entry> entries) {
        var player = Minecraft.getInstance().player;
        var level = player.level();
        if (!(level.getBlockEntity(StationView.station()) instanceof AnvilBlockEntity anvil) || anvil.piece().isEmpty()) {
            entries.add(Entry.line(Component.translatable("smithing.iaf.anvil_empty")));
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(Component.translatable("smithing.iaf.anvil_hint")));
            return "smithing.iaf.anvil_book";
        }
        ItemStack piece = anvil.piece();
        AnvilWork.Work picked = AnvilWork.of(piece);
        // the recipe as a picture: the piece (as many as it takes) + what is welded in → what it becomes
        List<Object> recipe = new ArrayList<>();
        if (picked != null) {
            recipe.add(piece.copyWithCount(picked.inputCount()));
            if (picked.with() != null) {
                recipe.add("+");
                recipe.add(item(picked.with(), picked.withCount()));
            }
            recipe.add("→");
            recipe.add(picked.make());
            entries.add(Entry.picture(recipe, Component.empty(), 0));
            entries.add(Entry.line(label(picked), PaperUi.ink()));
        } else {
            entries.add(Entry.picture(List.of(piece), piece.getHoverName(), 0));
            entries.add(Entry.line(Component.translatable("smithing.iaf.book_no_work"), BAD));
        }
        if (picked != null) {
            int smithLevel = Skills.level(player, Skill.SMITHING);
            // what is lacking, in red, and the heat, by its colour
            if (piece.getCount() < picked.inputCount()) {
                entries.add(Entry.picture(List.of(piece.copyWithCount(picked.inputCount() - piece.getCount())),
                        Component.translatable("smithing.iaf.book_need_more"), BAD));
            }
            if (picked.with() != null) {
                int laid = anvil.extra().getCount();
                boolean enough = laid >= picked.withCount();
                entries.add(Entry.picture(List.of(item(picked.with(), picked.withCount())),
                        Component.translatable(enough ? "smithing.iaf.book_with_laid" : "smithing.iaf.book_lay_with", laid, picked.withCount()),
                        enough ? GOOD : WARM));
            }
            Metals.Metal metal = Metals.of(piece);
            if (!picked.cold() && metal != null) {
                float t = Heat.of(piece, Smithing.clientNow);
                String heat;
                int colour;
                if (t > metal.burns()) {
                    heat = "burning";
                    colour = BAD;
                } else if (t >= metal.workMin()) {
                    heat = "hot";
                    colour = GOOD;
                } else if (t >= metal.workMin() * 0.55F) {
                    heat = "cooling";
                    colour = WARM;
                } else {
                    heat = "cold";
                    colour = BAD;
                }
                entries.add(Entry.line(Component.translatable("smithing.iaf.book_heat_" + heat, Math.round(t)), colour));
            }
            float skill = (smithLevel - 1) / 19.0F;
            float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) / (picked.strikes() * (1.5F - 0.6F * skill));
            entries.add(Entry.line(Component.translatable("smithing.iaf.book_progress", Math.min(99, Math.round(progress * 100)),
                    Quality.name(Quality.of(piece)))));
        }
        List<AnvilWork.Work> works = AnvilWork.all(piece);
        if (works.size() > 1 || works.stream().anyMatch(w -> w.form().equals("reforge"))) {
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(Component.translatable("smithing.iaf.anvil_forms")));
            for (AnvilWork.Work work : works) {
                List<Object> pictures = new ArrayList<>();
                pictures.add(work.make());
                if (work.with() != null) {
                    pictures.add("+");
                    pictures.add(item(work.with(), work.withCount()));
                }
                entries.add(new Entry(pictures, Component.literal(work.equals(picked) ? "◆ " : "◇ ").append(label(work)),
                        "form", work.form(), 4, 0));
            }
        }
        if (works.size() <= 4) {
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(Component.translatable("smithing.iaf.anvil_hint")));  // a long list of forms leaves no room for it
        }
        return "smithing.iaf.anvil_book";
    }

    // what a work is called in the book: its result, or for re-forging the piece re-forged (it stays itself, made better)
    private static Component label(AnvilWork.Work work) {
        return work.form().equals("reforge") ? Component.translatable("smithing.iaf.reforge_form", work.make().getHoverName())
                : work.make().getHoverName().copy();
    }

    private static Component statsLine(ModularTools.Stats stats) {
        return Component.translatable("smithing.iaf.tool_stats", stats.durability(), String.format("%.1f", stats.speed()),
                String.format("%.1f", stats.damage()));
    }

    private static Component moduleName(String key) {
        return key == null ? Component.literal("—") : ModularTools.name(key);
    }

    private static ItemStack moduleItem(String key) {
        ModularTools.Module module = key == null ? null : ModularTools.module(key);
        return module == null ? ItemStack.EMPTY : item(module.item(), 1);
    }

    private static String bench(List<Entry> entries) {
        var player = Minecraft.getInstance().player;
        if (!(player.level().getBlockEntity(StationView.station()) instanceof AssemblyBenchBlockEntity bench) || bench.piece().isEmpty()) {
            openSlot = null;
            carvings(entries);
            footer = Component.translatable("smithing.iaf.bench_keys", net.picklejar.ignemadferrum.client.KeyNames.of(StationView.MODE_KEY));
            return "smithing.iaf.bench_book";
        }
        if (MailWork.workable(bench.piece())) {
            mail(entries, bench, player);
            return "smithing.iaf.bench_book";
        }
        ItemStack tool = ModularTools.asTool(bench.piece());
        entries.add(Entry.picture(List.of(bench.piece().copyWithCount(1)), bench.piece().getHoverName(), PaperUi.ink()));
        ModularTools.Stats now = ModularTools.stats(tool);
        boolean hasHead = ModularTools.in(tool, "head") != null;
        entries.add(Entry.line(now != null ? statsLine(now)
                : Component.translatable(hasHead ? "smithing.iaf.tool_part" : "smithing.iaf.tool_unfinished")));
        // the slots, each with the part in it, to open; under the open one what may go into it (or come off it)
        for (ToolSlots.Slot rules : ToolSlots.all()) {
            String slot = rules.id();
            String there = ModularTools.in(tool, slot);
            boolean open = slot.equals(openSlot);
            boolean usable = ModularTools.open(tool, slot);
            var text = Component.literal(open ? "▾ " : "▸ ").append(Component.translatable(rules.lang("slot"))).append(": ")
                    .append(moduleName(there));
            int quality = ModularTools.partQuality(tool, slot);
            if (there != null && quality >= 0 && rules.weight() > 0) {
                text.append(" · ").append(Quality.name(quality));
            }
            List<Object> pictures = new ArrayList<>();
            pictures.add(moduleItem(there));
            entries.add(new Entry(pictures, text, "open", slot, 0, usable || there != null ? 0 : 0x9A8A70));
            if (!open) {
                continue;
            }
            if (!usable && there == null) {
                entries.add(new Entry(List.of(), Component.translatable(ModularTools.closedWhy(slot)), null, null, 8, BAD));
                continue;
            }
            Map<String, ItemStack> fitting = new LinkedHashMap<>();
            // what fits, from all the smith can reach: their things, the bench's shelf, the crates near it
            for (ItemStack stack : Stock.of(player, bench).kinds(s -> ModularTools.fits(tool, slot, s))) {
                fitting.putIfAbsent(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack);
            }
            for (var option : fitting.entrySet()) {
                boolean planned = slot.equals(bench.plannedSlot()) && option.getKey().equals(bench.plannedPart());
                var label = Component.literal(planned ? "◆ " : "+ ").append(option.getValue().getHoverName());
                if (option.getValue().has(Smithing.QUALITY.get())) {
                    label.append(" · ").append(Quality.name(Quality.of(option.getValue())));
                }
                entries.add(new Entry(List.of(option.getValue().copyWithCount(1)), label, "pick", slot + "|" + option.getKey(), 8, 0));
            }
            if (there != null) {
                boolean planned = slot.equals(bench.plannedSlot()) && bench.plannedPart().isEmpty();
                entries.add(new Entry(List.of(), Component.literal(planned ? "◆ " : "− ").append(Component.translatable("smithing.iaf.take_off")),
                        "pick", slot + "|", 8, 0));
            }
            if (fitting.isEmpty() && there == null) {
                entries.add(new Entry(List.of(), Component.translatable(rules.lang("slot_nothing")), null, null, 8, WARM));
            }
        }
        // the work picked: what it will make of the tool, and how to do it
        String kind = bench.planned();
        if (kind != null) {
            entries.add(Entry.line(Component.empty()));
            ItemStack after;
            if (kind.equals("remove")) {
                after = ModularTools.remove(tool, bench.plannedSlot(), part -> { });
            } else {
                ItemStack part = item(bench.plannedPart(), 1);
                after = ModularTools.install(tool, bench.plannedSlot(), part, old -> { });
            }
            entries.add(Entry.line(Component.literal("▶ ").append(Component.translatable(
                    ToolSlots.of(kind) != null ? ToolSlots.of(kind).lang("work") : "smithing.iaf.work_" + kind,
                    Component.translatable(ToolSlots.of(bench.plannedSlot()).lang("slot")))), PaperUi.accent() & 0xFFFFFF));
            ModularTools.Stats then = ModularTools.stats(after);
            entries.add(Entry.picture(List.of(after), then != null ? Component.translatable("smithing.iaf.will_be").append(statsLine(then))
                    : Component.translatable("smithing.iaf.tool_unfinished"), 0));
            boolean can = bench.canWork(player);
            entries.add(Entry.line(Component.translatable(can ? "smithing.iaf.bench_work" : "smithing.iaf.bench_no_part"), can ? GOOD : BAD));
        } else {
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(Component.translatable("smithing.iaf.bench_how")));
        }
        return "smithing.iaf.bench_book";
    }

    private static void carvings(List<Entry> entries) {
        Map<String, List<Object>> rows = new LinkedHashMap<>();
        for (Carving.Carve carve : Carving.all()) {
            List<Object> row = rows.computeIfAbsent(carve.from(), from -> new ArrayList<>(List.of(new MailWork.Need(from, 1).icon(), "→")));
            if (row.size() < 10) {
                row.add(carve.result());
            }
        }
        if (rows.isEmpty()) {
            return;
        }
        rows.values().stream().limit(6).forEach(row -> entries.add(Entry.picture(row, Component.empty(), 0)));
    }

    // mail, carving and the like on the bench: what it is, then each work it offers with its picture and needs
    private static void mail(List<Entry> entries, AssemblyBenchBlockEntity bench, Player player) {
        ItemStack piece = bench.piece();
        entries.add(Entry.picture(List.of(piece.copyWithCount(1)), piece.getHoverName(), PaperUi.ink()));
        MailWork.describe(piece, text -> entries.add(Entry.line(text)));
        entries.add(Entry.line(Component.empty()));
        var options = MailWork.options(piece);
        if (options.stream().anyMatch(option -> !option.result().isEmpty())) {
            entries.add(Entry.line(Component.translatable("smithing.iaf.carve")));
        }
        Stock stock = Stock.of(player, bench);
        for (var option : options) {
            boolean planned = bench.plannedSlot().equals("work") && bench.plannedPart().equals(option.id());
            ItemStack made = option.result();
            if (!made.isEmpty()) {
                int more = option.needs().stream().mapToInt(MailWork.Need::count).sum();
                boolean can = option.needs().stream().allMatch(need -> MailWork.has(stock, need) >= need.count());
                entries.add(new Entry(List.of(piece.copyWithCount(1 + more), "→", made),
                        Component.literal(planned ? "◆ " : "◇ ").append(option.label()), "pick", "work|" + option.id(), 0, can ? 0 : BAD));
                continue;
            }
            entries.add(new Entry(List.of(), Component.literal(planned ? "◆ " : "◇ ").append(option.label()), "pick", "work|" + option.id(), 0, 0));
            for (var need : option.needs()) {
                int has = MailWork.has(stock, need);
                entries.add(new Entry(List.of(need.icon()), need.name().copy().append(Component.literal("  " + has + "/" + need.count())),
                        null, null, 10, has >= need.count() ? GOOD : BAD));
            }
        }
        if (options.isEmpty()) {
            entries.add(Entry.line(Component.translatable("smithing.iaf.mail_nothing")));
        }
        entries.add(Entry.line(Component.empty()));
        boolean can = bench.planned() != null && bench.canWork(player);
        entries.add(Entry.line(Component.translatable(bench.planned() == null ? "smithing.iaf.bench_how_mail"
                : can ? "smithing.iaf.bench_work" : "smithing.iaf.bench_no_part"), bench.planned() == null ? 0 : can ? GOOD : BAD));
    }

    // the wheel turned: the mark goes to the next row or the one before. On an anvil the form marked is taken at once
    // (the left click there is the hammer's); on the bench a left click takes it (activate())
    public static void scroll(int by) {
        if (ROWS.isEmpty()) {
            return;
        }
        selected = Math.floorMod(selected + by, ROWS.size());
    }

    // away from the station: the mark is put on the picked form again on coming back
    public static void forget() {
        snapped = null;
    }

    // the row marked is done: a slot opened or closed here, anything else asked of the station
    public static void activate() {
        if (selected < 0 || selected >= ROWS.size()) {
            return;
        }
        Row row = ROWS.get(selected);
        if (row.action().equals("open")) {
            openSlot = row.value().equals(openSlot) ? null : row.value();
        } else {
            ClientPacketDistributor.sendToServer(new StationActionC2S(StationView.station(), row.action(), row.value()));
        }
    }
}
