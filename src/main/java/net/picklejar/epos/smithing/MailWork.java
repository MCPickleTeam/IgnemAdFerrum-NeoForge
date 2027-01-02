package net.picklejar.epos.smithing;

import net.picklejar.epos.equipment.Patching;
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
import net.picklejar.epos.common.catalog.items.MetalCatalog;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;

public final class MailWork {
    public static final int ROWS = 6;

    private MailWork() {
    }

    public record Need(String item, int count, boolean any) {
        public Need(String item, int count) {
            this(item, count, false);
        }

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
                return Component.translatable("smithing.epos.need_tag." + item.substring(1).replace(':', '.').replace('/', '.'));
            }
            Component name = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item))).getHoverName();
            return any ? Component.translatable("smithing.epos.any_metal", name) : name;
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
        if (!id(stack).startsWith("epos:") || !id(stack).endsWith("_wire")) {
            return false;
        }
        var metal = MetalCatalog.byId(id(stack).substring(id(stack).indexOf(':') + 1, id(stack).length() - 5));
        return metal != null && metal.kind.mail;
    }

    public static boolean isRings(ItemStack stack) {
        if (!id(stack).startsWith("epos:") || !id(stack).endsWith("_chains")) {
            return false;
        }
        var metal = MetalCatalog.byId(id(stack).substring(id(stack).indexOf(':') + 1, id(stack).length() - 7));
        return metal != null && metal.kind.mail;
    }

    public static boolean isSheet(ItemStack stack) {
        return id(stack).endsWith("_mail_sheet");
    }

    public static MetalCatalog metalOf(ItemStack stack) {
        return MetalCatalog.ofItem(id(stack));
    }

    static String suffix(ItemStack stack) {
        var metal = metalOf(stack);
        return metal == null ? "" : id(stack).substring(id(stack).indexOf(':') + 1 + metal.id.length() + 1);
    }

    public static boolean isGarment(ItemStack stack) {
        return metalOf(stack) != null && suffix(stack).startsWith("mail_") && !suffix(stack).equals("mail_sheet") && !isFeet(stack);
    }

    public static boolean isPlateArmour(ItemStack stack) {
        return metalOf(stack) != null && !suffix(stack).equals("gauntlets") && WORKS.contains(suffix(stack));
    }

    private static final List<String> WORKS = MetalCatalog.PLATE_PIECES.stream().map(MetalCatalog.Part::suffix).toList();

    public static String family(ItemStack stack) {
        String suffix = suffix(stack);
        return MetalCatalog.isHelmet(suffix) ? "helmet" : MetalCatalog.isArms(suffix) ? "vambraces" : MetalCatalog.isLegs(suffix) ? "greaves" : suffix;
    }

    public static boolean isChest(ItemStack stack) {
        return MetalCatalog.isChest(suffix(stack));
    }

    static boolean isFeet(ItemStack stack) {
        return MetalCatalog.isFeet(suffix(stack));
    }

    public static boolean isFront(ItemStack stack) {
        return suffix(stack).equals("cuirass") && !stack.has(Smithing.BACK.get()) && !stack.has(Smithing.BELLY.get());
    }

    public static boolean isArmorPlate(ItemStack stack) {
        return metalOf(stack) != null && suffix(stack).equals("armor_plate") && metalOf(stack).kind.armour;
    }

    public static boolean isPlate(ItemStack stack) {
        if (!id(stack).startsWith("epos:") || !id(stack).endsWith("_plate") || id(stack).endsWith("_armor_plate")) {
            return false;
        }
        var metal = MetalCatalog.byId(id(stack).substring(id(stack).indexOf(':') + 1, id(stack).length() - 6));
        return metal != null && metal.kind.wire;
    }

    public static boolean workable(ItemStack stack) {
        return !stack.isEmpty() && (isRings(stack) || isWire(stack) || isSheet(stack) || isGarment(stack) || isPlate(stack) || isArmorPlate(stack)
                || isPlateArmour(stack) || isShapedPart(stack) || !Carving.of(stack).isEmpty()
                || Unmade.isPlate(stack) || Unmade.isMail(stack) || Upgrades.takes(stack) || Patching.of(stack) != null);
    }

    private static void crafted(Player player, ItemStack made) {
        Quality.craft(made, Skills.level(player, Skill.CRAFTSMANSHIP), player.getRandom());
        Skills.gain(player, Skill.CRAFTSMANSHIP, Quality.xp(made));
    }

    public static String metal(ItemStack stack) {
        var metal = metalOf(stack);
        return metal != null ? metal.id : stack.getOrDefault(Smithing.METAL.get(), "iron");
    }

    public static int woven(ItemStack sheet) {
        return sheet.getOrDefault(Smithing.WOVEN.get(), ROWS);
    }

    private static String rings(String metal) {
        return "epos:" + metal + "_chains";
    }

    private static String sheet(String metal) {
        return "epos:" + metal + "_mail_sheet";
    }

    public static final String TAKE_APART = "take_apart";
    public static final String ARMOR = "epos:armor/";
    public static final String OFF = "off:";

    static String plain(String planned) {
        int at = planned.indexOf('@');
        return at < 0 ? planned : planned.substring(0, at);
    }

    static int order(String kind) {
        int at = WORKS.indexOf(kind);
        return at < 0 ? WORKS.size() : at;
    }

    public static List<Option> options(ItemStack piece, Player player) {
        return options(piece).stream().filter(option -> allowed(player, piece, option)).toList();
    }

    public static boolean allowed(Player player, ItemStack piece, Option option) {
        if (option.id().equals(TAKE_APART)) {
            return isGarment(piece) ? !knowsWork(player, workOf(piece))
                    : !knowsWork(player, workOf(piece)) || partsOf(piece).stream().anyMatch(part -> !Making.canMake(player, part));
        }
        Upgrades.Upgrade upgrade = Upgrades.byId(option.id());
        if (upgrade != null && !upgrade.knowledge().isEmpty() && !net.picklejar.epos.knowledge.Knowledge.knows(player, upgrade.knowledge())) {
            return false;
        }
        if (upgrade != null && Upgrades.unusual(upgrade, piece) && !net.picklejar.epos.knowledge.Knowledge.knows(player, upgrade.widenedBy())) {
            return false;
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
            case "chains", "armor_plate" -> metal + "_" + id;
            case "begin" -> sheet(metal).substring(sheet(metal).indexOf(':') + 1);
            case "coif", "chausses", "hauberk" -> metal + "_mail_" + id;
            default -> null;
        };
        if (made == null && recipe(piece, id) != null) {
            made = metal + "_" + id;
        }
        if (made == null) {
            return ItemStack.EMPTY;
        }
        Identifier item = Identifier.parse("epos:" + made);
        return BuiltInRegistries.ITEM.containsKey(item) ? new ItemStack(BuiltInRegistries.ITEM.getValue(item)) : ItemStack.EMPTY;
    }

    private static ArmorRecipes.Recipe recipe(ItemStack part, String kind) {
        return ArmorRecipes.from(part).stream().filter(recipe -> recipe.kind().equals(kind)).findFirst().orElse(null);
    }

    private static String knowledge(String work) {
        ArmorRecipes.Recipe recipe = ArmorRecipes.of(work);
        return recipe == null ? ARMOR + work : recipe.knowledge();
    }

    static List<String> telling(List<String> ids) {
        List<String> works = ids.stream().filter(id -> id.startsWith(ARMOR) || ArmorRecipes.all().values().stream().anyMatch(recipe -> recipe.knowledge().equals(id))).toList();
        return works.size() < 2 ? ids : ids.stream().filter(id -> !works.contains(id)).toList();
    }

    public static boolean knowsWork(Player player, String work) {
        return work == null || net.picklejar.epos.knowledge.Knowledge.knows(player, knowledge(work));
    }

    public static String workOf(ItemStack stack) {
        if (metalOf(stack) == null) {
            return null;
        }
        String suffix = suffix(stack);
        if (isGarment(stack)) {
            return suffix.substring("mail_".length());
        }
        if (!WORKS.contains(suffix)) {
            return null;
        }
        return suffix;
    }

    private static List<ItemStack> partsOf(ItemStack armor) {
        String metal = metal(armor);
        String work = workOf(armor);
        List<ItemStack> parts = new ArrayList<>();
        if (isGarment(armor)) {
            return Unmade.unpick(armor, net.minecraft.util.RandomSource.create());
        }
        ArmorRecipes.Recipe recipe = ArmorRecipes.of(work);
        if (recipe == null) {
            return parts;
        }
        parts.add(new Need("epos:" + metal + "_" + recipe.from(), recipe.count()).icon());
        Map<String, Fitted> own = armor.getOrDefault(Smithing.FITTED.get(), Map.of());
        for (Need need : recipe.needs()) {
            if (ArmorRecipes.Recipe.ofMetal(need)) {
                Fitted fitted = own.get(ArmorRecipes.Recipe.memory(need));
                parts.add(new Need(fitted != null ? fitted.item() : of(need, metal), need.count()).icon());
            }
        }
        parts.addAll(Upgrades.comesOff(armor));
        return parts;
    }

    private static String of(Need need, String metal) {
        return need.item().replace(ArmorRecipes.METAL, metal);
    }

    public static List<Option> options(ItemStack piece) {
        List<Option> options = new ArrayList<>();
        Patching.Patch patch = Patching.of(piece);
        if (workOf(piece) != null) {
            options.add(new Option(TAKE_APART, "cut", Component.translatable("smithing.epos.disassemble"), List.of()));
        }
        if (patch != null && piece.isDamaged()) {
            options.add(new Option("patch", "mend", Component.translatable("smithing.epos.patch"), List.of(new Need(patch.patch(), 1))));
        }
        String metal = metal(piece);
        for (Carving.Carve carve : Carving.of(piece)) {
            options.add(new Option(carve.option(), "carve", carve.result().getHoverName(),
                    carve.needs()));
        }
        if (Unmade.rusty(piece) && Unmade.hasFittings(piece)) {
            options.add(new Option("strip", "remove", Component.translatable("smithing.epos.strip_fittings"), List.of()));
        }
        if (Unmade.isMail(piece)) {
            options.add(new Option("unpick", "cut", Component.translatable("smithing.epos.unpick_mail"), List.of()));
        }
        if (Unmade.rusty(piece) && (Unmade.isPlate(piece) || Unmade.isMail(piece))) {
            return options;
        }
        if (isWire(piece)) {
            options.add(new Option("chains", "cut", Component.translatable("smithing.epos.coil_rings"), List.of()));
        }
        if (isPlate(piece)) {
            var kind = MetalCatalog.byId(metal);
            if (kind != null && kind.kind.armour) {
                options.add(new Option("armor_plate", "rivet", Component.translatable("smithing.epos.make_armor_plate"),
                        List.of(new Need("minecraft:leather", 1), new Need("#epos:nails", 2))));
            }
        } else if (isRings(piece)) {
            options.add(new Option("begin", "weave", Component.translatable("smithing.epos.mail_begin"), List.of(new Need(rings(metal), 3))));
        } else if (isSheet(piece) && woven(piece) < ROWS) {
            options.add(new Option("row", "weave", Component.translatable("smithing.epos.mail_row", woven(piece) + 1, ROWS),
                    List.of(new Need(rings(metal), 4))));
        } else if (isSheet(piece)) {
            options.add(new Option("coif", "garment", Component.translatable("item.epos." + metal + "_mail_coif"), List.of()));
            options.add(new Option("chausses", "garment", Component.translatable("item.epos." + metal + "_mail_chausses"), List.of(new Need(sheet(metal), 1))));
            options.add(new Option("hauberk", "garment", Component.translatable("item.epos." + metal + "_mail_hauberk"), List.of(new Need(sheet(metal), 3))));
        } else if (!ArmorRecipes.from(piece).isEmpty()) {
            for (ArmorRecipes.Recipe recipe : ArmorRecipes.from(piece)) {
                List<Need> needs = new ArrayList<>();
                if (recipe.count() > 1) {
                    needs.add(new Need("epos:" + metal + "_" + recipe.from(), recipe.count() - 1));
                }
                recipe.needs().forEach(need -> needs.add(new Need(of(need, metal), need.count(), need.any())));
                options.add(new Option(recipe.kind(), "garment", Component.translatable("smithing.epos.plate." + recipe.kind()), needs));
            }
        } else if (isPlateArmour(piece)) {
            if (piece.isDamaged()) {
                options.add(new Option("mend_plate", "mend", Component.translatable("smithing.epos.mail_mend_plate"),
                        List.of(new Need("epos:" + metal + "_armor_plate", 1), new Need("#epos:nails", 2))));
            }
        } else if (isGarment(piece)) {
            if (piece.isDamaged()) {
                options.add(new Option("mend", "mend", Component.translatable("smithing.epos.mail_mend"), List.of(new Need(rings(metal), 1))));
            }
        }
        options.addAll(Upgrades.options(piece));
        return options;
    }

    public record Job(Need piece, String kind, List<Need> needs, ItemStack result) {
    }

    public static List<Job> jobs() {
        List<Job> jobs = new ArrayList<>();
        for (Carving.Carve carve : Carving.all()) {
            jobs.add(new Job(new Need(carve.from(), carve.count()), "carve", carve.with(), carve.result()));
        }
        for (var item : BuiltInRegistries.ITEM) {
            ItemStack piece = new ItemStack(item);
            if (!id(piece).startsWith("epos:") || !workable(piece) || Unmade.rusty(piece)) {
                continue;
            }
            String metal = "epos:" + metal(piece) + "_";
            if (isRings(piece)) {
                jobs.add(new Job(new Need(id(piece), 4 * ROWS), "weave", List.of(), new Need(sheet(metal(piece)), 1).icon()));
                continue;
            }
            for (Option option : options(piece)) {
                String made = switch (option.id()) {
                    case "chains", "armor_plate" -> metal + option.id();
                    case "coif", "chausses", "hauberk" -> metal + "mail_" + option.id();
                    default -> WORKS.contains(option.id()) ? metal + option.id() : null;
                };
                if (made != null) {
                    jobs.add(new Job(new Need(id(piece), 1), option.kind(), option.needs(), new Need(made, option.id().equals("chains") ? 3 : 1).icon()));
                }
            }
        }
        return jobs;
    }

    public static Option option(ItemStack piece, String planned) {
        String id = plain(planned);
        for (Option option : options(piece)) {
            if (option.id().equals(id)) {
                return id.equals(planned) ? option : pinned(option, planned.substring(id.length() + 1));
            }
        }
        return null;
    }

    private static Option pinned(Option option, String part) {
        List<Need> needs = new ArrayList<>(option.needs());
        for (int i = 0; i < needs.size(); i++) {
            Need need = needs.get(i);
            if (need.any()) {
                if (ofEveryMetal(need).stream().noneMatch(one -> one.item().equals(part))) {
                    return null;
                }
                needs.set(i, new Need(part, need.count()));
                return new Option(option.id(), option.kind(), option.label(), List.copyOf(needs));
            }
        }
        return null;
    }

    public static Need binding(ItemStack part, String item) {
        return new Need(item.replace(ArmorRecipes.METAL, metal(part)), 1);
    }

    public static List<Need> lying(Stock stock, Need need) {
        return ofEveryMetal(need).stream().map(one -> new Need(one.item(), need.count())).filter(one -> has(stock, one) > 0).toList();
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

    public static List<Need> ofEveryMetal(Need need) {
        MetalCatalog own = MetalCatalog.ofItem(need.item());
        if (!need.any() || own == null) {
            return List.of(need);
        }
        String part = need.item().substring(("epos:" + own.id + "_").length());
        return java.util.Arrays.stream(MetalCatalog.values()).filter(metal -> metal.kind.armour && metal.rustedFrom == null).map(metal -> new Need("epos:" + metal.id + "_" + part, need.count())).toList();
    }

    public static Need chosen(Stock stock, Need need) {
        if (!need.any()) {
            return need;
        }
        List<Need> metals = ofEveryMetal(need);
        ItemStack first = stock.find(stack -> metals.stream().anyMatch(one -> matches(stack, one) && has(stock, one) >= one.count()));
        return first == null ? need : metals.stream().filter(one -> matches(first, one)).findFirst().orElse(need);
    }

    public static int has(Stock stock, Need need) {
        if (need.any()) {
            return ofEveryMetal(need).stream().mapToInt(one -> has(stock, one)).max().orElse(0);
        }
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

    private static String take(Stock stock, Need wanted, Consumer<ItemStack> each) {
        Need found = chosen(stock, wanted);
        Need need = new Need(found.item(), found.count());
        ItemStack first = stock.take(stack -> matches(stack, need), need.count(), each);
        return first == null ? null : id(first);
    }

    static ItemStack extra(String work) {
        ArmorRecipes.Recipe recipe = ArmorRecipes.of(work);
        return recipe == null ? ItemStack.EMPTY : recipe.needs().stream().filter(need -> need.item().startsWith("epos:") && !ArmorRecipes.Recipe.ofMetal(need))
                .findFirst().map(Need::icon).orElse(ItemStack.EMPTY);
    }

    public static boolean isShapedPart(ItemStack stack) {
        return !isArmorPlate(stack) && !ArmorRecipes.from(stack).isEmpty();
    }

    static void waste(Stock stock, ItemStack piece, String id) {
        Option option = option(piece, id);
        if (option != null && !option.needs().isEmpty()) {
            take(stock, new Need(option.needs().getFirst().item(), 1, option.needs().getFirst().any()), used -> { });
        }
    }

    public static ItemStack perform(Player player, Stock stock, ItemStack piece, String planned) {
        Option option = option(piece, planned);
        if (option == null || !can(stock, piece, planned) || !allowed(player, piece, option)) {
            return piece;
        }
        String id = option.id();
        if (id.equals(TAKE_APART)) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                double share = net.picklejar.epos.knowledge.KnowledgeSources.number(server, net.picklejar.epos.knowledge.KnowledgeSources.DISASSEMBLE, piece, "share", 0.6);
                List<ItemStack> parts = partsOf(piece);
                Making.teachParts(server, parts);
                net.picklejar.epos.knowledge.Knowledge.grant(server, Upgrades.learned(piece), net.picklejar.epos.knowledge.KnowledgeSources.DISASSEMBLE);
                net.picklejar.epos.knowledge.KnowledgeSources.fire(server, net.picklejar.epos.knowledge.KnowledgeSources.DISASSEMBLE, piece.copy());
                ItemStack extra = extra(workOf(piece));
                if (!extra.isEmpty()) {
                    parts.add(extra);
                }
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
        if (id.startsWith(OFF)) {
            ItemStack bare = piece.copy();
            takeOff(player, Upgrades.byId(id.substring(OFF.length())), bare);
            return bare;
        }
        String nails = null;
        List<ItemStack> plates = new ArrayList<>(List.of(piece.copyWithCount(1)));
        List<ItemStack> metals = new ArrayList<>(List.of(piece.copyWithCount(1)));
        List<ItemStack> fitted = new ArrayList<>();
        Map<Need, List<ItemStack>> taken = new LinkedHashMap<>();
        for (Need need : option.needs()) {
            String item = take(stock, need, used -> {
                metals.add(used);
                taken.computeIfAbsent(need, key -> new ArrayList<>()).add(used);
                if (need == option.needs().getFirst()) {
                    fitted.add(used);
                }
                if (isArmorPlate(used) || isShapedPart(used)) {
                    plates.add(used);
                }
            });
            nails = need.item().equals("#epos:nails") ? item : nails;
        }
        String metal = metal(piece);
        ItemStack result = piece.copy();
        ArmorRecipes.Recipe recipe = recipe(piece, id);
        if (recipe != null) {
            result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("epos:" + metal + "_" + id)));
            if (plates.stream().anyMatch(part -> part.has(Smithing.QUALITY.get()))) {
                int sum = plates.stream().mapToInt(part -> Quality.of(part) * part.getCount()).sum();
                Quality.set(result, Math.round(sum / (float) plates.stream().mapToInt(ItemStack::getCount).sum()));
            }
            var nailMetal = nails == null ? null : metalOf(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(nails))));
            if (nailMetal != null) {
                result.set(Smithing.NAILS.get(), nailMetal.id);
                if (!nailMetal.kind.armour) {
                    result.set(DataComponents.MAX_DAMAGE, Math.round(result.getMaxDamage() * 0.8F));
                }
            }
            int first = option.needs().size() - recipe.needs().size();
            for (int i = 0; i < recipe.needs().size(); i++) {
                Need need = recipe.needs().get(i);
                List<ItemStack> used = taken.get(option.needs().get(first + i));
                if (ArmorRecipes.Recipe.ofMetal(need) && used != null) {
                    Upgrades.remember(result, ArmorRecipes.Recipe.memory(need), Fitted.of(used));
                }
            }
            float missing = Amounts.missing(metals);
            if (missing > 0 && result.isDamageableItem()) {
                result.setDamageValue(Math.max(result.getDamageValue(), Math.min(result.getMaxDamage() - 1, Math.round(missing * result.getMaxDamage()))));
            }
            return result;
        }
        Carving.Carve carve = Carving.byOption(id);
        if (carve != null) {
            result = carve.result();
            crafted(player, result);
            if (piece.getCount() > 1) {
                player.getInventory().placeItemBackInInventory(piece.copyWithCount(piece.getCount() - 1));
            }
            if (result.getCount() > 1) {
                player.getInventory().placeItemBackInInventory(result.split(result.getCount() - 1));
            }
            return result;
        }
        if ((id.equals("strip") || id.equals("unpick")) && player instanceof net.minecraft.server.level.ServerPlayer server) {
            net.picklejar.epos.knowledge.KnowledgeSources.fire(server, net.picklejar.epos.knowledge.KnowledgeSources.DISASSEMBLE, piece.copy());
        }
        if (id.equals("strip")) {
            return Unmade.strip(piece, player.getInventory()::placeItemBackInInventory, player.getRandom());
        }
        if (id.equals("unpick")) {
            var sheets = Unmade.unpick(piece, player.getRandom());
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                Making.teach(server, sheets);
            }
            for (int i = 1; i < sheets.size(); i++) {
                player.getInventory().placeItemBackInInventory(sheets.get(i));
            }
            return sheets.get(0);
        }
        Upgrades.Upgrade upgrade = Upgrades.byId(id);
        if (upgrade != null) {
            Upgrades.Upgrade old = Upgrades.in(result, upgrade.slot());
            if (old != null) {
                takeOff(player, old, result);
            }
            Upgrades.apply(upgrade, result, fitted);
            return result;
        }
        switch (id) {
            case "armor_plate" -> {
                result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("epos:" + metal + "_" + id)));
                crafted(player, result);
            }
            case "chains" -> result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(rings(metal))), 3);
            case "begin" -> {
                result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(sheet(metal))));
                result.set(Smithing.WOVEN.get(), 1);
            }
            case "row" -> result.set(Smithing.WOVEN.get(), woven(piece) + 1);
            case "coif", "chausses", "hauberk" -> result = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("epos:" + metal + "_mail_" + id)));
            case "patch" -> {
                result = Patching.patched(piece);
                net.picklejar.epos.guide.Guide.did(player, "patched");
            }
            case "mend" -> result.setDamageValue(Math.max(0, piece.getDamageValue() - piece.getMaxDamage() / 4));
            case "mend_plate" -> result.setDamageValue(Math.max(0, piece.getDamageValue() - piece.getMaxDamage() * 2 / 5));
            default -> {
            }
        }
        return result;
    }

    private static void takeOff(Player player, Upgrades.Upgrade upgrade, ItemStack piece) {
        ItemStack part = Upgrades.part(upgrade, piece);
        if (player instanceof net.minecraft.server.level.ServerPlayer server) {
            Making.teachParts(server, List.of(part));
            if (!upgrade.knowledge().isEmpty()) {
                net.picklejar.epos.knowledge.Knowledge.grant(server, List.of(upgrade.knowledge()), net.picklejar.epos.knowledge.KnowledgeSources.DISASSEMBLE);
            }
        }
        Upgrades.takeOff(upgrade, piece);
        player.getInventory().placeItemBackInInventory(part);
    }

    public static void describe(ItemStack stack, Consumer<Component> lines) {
        describeItself(stack, lines);
        Upgrades.describe(stack, lines);
    }

    public static void describeItself(ItemStack stack, Consumer<Component> lines) {
        if (Unmade.burnable(stack) && !Unmade.hasFittings(stack) && Unmade.rusty(stack)) {
            lines.accept(Component.translatable("smithing.epos.salvage_forge").withColor(0x9A7A50));
        } else if (Unmade.hasFittings(stack) && Unmade.rusty(stack)) {
            lines.accept(Component.translatable("smithing.epos.salvage_strip_first").withColor(0x9A7A50));
        }
        if (isSheet(stack) && woven(stack) < ROWS) {
            lines.accept(Component.translatable("smithing.epos.mail_woven", woven(stack), ROWS).withColor(0xA0A0A0));
        }
        if (isPlateArmour(stack)) {
            if (stack.has(Smithing.NAILS.get())) {
                var nails = MetalCatalog.byId(stack.get(Smithing.NAILS.get()));
                lines.accept(Component.translatable("smithing.epos.plate_nails", new ItemStack(BuiltInRegistries.ITEM.getValue(
                        Identifier.parse("epos:" + stack.get(Smithing.NAILS.get()) + "_nails"))).getHoverName()).withColor(0xA0A0A0));
                if (nails != null && !nails.kind.armour) {
                    lines.accept(Component.translatable("smithing.epos.plate_soft_nails").withColor(0x9A7A50));
                }
            }
        }
        Upgrades.describeMixed(stack, lines);
    }
}
