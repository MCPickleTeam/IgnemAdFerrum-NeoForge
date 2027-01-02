package net.picklejar.epos.client.smithing;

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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.client.PaperUi;
import net.picklejar.epos.network.StationActionC2S;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;
import net.picklejar.epos.smithing.Amounts;
import net.picklejar.epos.smithing.AnvilBlockEntity;
import net.picklejar.epos.smithing.AnvilWork;
import net.picklejar.epos.smithing.AssemblyBenchBlockEntity;
import net.picklejar.epos.smithing.Hammers;
import net.picklejar.epos.smithing.Heat;
import net.picklejar.epos.smithing.ArmorRecipes;
import net.picklejar.epos.smithing.ArmorSlots;
import net.picklejar.epos.smithing.MailWork;
import net.picklejar.epos.smithing.Upgrades;
import net.picklejar.epos.smithing.Metals;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.ToolSlots;
import net.picklejar.epos.smithing.Quality;
import net.picklejar.epos.smithing.Forging;
import net.picklejar.epos.smithing.Smithing;
import net.picklejar.epos.smithing.Shaping;
import net.picklejar.epos.smithing.Stock;
import net.picklejar.epos.smithing.Strikes;

public final class StationBook {
    private static final int LEFT = 8;
    private static final int TOP = 20;
    private static final int W = 260;
    private static final float SCALE = 0.75F;
    private static final float SMALL = 0.8F;
    private static final int GOOD = 0x3A6B2A;
    private static final int BAD = 0x8A2A20;
    private static final int WARM = 0x9A6A20;
    private static String openSlot;

    private record Bar(String value, float now, float[] range, List<float[]> bands) {
    }

    private record Shape(java.util.Map<String, Float> values, java.util.Map<String, Float> target) {
    }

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

        Object drawn() {
            return pictures.size() == 1 && (pictures.get(0) instanceof Bar || pictures.get(0) instanceof Shape) ? pictures.get(0) : null;
        }
    }

    private record Row(int y, int h, String action, String value) {
    }

    private static final List<Row> ROWS = new ArrayList<>();
    private static int selected;
    private static BlockPos snapped;
    private static boolean pointing;
    private static int bottom;
    private static int first;
    private static Component footer;

    private StationBook() {
    }

    public static void render(GuiGraphicsExtractor graphics) {
        graphics.pose().pushMatrix();
        graphics.pose().scale(SCALE, SCALE);
        draw(graphics);
        graphics.pose().popMatrix();
    }

    public static boolean message(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, Component text, int y, int colour) {
        if (bottom <= 0) {
            return false;
        }
        int edge = (int) ((LEFT + W) * SCALE) + 6;
        int room = graphics.guiWidth() - edge - 6;
        var lines = font.split(text, Math.max(60, room));
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), edge + (room - font.width(lines.get(i))) / 2 - graphics.guiWidth() / 2,
                    y - (lines.size() - 1 - i) * (font.lineHeight + 1), colour, true);
        }
        return true;
    }

    static boolean over(double mx, double my) {
        return bottom > 0 && mx >= LEFT * SCALE && my >= TOP * SCALE && mx < (LEFT + W) * SCALE && my < bottom * SCALE;
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        bottom = 0;
        ROWS.clear();
        if (!StationView.working() || mc.player == null || mc.options.hideGui || mc.screen instanceof BenchCraftingScreen) {
            return;
        }
        var font = mc.font;
        List<Entry> entries = new ArrayList<>();
        footer = Component.translatable(StationView.isAnvil() ? "smithing.epos.anvil_keys" : "smithing.epos.station_keys");
        String title = StationView.isAnvil() ? anvil(entries) : bench(entries);
        if (title == null) {
            return;
        }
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
        int room = (int) (mc.getWindow().getGuiScaledHeight() / SCALE) - TOP - 8 - 42 - 24;
        int fixed = 0;
        List<Integer> actionHeights = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.action() != null) {
                actionHeights.add(height(font, entry));
            } else {
                fixed += shown(font, entry);
            }
        }
        int from = 0;
        int to = actionHeights.size() - 1;
        int used = actionHeights.stream().mapToInt(Integer::intValue).sum();
        if (fixed + used > room && !actionHeights.isEmpty()) {
            from = Math.min(first, selected);
            int seen = selected;
            used = actionHeights.get(selected) + 20;
            while (seen > from && fixed + used + actionHeights.get(seen - 1) <= room) {
                used += actionHeights.get(--seen);
            }
            from = seen;
            to = selected;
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
        first = from;
        boolean windowed = from > 0 || to < actionHeights.size() - 1;
        int height = 26 + 16 + fixed + used + 24;
        bottom = TOP + height;
        PaperUi.sheet(graphics, "info", LEFT, TOP, LEFT + W, TOP + height);
        PaperUi.band(graphics, LEFT + 2, LEFT + W - 2, TOP + 22);
        PaperUi.heading(graphics, font, Component.translatable(title).getString(), LEFT + W / 2, TOP + 8, 14, W - 6);
        int y = TOP + 38;
        double pointer = over(StationView.mouseX(), StationView.mouseY()) ? StationView.mouseY() / SCALE + 1 : -1;
        int listTop = Integer.MAX_VALUE;
        int listBottom = 0;
        int index = -1;
        boolean dotted = false;
        for (Entry entry : entries) {
            int x = LEFT + 8 + entry.indent();
            int h = height(font, entry);
            if (entry.action() != null) {
                index++;
                if (index < from || index > to) {
                    ROWS.add(new Row(-1, 0, entry.action(), entry.value()));
                    if (!dotted) {
                        boolean above = index < from;
                        int hidden = above ? from : actionHeights.size() - 1 - to;
                        more(graphics, font, above, hidden, y);
                        y += 11;
                        dotted = true;
                    }
                    continue;
                }
                dotted = false;
            }
            if (entry.action() != null) {
                listTop = Math.min(listTop, y);
                listBottom = Math.max(listBottom, y + h);
            }
            boolean marked = entry.action() != null && index == selected;
            if (entry.action() == null) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(x, y);
                graphics.pose().scale(SMALL, SMALL);
                graphics.pose().translate(-x, -y);
            }
            if (!marked && entry.action() != null && y <= pointer && pointer < y + h) {
                graphics.fill(LEFT + 4, y - 2, LEFT + W - 4, y + h - 1, 0x18A0703A);
            }
            if (marked) {
                graphics.fill(LEFT + 4, y - 2, LEFT + W - 4, y + h - 1, 0x30A0703A);
                graphics.text(font, Component.literal("›"), LEFT + 3, y + (h - 9) / 2 - 1, PaperUi.accent(), false);
            }
            if (entry.action() != null) {
                ROWS.add(new Row(y, h, entry.action(), entry.value()));
            }
            int colour = marked ? PaperUi.accent() : entry.colour() != 0 ? entry.colour() | 0xFF000000
                    : entry.action() != null ? PaperUi.ink() : PaperUi.faded(0xC0);
            if (entry.drawn() instanceof Bar bar) {
                drawBar(graphics, font, bar, x, y);
                y += done(graphics, font, entry, h);
                continue;
            }
            if (entry.drawn() instanceof Shape shape) {
                drawShape(graphics, font, shape, x, y);
                y += done(graphics, font, entry, h);
                continue;
            }
            if (entry.pictured()) {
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
                y += done(graphics, font, entry, h);
            } else if (entry.action() != null) {
                graphics.text(font, fit(font, entry.text(), LEFT + W - 6 - x), x, y, colour, false);
                y += h;
            } else {
                int line = y;
                for (var text : font.split(entry.text(), W - 16 - entry.indent())) {
                    graphics.text(font, text, x, line, colour, false);
                    line += 10;
                }
                y += done(graphics, font, entry, h);
            }
        }
        if (windowed && listBottom > listTop) {
            int track = listBottom - listTop;
            int shown = to - from + 1;
            int size = actionHeights.size();
            int thumb = Math.max(6, track * shown / size);
            int at = listTop + (track - thumb) * from / Math.max(1, size - shown);
            graphics.fill(LEFT + W - 4, listTop, LEFT + W - 3, listBottom, PaperUi.faded(0x30));
            graphics.fill(LEFT + W - 5, at, LEFT + W - 2, at + thumb, PaperUi.accent());
        }
        PaperUi.band(graphics, LEFT + 2, LEFT + W - 2, TOP + height - 27);
        graphics.text(font, fit(font, footer, W - 16), LEFT + 8, TOP + height - 14, PaperUi.ink(), false);
    }

    private static void drawBar(GuiGraphicsExtractor graphics, Font font, Bar bar, int x, int y) {
        graphics.text(font, Component.translatable("smithing.epos.value." + bar.value()), x, y + 1, PaperUi.ink(), false);
        int left = x + 62;
        int width = 120;
        graphics.fill(left, y + 3, left + width, y + 7, 0x40503020);
        if (bar.range() != null) {
            int from = left + Math.round(width * bar.range()[0] / 100);
            int to = left + Math.round(width * bar.range()[1] / 100);
            boolean inside = bar.now() >= bar.range()[0] && bar.now() <= bar.range()[1];
            graphics.fill(from, y + 2, Math.max(from + 1, to), y + 8, inside ? 0x803A6B2A : 0x709A6A20);
            int level = 0;
            for (float[] band : bar.bands()) {
                level++;
                int a = left + Math.round(width * band[0] / 100);
                int b = left + Math.round(width * band[1] / 100);
                graphics.fill(a, y + 2 + level, Math.max(a + 1, b), y + 8 - level, 0xC0000000 | Quality.gradeColour(Quality.grade(Forging.bandFrom(level))));
            }
        }
        int at = left + Math.round(width * Math.clamp(bar.now(), 0, 100) / 100);
        graphics.fill(at - 1, y, at + 1, y + 10, 0xFF2A1A10);
        graphics.text(font, Component.literal(String.valueOf(Math.round(bar.now()))), left + width + 5, y + 1, PaperUi.ink(), false);
    }

    private static Component likely(net.minecraft.world.entity.player.Player player, ItemStack piece, String form,
            java.util.Map<String, Float> shape, java.util.Map<String, float[]> target) {
        float center = Forging.expected(player, piece, form, shape, target);
        float spread = Forging.spread(Forging.skill(player));
        int top = Quality.from("legendary") - 1;
        int low = Quality.grade(Math.clamp(Math.round(center - spread), 0, top));
        int mid = Quality.grade(Math.clamp(Math.round(center), 0, top));
        int high = Quality.grade(Math.clamp(Math.round(center + spread), 0, top));
        var line = Component.empty();
        for (int grade = low; grade <= high; grade++) {
            if (grade > low) {
                line.append(Component.literal(" · ").withColor(PaperUi.faded(0x80) & 0xFFFFFF));
            }
            var name = Quality.gradeName(grade);
            line.append(grade == mid ? name.copy().withStyle(net.minecraft.ChatFormatting.BOLD).withColor(Quality.gradeColour(grade))
                    : name.copy().withColor(PaperUi.faded(0x80) & 0xFFFFFF));
        }
        return Component.translatable("smithing.epos.book_quality", line);
    }

    private static void drawShape(GuiGraphicsExtractor graphics, Font font, Shape shape, int x, int y) {
        ShapeDrawing.draw(graphics, font, shape.values(), shape.target(), x, y, false);
    }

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

    private static int shown(Font font, Entry entry) {
        return entry.action() != null ? height(font, entry) : (int) Math.ceil(height(font, entry) * SMALL);
    }

    private static int done(GuiGraphicsExtractor graphics, Font font, Entry entry, int h) {
        if (entry.action() != null) {
            return h;
        }
        graphics.pose().popMatrix();
        return shown(font, entry);
    }

    private static void more(GuiGraphicsExtractor graphics, Font font, boolean above, int hidden, int y) {
        graphics.fill(LEFT + 6, y - 1, LEFT + W - 6, y + 9, (0x30 << 24) | (PaperUi.accent() & 0xFFFFFF));
        var text = Component.translatable(above ? "smithing.epos.more_above" : "smithing.epos.more_below", hidden);
        graphics.text(font, text, LEFT + W / 2 - font.width(text) / 2, y, PaperUi.accent(), false);
    }

    private static int height(Font font, Entry entry) {
        if (entry.drawn() instanceof Bar) {
            return 11;
        }
        if (entry.drawn() instanceof Shape) {
            return 40;
        }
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
            entries.add(Entry.line(Component.translatable("smithing.epos.anvil_empty")));
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(Component.translatable("smithing.epos.anvil_hint")));
            return "smithing.epos.anvil_book";
        }
        ItemStack piece = anvil.piece();
        AnvilWork.Work picked = AnvilWork.of(piece, player);
        if (Shaping.shapes(piece) && Metals.of(piece) != null) {
            return shaping(entries, anvil, piece, picked);
        }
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
            entries.add(Entry.line(Component.translatable("smithing.epos.book_no_work"), BAD));
        }
        if (picked != null) {
            int smithLevel = Skills.level(player, Skill.SMITHING);
            if (piece.getCount() < picked.inputCount()) {
                entries.add(Entry.picture(List.of(piece.copyWithCount(picked.inputCount() - piece.getCount())),
                        Component.translatable("smithing.epos.book_need_more"), BAD));
            }
            if (picked.with() != null) {
                int laid = anvil.extra().getCount();
                boolean enough = laid >= picked.withCount();
                entries.add(Entry.picture(List.of(item(picked.with(), picked.withCount())),
                        Component.translatable(enough ? "smithing.epos.book_with_laid" : "smithing.epos.book_lay_with", laid, picked.withCount()),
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
                entries.add(Entry.line(Component.translatable("smithing.epos.book_heat_" + heat, Math.round(t)), colour));
            }
            float skill = (smithLevel - 1) / 19.0F;
            float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) / (picked.strikes() * (1.5F - 0.6F * skill));
            entries.add(Entry.line(picked.refine() != null
                    ? Component.translatable("smithing.epos.book_refine", Math.min(99, Math.round(progress * 100)),
                            Component.translatable("smithing.epos.purity_" + switch (Forging.refined(picked.refine(), Forging.purity(piece), Forging.craft(piece))) {
                                case -1 -> "dirty";
                                case 1 -> "clean";
                                default -> "standard";
                            }))
                    : Component.translatable("smithing.epos.book_progress", Math.min(99, Math.round(progress * 100)),
                            Quality.name(Quality.of(piece)))));
        }
        List<AnvilWork.Work> works = AnvilWork.all(piece, player);
        if (works.size() > 1 || works.stream().anyMatch(w -> w.form().equals("reforge"))) {
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(Component.translatable("smithing.epos.anvil_forms")));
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
            entries.add(Entry.line(Component.translatable("smithing.epos.anvil_hint")));
        }
        return "smithing.epos.anvil_book";
    }

    private static String shaping(List<Entry> entries, AnvilBlockEntity anvil, ItemStack piece, AnvilWork.Work picked) {
        var player = Minecraft.getInstance().player;
        Metals.Metal metal = Metals.of(piece);
        java.util.Map<String, Float> shape = Shaping.shape(piece);
        java.util.Map<String, float[]> target = picked == null || !picked.form().equals(piece.get(Smithing.FORM.get())) ? null : Shaping.target(picked.form());
        entries.add(Entry.picture(List.of(piece), piece.getHoverName(), 0));
        float t = Heat.of(piece, Smithing.clientNow);
        String heat = t > metal.burns() ? "burning" : t >= metal.workMin() ? "hot" : t >= metal.workMin() * 0.55F ? "cooling" : "cold";
        entries.add(Entry.line(Component.translatable("smithing.epos.book_heat_" + heat, Math.round(t)),
                heat.equals("hot") ? GOOD : heat.equals("cooling") ? WARM : BAD));
        int metalThere = Amounts.total(piece);
        int metalAsked = target == null ? 0 : Amounts.base(picked.make());
        entries.add(metalAsked == 0 ? Entry.line(Component.translatable("smithing.epos.metal", metalThere))
                : Entry.line(Component.translatable("smithing.epos.metal_of", metalThere, metalAsked), Amounts.units(picked, metalThere) > 0 ? GOOD : WARM));
        if (!anvil.extra().isEmpty()) {
            ItemStack laid = anvil.extra();
            float need = Strikes.weldHeat(metal, laid);
            boolean ready = t >= need && (!Strikes.big(laid) || Heat.of(laid, Smithing.clientNow) >= need);
            entries.add(Entry.picture(List.of(laid), Component.translatable("smithing.epos.weld_laid", Amounts.total(laid)), 0));
            entries.add(Entry.line(Component.translatable(Strikes.big(laid) ? "smithing.epos.weld_big" : "smithing.epos.weld_small", Math.round(need)),
                    ready ? GOOD : BAD));
        }
        boolean wrongPart = picked != null && target != null && Shaping.horn(picked.form()) != anvil.horn();
        entries.add(Entry.line(Component.translatable(anvil.horn() ? "smithing.epos.on_horn" : "smithing.epos.on_flat"), wrongPart ? WARM : 0));
        entries.add(Entry.picture(List.of(new Shape(shape, target == null ? null : ShapeDrawing.middle(target))), Component.empty(), 0));
        if (target != null) {
            entries.add(Entry.line(Component.translatable("smithing.epos.shape_aim", label(picked)), PaperUi.ink()));
            boolean done = Shaping.fits(shape, target) && metalAsked > 0 && Amounts.units(picked, metalThere) > 0 && !wrongPart;
            entries.add(Entry.line(Component.translatable(done ? "smithing.epos.shape_done" : "smithing.epos.shape_follow"), done ? GOOD : PaperUi.ink()));
        } else if (picked != null && picked.form().equals(piece.get(Smithing.FORM.get()))) {
            float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
            float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) / (picked.strikes() * (1.5F - 0.6F * skill));
            entries.add(Entry.line(Component.translatable("smithing.epos.shape_aim", label(picked)), PaperUi.ink()));
            entries.add(Entry.line(Component.translatable("smithing.epos.book_progress", Math.min(99, Math.round(progress * 100)),
                    Quality.name(Quality.of(piece)))));
        }
        for (String value : Shaping.VALUES) {
            float[] range = target == null ? null : target.get(value);
            List<float[]> bands = new ArrayList<>();
            if (range != null) {
                for (int level = 1; level <= Forging.known(player, picked.form(), value); level++) {
                    bands.add(Forging.band(picked.form(), value, range, level));
                }
            }
            entries.add(Entry.picture(List.of(new Bar(value, shape.getOrDefault(value, 0F), range, bands)), Component.empty(), 0));
        }
        entries.add(Entry.line(likely(player, piece, target == null ? "" : picked.form(), shape, target == null ? java.util.Map.of() : target)));
        List<AnvilWork.Work> works = AnvilWork.all(piece, player);
        if (!works.isEmpty()) {
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(Component.translatable("smithing.epos.anvil_forms")));
            for (AnvilWork.Work work : works) {
                List<Object> pictures = new ArrayList<>();
                pictures.add(work.make());
                boolean shaped = Shaping.target(work.form()) != null;
                if (!shaped && work.with() != null) {
                    pictures.add("+");
                    pictures.add(item(work.with(), work.withCount()));
                }
                entries.add(new Entry(pictures, Component.literal(work.form().equals(piece.get(Smithing.FORM.get())) ? "◆ " : "◇ ").append(label(work))
                        .append(shaped ? Component.literal(" · " + Amounts.base(work.make())) : Component.empty()),
                        "form", work.form(), 4, 0));
            }
        }
        String chosen = piece.get(Smithing.ACTION.get());
        entries.add(Entry.line(Component.empty()));
        entries.add(Entry.line(Component.translatable("smithing.epos.actions")));
        for (Shaping.Action action : Shaping.actions()) {
            var line = Component.literal(action.id().equals(chosen) ? "◆ " : "◇ ").append(Component.translatable("smithing.epos.action." + action.id()));
            for (var change : action.changes().entrySet()) {
                boolean up = change.getValue()[0] + change.getValue()[1] > 0;
                line.append(Component.literal("  " + (up ? "+" : "−")).append(Component.translatable("smithing.epos.value." + change.getKey()))
                        .withColor(up ? GOOD : BAD));
            }
            entries.add(new Entry(List.of(), line, "act", action.id(), 4, 0));
        }
        return "smithing.epos.anvil_book";
    }

    private static Component label(AnvilWork.Work work) {
        return work.form().equals("reforge") ? Component.translatable("smithing.epos.reforge_form", work.make().getHoverName())
                : work.make().getHoverName().copy();
    }

    private static Component statsLine(ModularTools.Stats stats) {
        return Component.translatable("smithing.epos.tool_stats", stats.durability(), String.format("%.1f", stats.speed()),
                String.format("%.1f", stats.damage()));
    }

    private static Component strength(ItemStack tool) {
        if (ModularTools.isPair(tool)) {
            int durability = ModularTools.pairDurability(tool);
            return durability > 0 ? Component.translatable("smithing.epos.pair_stats", durability) : Component.translatable("smithing.epos.pair_loose");
        }
        ModularTools.Stats stats = ModularTools.stats(tool);
        return stats == null ? Component.translatable("smithing.epos.tool_unfinished") : ModularTools.shoots(tool)
                ? Component.translatable("smithing.epos.shot_tool", stats.durability(), String.format("%.1f", 1 / stats.speed()), Math.round(stats.damage() * 100)) : statsLine(stats);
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
        if (!(player.level().getBlockEntity(StationView.station()) instanceof AssemblyBenchBlockEntity bench)) {
            openSlot = null;
            return null;
        }
        if (bench.piece().isEmpty()) {
            openSlot = null;
            footer = Component.translatable("smithing.epos.bench_empty_keys", StationView.MODE_KEY.getTranslatedKeyMessage());
            ItemStack ready = StationTray.ready();
            entries.add(ready.isEmpty() ? Entry.line(Component.translatable("smithing.epos.bench_empty"))
                    : Entry.line(Component.translatable("smithing.epos.bench_ready", ready.getHoverName())));
            return "smithing.epos.bench_book";
        }
        boolean carved = MailWork.workable(bench.piece());
        if (carved && !ModularTools.workable(bench.piece())) {
            mail(entries, bench, player, true);
            return "smithing.epos.bench_book";
        }
        ItemStack tool = ModularTools.asTool(bench.piece());
        entries.add(Entry.picture(List.of(bench.piece().copyWithCount(1)), bench.piece().getHoverName(), PaperUi.ink()));
        if (!ModularTools.knowsKind(player, tool)) {
            entries.add(Entry.line(Component.translatable("smithing.epos.unknown_kind"), WARM));
            if (ModularTools.takesApart(player, bench.piece())) {
                boolean planned = AssemblyBenchBlockEntity.DISASSEMBLE.equals(bench.plannedSlot());
                entries.add(new Entry(List.of(), Component.literal(planned ? "◆ " : "◇ ").append(Component.translatable("smithing.epos.disassemble")),
                        "pick", AssemblyBenchBlockEntity.DISASSEMBLE + "|", 0, 0));
                if (planned) {
                    entries.add(Entry.line(Component.empty()));
                    entries.add(Entry.line(how(bench), GOOD));
                }
            }
            return "smithing.epos.bench_book";
        }
        if (carved) {
            boolean open = "carve".equals(openSlot);
            entries.add(new Entry(List.of(), Component.literal(open ? "▼ " : "▶ ").append(Component.translatable("smithing.epos.carve_group")), "open", "carve", 0, 0));
            if (open) {
                mail(entries, bench, player, false);
            }
        }
        ModularTools.Stats now = ModularTools.stats(tool);
        boolean hasHead = ModularTools.in(tool, "head") != null;
        entries.add(Entry.line(now != null || ModularTools.isPair(tool) ? strength(tool)
                : Component.translatable(hasHead ? "smithing.epos.tool_part" : "smithing.epos.tool_unfinished")));
        for (ToolSlots.Slot rules : ToolSlots.all()) {
            String slot = rules.id();
            String there = ModularTools.in(tool, slot);
            boolean open = slot.equals(openSlot);
            if (there == null && ModularTools.shut(tool, slot)) {
                continue;
            }
            boolean usable = ModularTools.open(tool, slot);
            var text = Component.literal(open ? "▼ " : "▶ ").append(Component.translatable(rules.lang("slot"))).append(": ")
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
            if (ModularTools.byHand(slot)) {
                entries.add(new Entry(List.of(), Component.translatable(rules.lang("by_hand")), null, null, 8, WARM));
                continue;
            }
            if (!usable && there == null) {
                entries.add(new Entry(List.of(), Component.translatable(ModularTools.closedWhy(slot)), null, null, 8, BAD));
                continue;
            }
            Map<String, ItemStack> fitting = new LinkedHashMap<>();
            for (ItemStack stack : Stock.of(player, bench).kinds(s -> ModularTools.offers(player, tool, slot, s))) {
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
                entries.add(new Entry(List.of(), Component.literal(planned ? "◆ " : "− ").append(Component.translatable("smithing.epos.take_off")),
                        "pick", slot + "|", 8, 0));
            }
            if (fitting.isEmpty() && there == null) {
                boolean unknown = !Stock.of(player, bench).kinds(s -> ModularTools.fits(tool, slot, s)).isEmpty();
                entries.add(new Entry(List.of(), Component.translatable(unknown ? "smithing.epos.slot_unknown" : rules.lang("slot_nothing")), null, null, 8, WARM));
            }
        }
        String kind = bench.planned();
        if (kind != null && bench.plannedSlot().equals("work")) {
            boolean can = bench.canWork(player);
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(can ? how(bench) : Component.translatable("smithing.epos.bench_no_part"), can ? GOOD : BAD));
        } else if (kind != null && !kind.equals(AssemblyBenchBlockEntity.DISASSEMBLE)) {
            entries.add(Entry.line(Component.empty()));
            ItemStack after;
            if (kind.equals("remove")) {
                after = ModularTools.remove(tool, bench.plannedSlot(), part -> { });
            } else {
                ItemStack part = item(bench.plannedPart(), 1);
                after = ModularTools.install(tool, bench.plannedSlot(), part, old -> { });
            }
            entries.add(Entry.line(Component.literal("▶ ").append(Component.translatable(
                    kind.equals(ToolSlots.BINDING) && ModularTools.isPair(tool) ? "smithing.epos.work_pair_binding"
                            : ToolSlots.of(kind) != null ? ToolSlots.of(kind).lang("work") : "smithing.epos.work_" + kind,
                    Component.translatable(ToolSlots.of(bench.plannedSlot()).lang("slot")))), PaperUi.accent() & 0xFFFFFF));
            boolean works = ModularTools.stats(after) != null || ModularTools.pairDurability(after) > 0;
            entries.add(Entry.picture(List.of(after), works ? Component.translatable("smithing.epos.will_be").append(strength(after)) : strength(after), 0));
            boolean can = bench.canWork(player);
            entries.add(Entry.line(can ? how(bench) : Component.translatable("smithing.epos.bench_no_part"), can ? GOOD : BAD));
        }
        return "smithing.epos.bench_book";
    }

    private static Component how(AssemblyBenchBlockEntity bench) {
        if (bench.act() == null || bench.target().empty()) {
            return Component.translatable("smithing.epos.bench_work");
        }
        if (bench.act().motion().hammered() && !Hammers.is(Minecraft.getInstance().player.getMainHandItem())) {
            return Component.translatable("smithing.epos.bench_hammer");
        }
        return bench.spoilt() == 0 ? Component.translatable("smithing.epos.bench_strokes", bench.target().left())
                : Component.translatable("smithing.epos.bench_misses", bench.target().left(), bench.spoilt(), AssemblyBenchBlockEntity.forgiven(bench.act()));
    }

    private static void mail(List<Entry> entries, AssemblyBenchBlockEntity bench, Player player, boolean whole) {
        ItemStack piece = bench.piece();
        Stock stock = Stock.of(player, bench);
        List<MailWork.Option> options = new ArrayList<>(MailWork.options(piece, player));
        List<MailWork.Option> parts = options.stream().filter(option -> Upgrades.byId(option.id()) != null || option.id().startsWith(MailWork.OFF)).toList();
        List<MailWork.Option> kinds = options.stream().filter(option -> ArmorRecipes.of(option.id()) != null).toList();
        options.removeAll(parts);
        options.removeAll(kinds);
        if (whole) {
            entries.add(Entry.picture(List.of(piece.copyWithCount(1)), piece.getHoverName(), PaperUi.ink()));
            MailWork.describeItself(piece, text -> entries.add(Entry.line(text)));
        }
        slots(entries, bench, stock, parts);
        kinds(entries, bench, stock, kinds);
        if (whole && !options.isEmpty()) {
            entries.add(Entry.line(Component.empty()));
        }
        if (whole && options.stream().anyMatch(option -> !option.result().isEmpty())) {
            entries.add(Entry.line(Component.translatable("smithing.epos.carve")));
        }
        for (var option : options) {
            boolean planned = planned(bench, option.id());
            ItemStack made = option.result();
            if (!made.isEmpty()) {
                int more = option.needs().stream().mapToInt(MailWork.Need::count).sum();
                boolean can = option.needs().stream().allMatch(need -> MailWork.has(stock, need) >= need.count());
                entries.add(new Entry(List.of(piece.copyWithCount(1 + more), "→", made),
                        Component.literal(planned ? "◆ " : "◇ ").append(option.label()), "pick", "work|" + option.id(), 0, can ? 0 : BAD));
                continue;
            }
            entries.add(new Entry(List.of(), Component.literal(planned ? "◆ " : "◇ ").append(option.label()), "pick", "work|" + option.id(), 0, 0));
            needs(entries, stock, option, 10);
        }
        if (options.isEmpty() && parts.isEmpty() && kinds.isEmpty()) {
            entries.add(Entry.line(Component.translatable("smithing.epos.mail_nothing")));
        }
        if (!whole) {
            return;
        }
        if (bench.planned() != null) {
            boolean can = bench.canWork(player);
            entries.add(Entry.line(Component.empty()));
            entries.add(Entry.line(can ? how(bench) : Component.translatable("smithing.epos.bench_no_part"), can ? GOOD : BAD));
        }
    }

    private static boolean planned(AssemblyBenchBlockEntity bench, String work) {
        return bench.plannedSlot().equals("work") && bench.plannedPart().equals(work);
    }

    private static void needs(List<Entry> entries, Stock stock, MailWork.Option option, int indent) {
        for (var wanted : option.needs()) {
            var need = MailWork.chosen(stock, wanted);
            int has = MailWork.has(stock, need);
            entries.add(new Entry(List.of(need.icon()), need.name().copy().append(Component.literal("  " + has + "/" + need.count())),
                    null, null, indent, has >= need.count() ? GOOD : BAD));
        }
    }

    private static void slots(List<Entry> entries, AssemblyBenchBlockEntity bench, Stock stock, List<MailWork.Option> parts) {
        ItemStack piece = bench.piece();
        for (ArmorSlots.Slot slot : ArmorSlots.all()) {
            Upgrades.Upgrade there = Upgrades.in(piece, slot.id());
            List<MailWork.Option> fitting = parts.stream().filter(option -> Upgrades.byId(option.id()) instanceof Upgrades.Upgrade one && one.slot().equals(slot.id())).toList();
            if (there == null && fitting.isEmpty()) {
                continue;
            }
            String key = "armor:" + slot.id();
            boolean open = key.equals(openSlot);
            ItemStack part = there == null ? ItemStack.EMPTY : Upgrades.part(there, piece);
            var text = Component.literal(open ? "▼ " : "▶ ").append(Component.translatable(slot.lang())).append(": ")
                    .append(part.isEmpty() ? Component.literal("—") : named(part));
            entries.add(new Entry(List.of(part), text, "open", key, 0, 0));
            if (!open) {
                continue;
            }
            for (var option : fitting) {
                part(entries, bench, stock, option, fitting.size() > 1);
            }
            if (there != null && there.comesOff()) {
                String off = MailWork.OFF + there.id();
                entries.add(new Entry(List.of(), Component.literal(planned(bench, off) ? "◆ " : "− ").append(Component.translatable("smithing.epos.take_off")),
                        "pick", "work|" + off, 8, 0));
            }
        }
    }

    private static MutableComponent named(ItemStack part) {
        var name = Component.empty().append(part.getHoverName());
        return part.has(Smithing.QUALITY.get()) ? name.append(" · ").append(Quality.name(Quality.of(part))) : name;
    }

    private static void part(List<Entry> entries, AssemblyBenchBlockEntity bench, Stock stock, MailWork.Option option, boolean several) {
        MailWork.Need main = option.needs().getFirst();
        List<MailWork.Need> lying = MailWork.lying(stock, main);
        if (lying.isEmpty()) {
            entries.add(new Entry(List.of(main.icon()), Component.empty().append(option.label()).append(": ").append(main.name()).append("  0/" + main.count()), null, null, 8, WARM));
            return;
        }
        for (MailWork.Need one : lying) {
            String work = main.any() ? option.id() + "@" + one.item() : option.id();
            boolean planned = planned(bench, work);
            int has = MailWork.has(stock, one);
            var label = Component.literal(planned ? "◆ " : "+ ");
            if (several) {
                label.append(option.label()).append(": ");
            }
            label.append(one.name());
            if (one.count() > 1 || has < one.count()) {
                label.append("  " + has + "/" + one.count());
            }
            entries.add(new Entry(List.of(one.icon()), label, "pick", "work|" + work, 8, has >= one.count() ? 0 : BAD));
            if (planned) {
                MailWork.Option whole = MailWork.option(bench.piece(), work);
                if (whole != null) {
                    needs(entries, stock, whole, 16);
                }
            }
        }
    }

    private static void kinds(List<Entry> entries, AssemblyBenchBlockEntity bench, Stock stock, List<MailWork.Option> kinds) {
        Map<String, List<MailWork.Option>> bound = new LinkedHashMap<>();
        for (var option : kinds) {
            bound.computeIfAbsent(ArmorRecipes.of(option.id()).binding(), key -> new ArrayList<>()).add(option);
        }
        for (var group : bound.entrySet()) {
            boolean alone = bound.size() == 1;
            String key = "bind:" + group.getKey();
            boolean open = alone || key.equals(openSlot);
            if (!alone) {
                var need = MailWork.binding(bench.piece(), group.getKey());
                entries.add(new Entry(List.of(need.icon()), Component.literal(open ? "▼ " : "▶ ").append(Component.translatable("smithing.epos.bound_with", need.name())),
                        "open", key, 0, 0));
            }
            if (!open) {
                continue;
            }
            for (var option : group.getValue()) {
                kind(entries, bench, stock, option, alone ? 0 : 8);
            }
        }
    }

    private static void kind(List<Entry> entries, AssemblyBenchBlockEntity bench, Stock stock, MailWork.Option option, int indent) {
        boolean planned = bench.plannedSlot().equals("work") && (bench.plannedPart().equals(option.id()) || bench.plannedPart().startsWith(option.id() + "@"));
        boolean can = option.needs().stream().allMatch(need -> MailWork.has(stock, need) >= need.count());
        entries.add(new Entry(List.of(MailWork.resultOf(bench.piece(), option.id())), Component.literal(planned ? "◆ " : "◇ ").append(option.label()),
                "pick", "work|" + option.id(), indent, can ? 0 : BAD));
        if (!planned) {
            return;
        }
        MailWork.Option whole = MailWork.option(bench.piece(), bench.plannedPart());
        needs(entries, stock, whole == null ? option : whole, indent + 10);
        MailWork.Need any = option.needs().stream().filter(MailWork.Need::any).findFirst().orElse(null);
        List<MailWork.Need> lying = any == null ? List.of() : MailWork.lying(stock, any);
        if (lying.size() > 1) {
            for (MailWork.Need one : lying) {
                String work = option.id() + "@" + one.item();
                entries.add(new Entry(List.of(one.icon()), Component.literal(planned(bench, work) ? "◆ " : "+ ").append(one.name()), "pick", "work|" + work, indent + 10, 0));
            }
        }
    }

    public static void scroll(int by) {
        if (ROWS.isEmpty()) {
            return;
        }
        selected = Math.floorMod(selected + by, ROWS.size());
        pointing = true;
    }

    public static void forget() {
        snapped = null;
        pointing = false;
    }

    public static boolean listed() {
        return !ROWS.isEmpty();
    }

    public static boolean pointing() {
        return pointing && !ROWS.isEmpty();
    }

    static boolean click(double mx, double my) {
        if (!over(mx, my)) {
            return false;
        }
        double y = my / SCALE + 1;
        for (int i = 0; i < ROWS.size(); i++) {
            Row row = ROWS.get(i);
            if (row.y() >= 0 && row.y() <= y && y < row.y() + row.h()) {
                selected = i;
                activate();
                break;
            }
        }
        return true;
    }

    public static void activate() {
        pointing = false;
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
