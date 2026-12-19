package net.picklejar.ignemadferrum.smithing;

import net.picklejar.ignemadferrum.equipment.Patching;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.picklejar.ignemadferrum.common.catalog.items.MetalCatalog;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

public final class MailWork {
    public static final int ROWS = 6;

    private MailWork() {
    }

    public record Need(String item, int count) {
        public ItemStack icon() {
            if (item.startsWith("#")) {
                var tag = ItemTags.create(Identifier.parse(item.substring(1)));
                for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                    return new ItemStack(holder.value(), count);
                }
                return ItemStack.EMPTY;
            }
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item)), count);
        }

        public Component name() {
            if (item.startsWith("#")) {
                return Component.translatable("smithing.iaf.need_tag." + item.substring(1).replace(':', '.').replace('/', '.'));
            }
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item))).getHoverName();
        }
    }

    public record Option(String id, String kind, Component label, List<Need> needs) {
        public ItemStack result() {
            Carving.Carve carve = Carving.byOption(id);
            return carve == null ? ItemStack.EMPTY : carve.result();
        }
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static boolean isWire(ItemStack stack) {
        if (!id(stack).startsWith("iaf:") || !id(stack).endsWith("_wire")) {
            return false;
        }
        var metal = MetalCatalog.byId(id(stack).substring(4, id(stack).length() - 5));
        return metal != null && metal.kind.mail;
    }

    public static boolean isRings(ItemStack stack) {
        if (!id(stack).startsWith("iaf:") || !id(stack).endsWith("_chains")) {
            return false;
        }
        var metal = MetalCatalog.byId(id(stack).substring(4, id(stack).length() - 7));
        return metal != null && metal.kind.mail;
    }

    public static boolean isSheet(ItemStack stack) {
        return id(stack).endsWith("_mail_sheet");
    }

    public static MetalCatalog metalOf(ItemStack stack) {
        return MetalCatalog.ofItem(id(stack));
    }

    private static String suffix(ItemStack stack) {
        var metal = metalOf(stack);
        return metal == null ? "" : id(stack).substring(4 + metal.id.length() + 1);
    }

    public static boolean isGarment(ItemStack stack) {
        return metalOf(stack) != null && suffix(stack).startsWith("mail_") && !suffix(stack).equals("mail_sheet");
    }

    public static boolean isPlateArmour(ItemStack stack) {
        return metalOf(stack) != null && switch (suffix(stack)) {
            case "helmet", "cuirass", "vambraces", "greaves" -> true;
            default -> false;
        };
    }

    public static boolean isArmorPlate(ItemStack stack) {
        return metalOf(stack) != null && (suffix(stack).equals("armor_plate") || suffix(stack).equals("moremian_armor_plate"))
                && metalOf(stack).kind.armour;
    }

    public static boolean isPlate(ItemStack stack) {
        if (!id(stack).startsWith("iaf:") || !id(stack).endsWith("_plate") || id(stack).endsWith("_armor_plate")) {
            return false;
        }
        var metal = MetalCatalog.byId(id(stack).substring(4, id(stack).length() - 6));
        return metal != null && metal.kind.wire;
    }

    public static boolean workable(ItemStack stack) {
        return !stack.isEmpty() && (isRings(stack) || isWire(stack) || isSheet(stack) || isGarment(stack) || isPlate(stack) || isArmorPlate(stack)
                || isPlateArmour(stack) || isShapedPart(stack) || !Carving.of(stack).isEmpty()
                || Salvage.isPlate(stack) || Salvage.isMail(stack) || Patching.of(stack) != null);
    }

    private static int carvedQuality(Player player) {
        float craft = (Skills.level(player, Skill.CRAFTSMANSHIP) - 1) / 19.0F;
        return Math.max(0, Math.min(100, Math.round(25 + 55 * craft + (player.getRandom().nextFloat() - 0.4F) * 30)));
    }

    public static String metal(ItemStack stack) {
        var metal = metalOf(stack);
        return metal != null ? metal.id : stack.getOrDefault(Smithing.METAL.get(), "iron");
    }

    public static int woven(ItemStack sheet) {
        return sheet.getOrDefault(Smithing.WOVEN.get(), ROWS);
    }

    private static String rings(String metal) {
        return "iaf:" + metal + "_chains";
    }

    private static String sheet(String metal) {
        return "iaf:" + metal + "_mail_sheet";
    }

    public static final String TAKE_APART = "take_apart";
    public static final String ARMOR = "iaf:armor/";

    public static List<Option> options(ItemStack piece, Player player) {
        return options(piece).stream().filter(option -> allowed(player, piece, option)).toList();
    }

    public static boolean allowed(Player player, ItemStack piece, Option option) {
        if (option.id().equals(TAKE_APART)) {
            return !knowsWork(player, workOf(piece));
        }
        if (option.kind().equals("garment") && !knowsWork(player, option.id())) {
            return false;
        }
        return Making.canMake(player, resultOf(piece, option.id()));
    }

    public static ItemStack resultOf(ItemStack piece, String id) {
        Carving.Carve carve = Carving.byOption(id);
        if (carve != null) {
            return carve.result();
        }
        String metal = metal(piece);
        String made = switch (id) {
            case "chains", "armor_plate", "moremian_armor_plate" -> metal + "_" + id;
            case "begin" -> sheet(metal).substring(4);
            case "coif", "chausses", "hauberk" -> metal + "_mail_" + id;
            default -> null;
        };
        if (made == null && PLATE.containsKey(id) && isArmorPlate(piece)) {
            made = metal + "_" + PLATE.get(id).piece();
        }
        if (made == null && isShapedPart(piece) && SHAPED.get(suffix(piece)).containsKey(id)) {
            made = metal + "_" + SHAPED.get(suffix(piece)).get(id).piece();
        }
        if (made == null) {
            return ItemStack.EMPTY;
        }
        Identifier item = Identifier.parse("iaf:" + made);
        return BuiltInRegistries.ITEM.containsKey(item) ? new ItemStack(BuiltInRegistries.ITEM.getValue(item)) : ItemStack.EMPTY;
    }

    public static boolean knowsWork(Player player, String work) {
        return work == null || net.picklejar.ignemadferrum.knowledge.Knowledge.knows(player, ARMOR + work);
    }

    public static String workOf(ItemStack stack) {
        if (metalOf(stack) == null) {
            return null;
        }
        String suffix = suffix(stack);
        if (isGarment(stack)) {
            return suffix.substring("mail_".length());
        }
        if (!List.of("helmet", "cuirass", "vambraces", "greaves", "gauntlets").contains(suffix)) {
            return null;
        }
        return suffix.equals("cuirass") && !"shaped".equals(stack.get(Smithing.CONSTRUCTION.get())) ? "brigandine" : suffix;
    }

    private static List<ItemStack> partsOf(ItemStack armor) {
        String metal = metal(armor);
        String work = workOf(armor);
        List<ItemStack> parts = new ArrayList<>();
        if (isGarment(armor)) {
            return Salvage.unpick(armor, net.minecraft.util.RandomSource.create());
        }
        if ("brigandine".equals(work)) {
            String plate = "moremian".equals(armor.get(Smithing.CONSTRUCTION.get())) ? "moremian_armor_plate" : "armor_plate";
            parts.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("iaf:" + metal + "_" + plate)), PLATE.get("brigandine").plates()));
            return parts;
        }
        for (var entry : SHAPED.entrySet()) {
            ShapedRecipe recipe = entry.getValue().get(work);
            if (recipe == null) {
                continue;
            }
            parts.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("iaf:" + metal + "_" + entry.getKey()))));
            if (recipe.other() != null) {
                parts.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("iaf:" + metal + "_" + recipe.other())), recipe.others()));
            }
            return parts;
        }
        return parts;
    }

    public static List<Option> options(ItemStack piece) {
        List<Option> options = new ArrayList<>();
        Patching.Patch patch = Patching.of(piece);
        if (workOf(piece) != null) {
            options.add(new Option(TAKE_APART, "cut", Component.translatable("smithing.iaf.disassemble"), List.of()));
        }
        if (patch != null && piece.isDamaged()) {
            options.add(new Option("patch", "mend", Component.translatable("smithing.iaf.patch"), List.of(new Need(patch.patch(), 1))));
        }
        String metal = metal(piece);
        for (Carving.Carve carve : Carving.of(piece)) {
            options.add(new Option(carve.option(), "carve", carve.result().getHoverName(),
                    carve.count() > 1 ? List.of(new Need(carve.from(), carve.count() - 1)) : List.of()));
        }
        if (Salvage.hasFittings(piece)) {
            options.add(new Option("strip", "remove", Component.translatable("smithing.iaf.strip_fittings"), List.of()));
        }
        if (Salvage.isMail(piece)) {
            options.add(new Option("unpick", "cut", Component.translatable("smithing.iaf.unpick_mail"), List.of()));
        }
        if (Salvage.rusty(piece) && (Salvage.isPlate(piece) || Salvage.isMail(piece))) {
            return options;
        }
        if (isWire(piece)) {
            options.add(new Option("chains", "cut", Component.translatable("smithing.iaf.coil_rings"), List.of()));
        }
        if (isPlate(piece)) {
            var kind = MetalCatalog.byId(metal);
            if (kind != null && kind.kind.armour) {
                options.add(new Option("armor_plate", "rivet", Component.translatable("smithing.iaf.make_armor_plate"),
                        List.of(new Need("minecraft:leather", 1), new Need("#iaf:nails", 2))));
                options.add(new Option("moremian_armor_plate", "sew", Component.translatable("smithing.iaf.make_moremian_armor_plate"),
                        List.of(new Need("minecraft:leather", 1), new Need("#minecraft:wool", 1), new Need("iaf:brass_nails", 4))));
            }
        } else if (isRings(piece)) {
            options.add(new Option("begin", "weave", Component.translatable("smithing.iaf.mail_begin"), List.of(new Need(rings(metal), 3))));
        } else if (isSheet(piece) && woven(piece) < ROWS) {
            options.add(new Option("row", "weave", Component.translatable("smithing.iaf.mail_row", woven(piece) + 1, ROWS),
                    List.of(new Need(rings(metal), 4))));
        } else if (isSheet(piece)) {
            options.add(new Option("coif", "garment", Component.translatable("item.iaf." + metal + "_mail_coif"), List.of()));
            options.add(new Option("chausses", "garment", Component.translatable("item.iaf." + metal + "_mail_chausses"), List.of(new Need(sheet(metal), 1))));
            options.add(new Option("hauberk", "garment", Component.translatable("item.iaf." + metal + "_mail_hauberk"), List.of(new Need(sheet(metal), 3))));
        } else if (isArmorPlate(piece)) {
            for (var entry : PLATE.entrySet()) {
                PlateRecipe recipe = entry.getValue();
                List<Need> needs = new ArrayList<>();
                if (recipe.plates() > 1) {
                    needs.add(new Need("iaf:" + metal + "_" + suffix(piece), recipe.plates() - 1));
                }
                needs.add(new Need("#iaf:nails", recipe.nails()));
                needs.add(new Need("minecraft:leather", recipe.leather()));
                if (recipe.chains() > 0) {
                    needs.add(new Need("iaf:" + metal + "_chains", recipe.chains()));
                }
                options.add(new Option(entry.getKey(), "garment", Component.translatable("smithing.iaf.plate." + entry.getKey()), needs));
            }
        } else if (isShapedPart(piece)) {
            for (String key : List.of("helmet", "cuirass", "vambraces", "greaves", "gauntlets")) {
                ShapedRecipe recipe = SHAPED.get(suffix(piece)).get(key);
                if (recipe == null) {
                    continue;
                }
                List<Need> needs = new ArrayList<>();
                if (recipe.other() != null) {
                    needs.add(new Need("iaf:" + metal + "_" + recipe.other(), recipe.others()));
                }
                needs.add(new Need("minecraft:leather", recipe.leather()));
                needs.add(new Need("#iaf:nails", recipe.nails()));
                if (recipe.chains() > 0) {
                    needs.add(new Need("iaf:" + metal + "_chains", recipe.chains()));
                }
                options.add(new Option(key, "garment", Component.translatable("smithing.iaf.plate." + key), needs));
            }
        } else if (isPlateArmour(piece)) {
            String what = suffix(piece);
            if (!Boolean.TRUE.equals(piece.get(Smithing.CHAINED.get()))) {
                int chains = switch (what) {
                    case "cuirass" -> 3;
                    case "vambraces" -> 1;
                    default -> 2;
                };
                options.add(new Option("chain", "sew", Component.translatable("smithing.iaf.upgrade_chain." + what),
                        List.of(new Need("iaf:" + metal + "_chains", chains), new Need("#iaf:nails", 2))));
            }
            if (!piece.has(Smithing.LINING.get())) {
                options.add(new Option("lining", "sew", Component.translatable("smithing.iaf.upgrade_lining"),
                        List.of(new Need("#minecraft:wool", what.equals("cuirass") ? 2 : 1))));
            }
            if (piece.isDamaged()) {
                options.add(new Option("mend_plate", "mend", Component.translatable("smithing.iaf.mail_mend_plate"),
                        List.of(new Need("iaf:" + metal + "_armor_plate", 1), new Need("#iaf:nails", 2))));
            }
        } else if (isGarment(piece)) {
            if (!piece.has(Smithing.LINING.get())) {
                options.add(new Option("lining", "sew", Component.translatable("smithing.iaf.mail_lining"), List.of(new Need("#minecraft:wool", 2))));
            }
            if (!piece.has(Smithing.EDGING.get())) {
                options.add(new Option("edging", "sew", Component.translatable("smithing.iaf.mail_edging"), List.of(new Need("minecraft:leather", 2))));
            }
            if (piece.isDamaged()) {
                options.add(new Option("mend", "mend", Component.translatable("smithing.iaf.mail_mend"), List.of(new Need(rings(metal), 1))));
            }
        }
        return options;
    }

    public record Job(Need piece, String kind, List<Need> needs, ItemStack result) {
    }

    public static List<Job> jobs() {
        List<Job> jobs = new ArrayList<>();
        for (Carving.Carve carve : Carving.all()) {
            jobs.add(new Job(new Need(carve.from(), carve.count()), "carve", List.of(), carve.result()));
        }
        for (var item : BuiltInRegistries.ITEM) {
            ItemStack piece = new ItemStack(item);
            if (!id(piece).startsWith("iaf:") || !workable(piece) || Salvage.rusty(piece)) {
                continue;
            }
            String metal = "iaf:" + metal(piece) + "_";
            if (isRings(piece)) {
                jobs.add(new Job(new Need(id(piece), 4 * ROWS), "weave", List.of(), new Need(sheet(metal(piece)), 1).icon()));
                continue;
            }
            for (Option option : options(piece)) {
                String made = switch (option.id()) {
                    case "chains", "armor_plate", "moremian_armor_plate" -> metal + option.id();
                    case "coif", "chausses", "hauberk" -> metal + "mail_" + option.id();
                    case "brigandine" -> metal + "cuirass";
                    case "helmet", "cuirass", "vambraces", "greaves", "gauntlets" -> metal + option.id();
                    default -> null;
                };
                if (made != null) {
                    jobs.add(new Job(new Need(id(piece), 1), option.kind(), option.needs(), new Need(made, option.id().equals("chains") ? 3 : 1).icon()));
                }
            }
        }
        return jobs;
    }

    public static Option option(ItemStack piece, String id) {
        for (Option option : options(piece)) {
            if (option.id().equals(id)) {
                return option;
            }
        }
        return null;
    }

    private static boolean matches(ItemStack stack, Need need) {
        if (stack.isEmpty()) {
            return false;
        }
        boolean item = need.item().startsWith("#")
                ? stack.is(ItemTags.create(Identifier.parse(need.item().substring(1))))
                : id(stack).equals(need.item());
        return item && (!isSheet(stack) || woven(stack) >= ROWS);
    }

    public static int has(Stock stock, Need need) {
        return stock.count(stack -> matches(stack, need));
    }

    public static boolean can(Stock stock, ItemStack piece, String id) {
        Option option = option(piece, id);
        if (option == null) {
            return false;
        }
        for (Need need : option.needs()) {
            if (has(stock, need) < need.count()) {
                return false;
            }
        }
        return true;
    }

    private static String take(Stock stock, Need need) {
        ItemStack first = stock.take(stack -> matches(stack, need), need.count());
        return first == null ? null : id(first);
    }

    private record PlateRecipe(String piece, int plates, int nails, int leather, int chains) {
    }

    private static final Map<String, PlateRecipe> PLATE = new LinkedHashMap<>();

    private record ShapedRecipe(String piece, String other, int others, int leather, int nails, int chains) {
    }

    private static final Map<String, Map<String, ShapedRecipe>> SHAPED = new LinkedHashMap<>();

    static {
        SHAPED.put("helmet_bowl", Map.of("helmet", new ShapedRecipe("helmet", null, 0, 1, 2, 0)));
        SHAPED.put("breastplate", Map.of("cuirass", new ShapedRecipe("cuirass", "backplate", 1, 2, 4, 0)));
        SHAPED.put("backplate", Map.of("cuirass", new ShapedRecipe("cuirass", "breastplate", 1, 2, 4, 0)));
        SHAPED.put("vambrace_tube", Map.of("vambraces", new ShapedRecipe("vambraces", "vambrace_tube", 1, 1, 2, 0)));
        SHAPED.put("greave_shell", Map.of("greaves", new ShapedRecipe("greaves", "greave_shell", 1, 2, 2, 0)));
        SHAPED.put("gauntlet_plates", Map.of("gauntlets", new ShapedRecipe("gauntlets", null, 0, 2, 4, 0)));
    }

    public static boolean isShapedPart(ItemStack stack) {
        return metalOf(stack) != null && SHAPED.containsKey(suffix(stack));
    }

    static {
        PLATE.put("brigandine", new PlateRecipe("cuirass", 4, 8, 2, 0));
    }

    public static ItemStack perform(Player player, Stock stock, ItemStack piece, String id) {
        Option option = option(piece, id);
        if (option == null || !can(stock, piece, id) || !allowed(player, piece, option)) {
            return piece;
        }
        if (id.equals(TAKE_APART)) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                double share = net.picklejar.ignemadferrum.knowledge.KnowledgeSources.number(server, net.picklejar.ignemadferrum.knowledge.KnowledgeSources.DISASSEMBLE, piece, "share", 0.6);
                List<ItemStack> parts = partsOf(piece);
                Making.teach(server, parts);
                net.picklejar.ignemadferrum.knowledge.KnowledgeSources.fire(server, net.picklejar.ignemadferrum.knowledge.KnowledgeSources.DISASSEMBLE, piece.copy());
                for (ItemStack part : parts) {
                    for (int i = 0; i < part.getCount(); i++) {
                        if (player.getRandom().nextDouble() < share) {
                            player.getInventory().placeItemBackInInventory(part.copyWithCount(1));
                        }
                    }
                }
            }
            return ItemStack.EMPTY;
        }
        String nails = null;
        for (Need need : option.needs()) {
            String taken = take(stock, need);
            nails = need.item().equals("#iaf:nails") ? taken : nails;
        }
        String metal = metal(piece);
        ItemStack result = piece.copy();
        PlateRecipe plate = PLATE.get(id);
        ShapedRecipe shaped = isShapedPart(piece) ? SHAPED.get(suffix(piece)).get(id) : null;
        if ((plate != null && isArmorPlate(piece)) || shaped != null) {
            String made = shaped != null ? shaped.piece() : plate.piece();
            result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("iaf:" + metal + "_" + made)));
            result.set(Smithing.CONSTRUCTION.get(), shaped != null ? "shaped" : suffix(piece).startsWith("moremian") ? "moremian" : "riveted");
            if (piece.has(Smithing.QUALITY.get())) {
                Quality.set(result, Quality.of(piece));
            }
            plate = shaped != null ? new PlateRecipe(made, 0, shaped.nails(), shaped.leather(), shaped.chains()) : plate;
            var nailMetal = nails == null ? null : metalOf(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(nails))));
            if (nailMetal != null) {
                result.set(Smithing.NAILS.get(), nailMetal.id);
                if (!nailMetal.kind.armour) {
                    result.set(DataComponents.MAX_DAMAGE, Math.round(result.getMaxDamage() * 0.8F));
                }
            }
            if (plate.chains() > 0) {
                result.set(Smithing.CHAINED.get(), true);
            }
            return result;
        }
        Carving.Carve carve = Carving.byOption(id);
        if (carve != null) {
            result = carve.result();
            Quality.set(result, carvedQuality(player));
            Skills.gain(player, Skill.CRAFTSMANSHIP, 3.0);
            if (piece.getCount() > 1) {
                player.getInventory().placeItemBackInInventory(piece.copyWithCount(piece.getCount() - 1));
            }
            if (result.getCount() > 1) {
                player.getInventory().placeItemBackInInventory(result.split(result.getCount() - 1));
            }
            return result;
        }
        if ((id.equals("strip") || id.equals("unpick")) && player instanceof net.minecraft.server.level.ServerPlayer server) {
            net.picklejar.ignemadferrum.knowledge.KnowledgeSources.fire(server, net.picklejar.ignemadferrum.knowledge.KnowledgeSources.DISASSEMBLE, piece.copy());
        }
        if (id.equals("strip")) {
            return Salvage.strip(piece, player.getInventory()::placeItemBackInInventory, player.getRandom());
        }
        if (id.equals("unpick")) {
            var sheets = Salvage.unpick(piece, player.getRandom());
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                Making.teach(server, sheets);
            }
            for (int i = 1; i < sheets.size(); i++) {
                player.getInventory().placeItemBackInInventory(sheets.get(i));
            }
            return sheets.get(0);
        }
        switch (id) {
            case "armor_plate", "moremian_armor_plate" -> result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("iaf:" + metal + "_" + id)));
            case "chains" -> result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(rings(metal))),
                    3 + player.getRandom().nextInt(2));
            case "begin" -> {
                result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(sheet(metal))));
                result.set(Smithing.WOVEN.get(), 1);
            }
            case "row" -> result.set(Smithing.WOVEN.get(), woven(piece) + 1);
            case "coif", "chausses", "hauberk" -> result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("iaf:" + metal + "_mail_" + id)));
            case "lining" -> result.set(Smithing.LINING.get(), "wool");
            case "chain" -> result.set(Smithing.CHAINED.get(), true);
            case "edging" -> {
                result.set(Smithing.EDGING.get(), "leather");
                result.set(DataComponents.MAX_DAMAGE, result.getMaxDamage() + 60);
            }
            case "patch" -> {
                result = Patching.patched(piece);
                net.picklejar.ignemadferrum.guide.Guide.did(player, "patched");
            }
            case "mend" -> result.setDamageValue(Math.max(0, piece.getDamageValue() - piece.getMaxDamage() / 4));
            case "mend_plate" -> result.setDamageValue(Math.max(0, piece.getDamageValue() - piece.getMaxDamage() * 2 / 5));
            default -> {
            }
        }
        return result;
    }

    public static void describe(ItemStack stack, Consumer<Component> lines) {
        if (Salvage.burnable(stack) && !Salvage.hasFittings(stack) && Salvage.rusty(stack)) {
            lines.accept(Component.translatable("smithing.iaf.salvage_forge").withColor(0x9A7A50));
        } else if (Salvage.hasFittings(stack) && Salvage.rusty(stack)) {
            lines.accept(Component.translatable("smithing.iaf.salvage_strip_first").withColor(0x9A7A50));
        }
        if (isSheet(stack) && woven(stack) < ROWS) {
            lines.accept(Component.translatable("smithing.iaf.mail_woven", woven(stack), ROWS).withColor(0xA0A0A0));
        }
        if (isGarment(stack)) {
            if (stack.has(Smithing.LINING.get())) {
                lines.accept(Component.translatable("smithing.iaf.mail_lined").withColor(0xA0A0A0));
            }
            if (stack.has(Smithing.EDGING.get())) {
                lines.accept(Component.translatable("smithing.iaf.mail_edged").withColor(0xA0A0A0));
            }
        }
        if (isPlateArmour(stack)) {
            if (stack.has(Smithing.CONSTRUCTION.get())) {
                lines.accept(Component.translatable("smithing.iaf.construction." + stack.get(Smithing.CONSTRUCTION.get())).withColor(0xA0A0A0));
            }
            if (stack.has(Smithing.NAILS.get())) {
                var nails = MetalCatalog.byId(stack.get(Smithing.NAILS.get()));
                lines.accept(Component.translatable("smithing.iaf.plate_nails", new ItemStack(BuiltInRegistries.ITEM.getValue(
                        Identifier.parse("iaf:" + stack.get(Smithing.NAILS.get()) + "_nails"))).getHoverName()).withColor(0xA0A0A0));
                if (nails != null && !nails.kind.armour) {
                    lines.accept(Component.translatable("smithing.iaf.plate_soft_nails").withColor(0x9A7A50));
                }
            }
            if (Boolean.TRUE.equals(stack.get(Smithing.CHAINED.get()))) {
                lines.accept(Component.translatable("smithing.iaf.plate_chained." + suffix(stack)).withColor(0xA0A0A0));
            }
            if (stack.has(Smithing.LINING.get())) {
                lines.accept(Component.translatable("smithing.iaf.plate_lined").withColor(0xA0A0A0));
            }
        }
    }
}
