package net.picklejar.epos.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatData;

public final class ModularTools {
    private static final Identifier MODULAR_TOOL = Identifier.fromNamespaceAndPath(Epos.MODID, "modular_tool");
    private static final Map<String, Module> MODULES = new HashMap<>();
    public static java.util.function.Supplier<net.minecraft.world.entity.player.Player> viewer = () -> null;
    private static final Map<String, Module> KEYS = new HashMap<>();
    private static final Map<String, Module> PLAIN = new HashMap<>();
    private static final Map<String, ToolMaterial> MATERIALS = new HashMap<>();
    private static final Map<String, Identifier> FILES = new HashMap<>();

    private ModularTools() {
    }

    public record Module(String item, String slot, String key, String kind, String material, int durability, float speed,
            String style, float damage, int sides, String length, String holds,
            String becomes, List<String> madeWith, boolean retired, String knowledge, float clasp, Pair pair, String look,
            double weight, double volume, double covers) {
    }

    public record Pair(String becomes, String with) {
    }

    public record ToolMaterial(String material, String tier, float speed, int durability, float damage,
            double training, boolean primitive) {
    }

    private static boolean primitive(Module head) {
        return head != null && head.slot().equals(ToolSlots.HEAD) && material(head).primitive();
    }

    static boolean basic(String kind) {
        return MODULES.values().stream().anyMatch(head -> primitive(head) && head.kind().equals(kind));
    }

    private static boolean basic(Module part) {
        return MODULES.values().stream().anyMatch(head -> primitive(head) && head.madeWith().contains(part.item()));
    }

    private static boolean basicLength(String length) {
        return MODULES.values().stream().anyMatch(part -> part.slot().equals(ToolSlots.HANDLE) && part.length().equals(length) && basic(part));
    }

    public static double training(Module head) {
        return material(head).training();
    }

    static void check() {
        ToolCheck.problems(MODULES.values(), FILES, ToolSlots.ids(), HeadKinds.all(), MATERIALS.keySet()).forEach(Epos.LOGGER::warn);
    }

    public static List<Module> modules(String slot) {
        return MODULES.values().stream().filter(module -> module.slot().equals(slot)).toList();
    }

    public static String headKind(ItemStack stack) {
        Module head = isTool(stack) ? moduleIn(stack, ToolSlots.HEAD) : of(stack);
        return head == null || !head.slot().equals(ToolSlots.HEAD) ? null : head.kind();
    }

    private static final String COMBO = "epos:combo/";

    public static String combo(String kind, String length) {
        return COMBO + kind + "/" + length;
    }

    public static Map<String, String> combos() {
        Set<String> lengths = new HashSet<>();
        MODULES.values().stream().filter(module -> module.slot().equals(ToolSlots.HANDLE)).forEach(module -> lengths.add(module.length()));
        Map<String, String> found = new HashMap<>();
        for (String kind : HeadKinds.ids()) {
            lengths.forEach(length -> found.put(combo(kind, length), "epos:arms_and_tools"));
        }
        MODULES.values().stream().map(Module::knowledge).filter(id -> !id.isEmpty()).forEach(id -> found.put(id, "epos:arms_and_tools"));
        return found;
    }

    public static String comboOf(ItemStack tool) {
        Module head = moduleIn(tool, ToolSlots.HEAD);
        Module handle = moduleIn(tool, ToolSlots.HANDLE);
        return head == null || handle == null ? null : combo(head.kind(), handle.length());
    }

    private static boolean knowsAny(net.minecraft.world.entity.player.Player player, java.util.function.Predicate<String> which) {
        return net.picklejar.epos.knowledge.Knowledge.off()
                || net.picklejar.epos.knowledge.Knowledge.known(player).stream().anyMatch(which);
    }

    public static boolean knowsKind(net.minecraft.world.entity.player.Player player, String kind) {
        return basic(kind) || knowsAny(player, id -> id.startsWith(COMBO + kind + "/"));
    }

    public static boolean knowsKind(net.minecraft.world.entity.player.Player player, ItemStack tool) {
        String kind = headKind(tool);
        return kind == null || knowsKind(player, kind);
    }

    static boolean isCombo(String id) {
        return id.startsWith(COMBO);
    }

    static boolean knowsLength(net.minecraft.world.entity.player.Player player, String length) {
        return basicLength(length) || knowsAny(player, id -> id.startsWith(COMBO) && id.endsWith("/" + length));
    }

    private static boolean widened(net.minecraft.world.entity.player.Player player, String slot) {
        ToolSlots.Slot rules = ToolSlots.of(slot);
        return rules != null && !rules.widenedBy().isEmpty() && net.picklejar.epos.knowledge.Knowledge.knows(player, rules.widenedBy());
    }

    private static boolean knowsCombo(net.minecraft.world.entity.player.Player player, Module head, Module handle) {
        if (head == null || handle == null || basic(head.kind()) && basic(handle) || net.picklejar.epos.knowledge.Knowledge.knows(player, combo(head.kind(), handle.length()))) {
            return true;
        }
        return widened(player, ToolSlots.HANDLE) && knowsKind(player, head.kind()) && knowsLength(player, handle.length());
    }

    public static boolean knowsCombo(net.minecraft.world.entity.player.Player player, ItemStack tool) {
        return knowsCombo(player, moduleIn(tool, ToolSlots.HEAD), moduleIn(tool, ToolSlots.HANDLE));
    }

    public static boolean knowsPart(net.minecraft.world.entity.player.Player player, Module module) {
        if (module.knowledge().isEmpty() || basic(module) || net.picklejar.epos.knowledge.Knowledge.knows(player, module.knowledge())) {
            return true;
        }
        if (!widened(player, module.slot())) {
            return false;
        }
        return module.slot().equals(ToolSlots.HANDLE) ? knowsLength(player, module.length())
                : modules(module.slot()).stream().anyMatch(other -> !other.knowledge().isEmpty()
                        && net.picklejar.epos.knowledge.Knowledge.knows(player, other.knowledge()));
    }

    public static boolean takesApart(net.minecraft.world.entity.player.Player player, ItemStack piece) {
        if (!isTool(piece) || headKind(piece) == null || assembly(piece).parts().size() < 2) {
            return false;
        }
        if (!knowsCombo(player, moduleIn(piece, ToolSlots.HEAD), moduleIn(piece, ToolSlots.HANDLE))) {
            return true;
        }
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            Module module = moduleIn(piece, slot.id());
            if (module != null && !knows(player, module)) {
                return true;
            }
        }
        return false;
    }

    public static String knowledge(Module module) {
        return module.knowledge();
    }

    private static boolean knows(net.minecraft.world.entity.player.Player player, Module module) {
        if (!knowsPart(player, module)) {
            return false;
        }
        if (module.slot().equals(ToolSlots.HEAD)) {
            return knowsKind(player, module.kind());
        }
        if (module.slot().equals(ToolSlots.HANDLE)) {
            return knowsLength(player, module.length());
        }
        return true;
    }

    public static boolean knows(net.minecraft.world.entity.player.Player player, ItemStack part) {
        Module module = of(part);
        return module == null || knows(player, module);
    }

    public static boolean knows(net.minecraft.world.entity.player.Player player, ItemStack tool, String slot, ItemStack part) {
        return slot.equals(ToolSlots.PAIR) || isPair(tool) || knows(player, part);
    }

    public static boolean combines(net.minecraft.world.entity.player.Player player, ItemStack tool, String slot, ItemStack part) {
        Module module = of(part);
        if (module == null) {
            return true;
        }
        Module head = slot.equals(ToolSlots.HEAD) ? module : moduleIn(tool, ToolSlots.HEAD);
        Module handle = slot.equals(ToolSlots.HANDLE) ? module : moduleIn(tool, ToolSlots.HANDLE);
        return (head == null || knowsPart(player, head)) && knowsCombo(player, head, handle);
    }

    public static boolean offers(net.minecraft.world.entity.player.Player player, ItemStack tool, String slot, ItemStack part) {
        return !byHand(slot) && knowsKind(player, tool) && fits(tool, slot, part) && knows(player, tool, slot, part) && combines(player, tool, slot, part);
    }

    private static boolean sees(net.minecraft.world.entity.player.Player player, ItemStack tool, String slot, String part) {
        Module module = module(part);
        if (player == null || module == null || isPair(tool)) {
            return true;
        }
        if (!knowsPart(player, module)) {
            return false;
        }
        String combo = comboOf(tool);
        if (combo != null && (slot.equals(ToolSlots.HEAD) || slot.equals(ToolSlots.HANDLE))) {
            return knowsCombo(player, tool);
        }
        return knows(player, module);
    }

    private static Component unknown(String part) {
        Module module = module(part);
        var line = Component.translatable("smithing.epos.unknown_part");
        String key = "smithing.epos.metal." + (module == null ? "" : module.material());
        if (net.minecraft.locale.Language.getInstance().has(key)) {
            line.append(" (").append(Component.translatable(key)).append(")");
        }
        return line.withColor(0xA0A0A0);
    }

    public static final String BLOW = "blow";
    public static final String GUARD = "guard";
    public static final String SHOT = "shot";
    private static final float PART_LIFE = 6;
    private static final float UNKNOWN_LIFE = 180;
    private static String strain = BLOW;

    public static void under(String kind, Runnable act) {
        String before = strain;
        strain = kind;
        try {
            act.run();
        } finally {
            strain = before;
        }
    }

    public static float partWear(ItemStack tool, String slot) {
        return tool.getOrDefault(Smithing.PART_WEAR.get(), Map.<String, Float>of()).getOrDefault(slot, 0F);
    }

    private static void partWear(ItemStack tool, String slot, float wear) {
        Map<String, Float> all = new HashMap<>(tool.getOrDefault(Smithing.PART_WEAR.get(), Map.of()));
        if (wear > 0) {
            all.put(slot, wear);
        } else {
            all.remove(slot);
        }
        if (all.isEmpty()) {
            tool.remove(Smithing.PART_WEAR.get());
        } else {
            tool.set(Smithing.PART_WEAR.get(), Map.copyOf(all));
        }
    }

    public static float weakest(ItemStack tool) {
        float worn = tool.isDamageableItem() ? (float) tool.getDamageValue() / tool.getMaxDamage() : 0;
        for (float part : tool.getOrDefault(Smithing.PART_WEAR.get(), Map.<String, Float>of()).values()) {
            worn = Math.max(worn, part);
        }
        return 1 - worn;
    }

    static float life(Module part) {
        ToolMaterial material = MATERIALS.get(part.material());
        boolean head = part.slot().equals(ToolSlots.HEAD);
        if (!head && part.durability() != 0) {
            return part.durability() * PART_LIFE;
        }
        if (material == null && !head) {
            return UNKNOWN_LIFE;
        }
        return (head ? material(part) : material).durability() * (float) Math.pow(Math.max(1, Heft.volume(part)) / 9, 0.25) + part.durability();
    }

    public static Module of(ItemStack stack) {
        return stack.isEmpty() ? null : MODULES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    private static Assembly assembly(ItemStack tool) {
        Assembly assembly = tool.get(Smithing.ASSEMBLY.get());
        if (assembly != null) {
            return assembly;
        }
        Module base = plain(tool);
        return base == null ? Assembly.EMPTY : base.pair() == null ? standard(base) : couple(base);
    }

    private static Module plain(ItemStack stack) {
        return PLAIN.isEmpty() ? null : PLAIN.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    private static Assembly couple(Module half) {
        Assembly.Part part = new Assembly.Part(half.item(), -1);
        return Assembly.EMPTY.with(ToolSlots.HANDLE, part).with(ToolSlots.PAIR, part)
                .with(ToolSlots.BINDING, new Assembly.Part(half.pair().with(), -1));
    }

    public static boolean isPair(ItemStack tool) {
        return in(tool, ToolSlots.PAIR) != null;
    }

    private static Assembly standard(Module head) {
        Assembly assembly = Assembly.EMPTY.with(ToolSlots.HEAD, new Assembly.Part(head.item(), -1));
        for (String item : head.madeWith()) {
            Module part = module(item);
            if (part != null) {
                assembly = assembly.with(part.slot(), new Assembly.Part(part.item(), -1));
            }
        }
        return assembly;
    }

    private static void migrate(ItemStack tool) {
        if (!tool.has(Smithing.ASSEMBLY.get())) {
            set(tool, assembly(tool));
        }
    }

    private static void set(ItemStack tool, Assembly assembly) {
        tool.set(Smithing.ASSEMBLY.get(), assembly);
    }

    private static void put(ItemStack tool, String slot, ItemStack part) {
        Module module = of(part);
        if (module == null || tool.isEmpty()) {
            return;
        }
        set(tool, assembly(tool).with(slot, new Assembly.Part(module.item(), part.has(Smithing.QUALITY.get()) ? Quality.of(part) : -1)));
        if (!slot.equals(ToolSlots.HEAD)) {
            partWear(tool, slot, part.getOrDefault(Smithing.WEAR.get(), 0F));
        }
    }

    public static String in(ItemStack tool, String slot) {
        Assembly.Part part = assembly(tool).get(slot);
        return part == null ? null : part.item();
    }

    static Module moduleIn(ItemStack tool, String slot) {
        String item = in(tool, slot);
        return item == null ? null : module(item);
    }

    public static String keyIn(ItemStack tool, String slot) {
        Module module = moduleIn(tool, slot);
        return module == null ? null : slot.equals(ToolSlots.PAIR) ? module.key() + "_" + slot : module.key();
    }

    public static Module module(String item) {
        Module module = MODULES.get(item);
        return module != null ? module : byKey(item);
    }

    private static Module byKey(String key) {
        return KEYS.get(key);
    }

    public static Component name(String item) {
        Module module = item == null ? null : module(item);
        if (module == null) {
            return Component.translatable("module.epos." + item);
        }
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(module.item()))).getHoverName();
    }

    public static List<Module> heads(String kind) {
        return heads(kind, "common");
    }

    public static List<Module> heads(String kind, String style) {
        List<Module> found = new ArrayList<>();
        for (Module module : MODULES.values()) {
            if (module.slot().equals("head") && module.kind().equals(kind) && module.style().equals(style)) {
                found.add(module);
            }
        }
        return found;
    }

    private static ToolSlots.Slot slotOf(Module module) {
        return module == null ? null : ToolSlots.of(module.slot());
    }

    public static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof Assembled || plain(stack) != null;
    }

    public static boolean workable(ItemStack stack) {
        Module module = of(stack);
        return TongsItem.held(stack).isEmpty() && (isTool(stack) || slotOf(module) != null && slotOf(module).starts());
    }

    public static List<String> tabKinds(Item item) {
        if (item instanceof net.minecraft.world.item.SpawnEggItem) {
            return List.of("epos:spawn_egg");
        }
        Module part = MODULES.get(BuiltInRegistries.ITEM.getKey(item).toString());
        if (part == null || part.slot().equals(ToolSlots.BINDING)) {
            return List.of();
        }
        if (part.slot().equals(ToolSlots.HEAD)) {
            return List.of("part:" + part.kind(), isWeapon(part.kind()) ? "part:weapon" : "part:tool");
        }
        if (part.slot().equals(ToolSlots.HANDLE) && HeadKinds.all().stream().anyMatch(kind -> kind.shoots() && kind.handle().equals(part.length()))) {
            return List.of("part:stock");
        }
        return List.of("part:" + part.slot(), "part:tool");
    }

    public static boolean isBlade(String kind) {
        return HeadKinds.of(kind).blade();
    }

    public static String handleLength(String kind) {
        return HeadKinds.of(kind).handle();
    }

    public static boolean isWeapon(String kind) {
        return HeadKinds.of(kind).weapon();
    }

    private static boolean holds(String holds, String kind) {
        return HeadKinds.fits(holds, HeadKinds.of(kind).holds());
    }

    public static ItemStack asTool(ItemStack stack) {
        if (isTool(stack)) {
            migrate(stack);
            return stack;
        }
        Module module = of(stack);
        if (module == null) {
            return ItemStack.EMPTY;
        }
        ItemStack tool = new ItemStack(BuiltInRegistries.ITEM.getValue(MODULAR_TOOL));
        put(tool, module.slot(), stack);
        if (stack.has(Smithing.WEAR.get())) {
            tool.set(Smithing.WEAR.get(), stack.get(Smithing.WEAR.get()));
        }
        Edge.set(tool, Edge.of(stack));
        counted(stack, tool);
        rebuild(tool);
        tool.set(DataComponents.ITEM_MODEL, look(tool));
        return tool;
    }

    private static Identifier look(ItemStack tool) {
        Module head = moduleIn(tool, ToolSlots.HEAD);
        Module handle = moduleIn(tool, ToolSlots.HANDLE);
        return HeadKinds.all().stream().filter(kind -> kind.shoots()
                && (head != null ? kind.id().equals(head.kind()) : handle != null && kind.handle().equals(handle.length())))
                .map(kind -> Identifier.parse(kind.item())).findFirst().orElse(MODULAR_TOOL);
    }

    static HeadKinds.Kind shooter(ItemStack tool) {
        Module head = isTool(tool) ? moduleIn(tool, ToolSlots.HEAD) : null;
        HeadKinds.Kind kind = head == null ? null : HeadKinds.of(head.kind());
        return kind != null && kind.shoots() ? kind : null;
    }

    public static boolean shoots(ItemStack tool) {
        return shooter(tool) != null;
    }

    private static boolean bare(Module head) {
        return head != null && HeadKinds.of(head.kind()).bare();
    }

    private static boolean seats(Module handle, Module head) {
        HeadKinds.Kind kind = HeadKinds.of(head.kind());
        return !kind.bare() && (handle.length().equals(kind.handle()) || !kind.shoots() && HeadKinds.all().stream().noneMatch(other -> other.shoots() && other.handle().equals(handle.length())));
    }

    static void counted(ItemStack from, ItemStack to) {
        if (from.has(Smithing.COUNTED.get()) && headKind(to) != null) {
            to.set(Smithing.COUNTED.get(), true);
        }
    }

    public static ItemStack collapse(ItemStack tool) {
        if (!isTool(tool)) {
            return tool;
        }
        String only = null;
        for (String slot : assembly(tool).parts().keySet()) {
            if (only != null) {
                return tool;
            }
            only = slot;
        }
        if (only == null) {
            return ItemStack.EMPTY;
        }
        ItemStack part = partOf(tool, only);
        return part.isEmpty() ? tool : part;
    }

    public static boolean fits(String slot, ItemStack part) {
        Module module = of(part);
        return module != null && (slot.equals(ToolSlots.PAIR) ? module.pair() != null : module.slot().equals(slot));
    }

    public static boolean fits(ItemStack tool, String slot, ItemStack part) {
        if (!fits(slot, part) || !open(tool, slot) || Edge.broken(part) || Edge.broken(tool) && !slot.equals(ToolSlots.HEAD)) {
            return false;
        }
        Module module = of(part);
        if (slot.equals(ToolSlots.PAIR)) {
            return module.item().equals(in(tool, ToolSlots.HANDLE));
        }
        if (slot.equals(ToolSlots.BINDING) && isPair(tool)) {
            return module.clasp() > 0;
        }
        if (!slot.equals(ToolSlots.HEAD)) {
            Module head = moduleIn(tool, ToolSlots.HEAD);
            return head == null || holds(module.holds(), head.kind()) && (!slot.equals(ToolSlots.HANDLE) || seats(module, head));
        }
        Module grip = moduleIn(tool, ToolSlots.HANDLE);
        if (grip != null && !seats(grip, module)) {
            return false;
        }
        for (String other : assembly(tool).parts().keySet()) {
            Module there = other.equals(slot) ? null : moduleIn(tool, other);
            if (there != null && !holds(there.holds(), module.kind())) {
                return false;
            }
        }
        return true;
    }

    public static boolean shut(ItemStack tool, String slot) {
        ToolSlots.Slot rules = ToolSlots.of(slot);
        Module head = moduleIn(tool, ToolSlots.HEAD);
        return rules == null || rules.unless().stream().anyMatch(other -> in(tool, other) != null)
                || !rules.suits(head == null ? null : head.kind()) || slot.equals(ToolSlots.HANDLE) && bare(head);
    }

    public static boolean open(ItemStack tool, String slot) {
        ToolSlots.Slot rules = ToolSlots.of(slot);
        if (shut(tool, slot)) {
            return false;
        }
        if (!rules.any().isEmpty() && rules.any().stream().allMatch(need -> in(tool, need) == null)) {
            return false;
        }
        if (slot.equals(ToolSlots.PAIR)) {
            Module half = moduleIn(tool, ToolSlots.HANDLE);
            return half != null && half.pair() != null && (!isPair(tool) || half.item().equals(in(tool, slot)));
        }
        for (String need : rules.needs()) {
            if (in(tool, need) == null && !(need.equals(ToolSlots.HANDLE) && bare(moduleIn(tool, ToolSlots.HEAD)))) {
                return false;
            }
        }
        if (rules.blade()) {
            Module head = moduleIn(tool, ToolSlots.HEAD);
            if (head == null || !isBlade(head.kind())) {
                return false;
            }
        }
        if (!rules.handleLengths().isEmpty()) {
            Module handle = moduleIn(tool, ToolSlots.HANDLE);
            return handle != null && rules.handleLengths().contains(handle.length());
        }
        return true;
    }

    private static void dropLoose(ItemStack tool, Consumer<ItemStack> old) {
        boolean again = true;
        while (again) {
            again = false;
            for (ToolSlots.Slot slot : ToolSlots.all()) {
                if (in(tool, slot.id()) != null && !open(tool, slot.id())) {
                    old.accept(partOf(tool, slot.id()));
                    set(tool, assembly(tool).with(slot.id(), null));
                    partWear(tool, slot.id(), 0);
                    again = true;
                }
            }
        }
    }

    public static boolean byHand(String slot) {
        ToolSlots.Slot rules = ToolSlots.of(slot);
        return rules != null && rules.byHand();
    }

    public static String closedWhy(String slot) {
        ToolSlots.Slot rules = ToolSlots.of(slot);
        return rules == null ? "smithing.epos.closed_" + slot : rules.lang("closed");
    }

    public static ItemStack install(ItemStack tool, String slot, ItemStack part, Consumer<ItemStack> old) {
        ItemStack result = tool.copy();
        if (in(result, slot) != null) {
            result = remove(result, slot, old);
        }
        if (slot.equals(ToolSlots.HEAD)) {
            result.remove(Smithing.WEAR.get());
        }
        put(result, slot, part);
        dropLoose(result, old);
        rebuild(result);
        if (carriesWear(result, slot)) {
            wearFrom(result, part);
        }
        if (slot.equals("head")) {
            counted(part, result);
            Edge.set(result, Edge.of(part));
        }
        return settle(result);
    }

    private static boolean carriesWear(ItemStack tool, String slot) {
        return slot.equals(ToolSlots.HEAD) || in(tool, ToolSlots.HEAD) == null && (slot.equals(ToolSlots.HANDLE) || slot.equals(ToolSlots.PAIR));
    }

    private static float worn(ItemStack tool) {
        return tool.has(DataComponents.MAX_DAMAGE) && tool.getDamageValue() > 0 ? (float) tool.getDamageValue() / tool.getMaxDamage()
                : tool.getOrDefault(Smithing.WEAR.get(), 0F);
    }

    private static float kindSpeed(String kind) {
        return HeadKinds.of(kind).speed();
    }

    private static float kindBlow(String kind) {
        return HeadKinds.of(kind).blow();
    }

    private static double swing(ItemStack tool) {
        double speed = Heft.speed(tool);
        return Math.clamp(1.35 * speed * speed, 0.5, 3) - 4;
    }

    public static String shape(ItemStack tool) {
        Module head = moduleIn(tool, ToolSlots.HEAD);
        return head == null ? null : head.style().equals("common") ? head.kind() : head.kind() + "_" + head.style();
    }

    static double usualVolume(String kind) {
        return MODULES.values().stream().filter(part -> part.slot().equals(ToolSlots.HEAD) && part.kind().equals(kind) && !part.retired())
                .mapToDouble(part -> part.volume() > 0 ? part.volume() : Amounts.base(part.item())).max().orElse(0);
    }

    public static boolean axeHead(ItemStack stack) {
        String item = in(asTool(stack), "head");
        Module head = item == null ? null : module(item);
        return head != null && axeLike(head.kind());
    }

    public static boolean axeLike(String kind) {
        return HeadKinds.of(kind).mines().equals("axe");
    }

    public static boolean isHammer(ItemStack stack) {
        if (!isTool(stack) || in(stack, "handle") == null) {
            return false;
        }
        Module head = moduleIn(stack, "head");
        return head != null && HeadKinds.of(head.kind()).hammer();
    }

    public static ItemStack remove(ItemStack tool, String slot, Consumer<ItemStack> old) {
        ItemStack result = tool.copy();
        if (in(result, slot) == null) {
            return result;
        }
        old.accept(partOf(result, slot));
        float worn = isPair(result) ? worn(result) : 0;
        if (slot.equals(ToolSlots.HEAD)) {
            result.remove(Smithing.COUNTED.get());
            result.remove(Smithing.EDGE.get());
        }
        set(result, assembly(result).with(slot, null));
        partWear(result, slot, 0);
        dropLoose(result, old);
        rebuild(result);
        if (worn > 0) {
            result.set(Smithing.WEAR.get(), worn);
        }
        return settle(result);
    }

    private static ItemStack partOf(ItemStack tool, String slot) {
        Module module = moduleIn(tool, slot);
        if (module == null) {
            return ItemStack.EMPTY;
        }
        ItemStack part = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(module.item())));
        int quality = partQuality(tool, slot);
        if (quality >= 0) {
            Quality.set(part, quality);
        } else if (slot.equals("head")) {
            Quality.set(part, Quality.of(tool));
        }
        float worn = Math.max(carriesWear(tool, slot) ? worn(tool) : 0, slot.equals(ToolSlots.HEAD) ? 0 : Math.round(partWear(tool, slot) * 20) / 20F);
        if (worn > 0) {
            part.set(Smithing.WEAR.get(), worn);
        }
        if (slot.equals(ToolSlots.HEAD)) {
            counted(tool, part);
            Edge.set(part, Edge.of(tool));
        }
        return part;
    }

    static List<ItemStack> snapped(ItemStack tool) {
        List<ItemStack> left = new ArrayList<>();
        for (String slot : assembly(tool).parts().keySet()) {
            if (carriesWear(tool, slot) && !(slot.equals(ToolSlots.HEAD) && Metals.of(net.picklejar.epos.combat.WeaponWear.metalPart(tool)) != null)) {
                continue;
            }
            ItemStack part = partOf(tool, slot);
            if (slot.equals(ToolSlots.HEAD)) {
                part.set(Smithing.WEAR.get(), 1.0F);
                if (Edge.has(part)) {
                    Edge.set(part, 0);
                }
            }
            if (!part.isEmpty()) {
                left.add(part);
            }
        }
        return left;
    }

    public static int partQuality(ItemStack tool, String slot) {
        Assembly.Part part = assembly(tool).get(slot);
        return part == null ? -1 : part.quality();
    }

    private static void wearFrom(ItemStack tool, ItemStack part) {
        Float wear = part.get(Smithing.WEAR.get());
        if (wear != null && tool.has(DataComponents.MAX_DAMAGE)) {
            tool.setDamageValue(Math.max(tool.getDamageValue(), Math.min(tool.getMaxDamage() - 1, Math.round(wear * tool.getMaxDamage()))));
        } else if (wear != null) {
            tool.set(Smithing.WEAR.get(), Math.max(wear, tool.getOrDefault(Smithing.WEAR.get(), 0.0F)));
        }
    }

    public static boolean throwable(ItemStack tool) {
        Module head = isTool(tool) ? moduleIn(tool, ToolSlots.HEAD) : null;
        return head != null && in(tool, ToolSlots.HANDLE) != null && HeadKinds.of(head.kind()).throwable();
    }

    public static boolean isPole(ItemStack tool) {
        Module handle = moduleIn(tool, "handle");
        return handle != null && handle.length().equals("long");
    }

    public static boolean isBlade(ItemStack tool) {
        Module head = moduleIn(tool, ToolSlots.HEAD);
        return head != null && HeadKinds.of(head.kind()).blade();
    }

    public static ItemStack ownLook(ItemStack tool, String slot) {
        Module part = moduleIn(tool, slot);
        if (part == null || part.look().isEmpty() && part.item().startsWith(Epos.MODID + ":")) {
            return ItemStack.EMPTY;
        }
        ItemStack look = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(part.item())));
        if (!part.look().isEmpty()) {
            look.set(DataComponents.ITEM_MODEL, Identifier.parse(part.look()));
        }
        return look;
    }

    public static boolean finished(ItemStack tool) {
        Module head = moduleIn(tool, ToolSlots.HEAD);
        if (head == null && !isPair(tool) || in(tool, ToolSlots.HANDLE) == null && !bare(head)) {
            return false;
        }
        if (SimpleSmithing.on() && !isPair(tool) && shooter(tool) == null) {
            return true;
        }
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            if (slot.required() && !slot.byHand() && in(tool, slot.id()) == null && open(tool, slot.id())) {
                return false;
            }
        }
        return true;
    }

    static ItemStack whole(ItemStack part) {
        return settle(asTool(part));
    }

    private static ItemStack settle(ItemStack tool) {
        if (isPair(tool) && finished(tool)) {
            Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(moduleIn(tool, ToolSlots.HANDLE).pair().becomes()));
            ItemStack settled = tool.is(item) ? tool : tool.transmuteCopy(item, 1);
            settled.set(DataComponents.ITEM_MODEL, item.components().get(DataComponents.ITEM_MODEL));
            return settled;
        }
        Module head = moduleIn(tool, ToolSlots.HEAD);
        HeadKinds.Kind shoots = shooter(tool);
        if (shoots != null || head == null) {
            Item item = BuiltInRegistries.ITEM.getValue(shoots != null && finished(tool) ? Identifier.parse(shoots.item()) : MODULAR_TOOL);
            ItemStack settled = tool.is(item) ? tool : tool.transmuteCopy(item, 1);
            settled.set(DataComponents.ITEM_MODEL, look(settled));
            return settled;
        }
        Identifier own = head == null || head.becomes().isEmpty() || !finished(tool) || !usualLength(tool, head) ? null : Identifier.tryParse(head.becomes());
        Item item = own != null && BuiltInRegistries.ITEM.containsKey(own) ? BuiltInRegistries.ITEM.getValue(own)
                : BuiltInRegistries.ITEM.getValue(MODULAR_TOOL);
        ItemStack settled = tool.is(item) ? tool : tool.transmuteCopy(item, 1);
        boolean usual = own == null || items(assembly(tool)).equals(items(standard(head)));
        settled.set(DataComponents.ITEM_MODEL, usual ? item.components().get(DataComponents.ITEM_MODEL) : MODULAR_TOOL);
        return settled;
    }

    private static boolean usualLength(ItemStack tool, Module head) {
        for (String item : head.madeWith()) {
            Module part = module(item);
            if (part != null && part.slot().equals(ToolSlots.HANDLE)) {
                return part.length().equals(moduleIn(tool, ToolSlots.HANDLE).length());
            }
        }
        return !isPole(tool);
    }

    private static Set<String> items(Assembly assembly) {
        Set<String> items = new HashSet<>();
        assembly.parts().values().forEach(part -> items.add(part.item()));
        return items;
    }

    public record Stats(int durability, float speed, float damage) {
    }

    private static ToolMaterial material(Module head) {
        return MATERIALS.getOrDefault(head.material(), new ToolMaterial("", "stone", 4, 131, 1, -1, false));
    }

    public static Stats stats(ItemStack tool) {
        Module head = moduleIn(tool, "head");
        Module handle = moduleIn(tool, "handle");
        if (shooter(tool) != null) {
            return finished(tool) ? shooting(tool, head) : null;
        }
        if (head == null || handle == null) {
            return null;
        }
        float headFactor = factorIn(tool, ToolSlots.HEAD);
        float gripFactor = factorIn(tool, ToolSlots.HANDLE);
        ToolMaterial metal = material(head);
        float speed = metal.speed() * head.speed() * kindSpeed(head.kind()) * Quality.effect("speed", headFactor)
                * eased(handle.speed(), Quality.effect("speed", gripFactor));
        float durability = life(head) * Quality.effect("durability", headFactor);
        float damage = (metal.damage() + head.damage() + kindBlow(head.kind()) * Heft.blow(tool, head)) * Quality.effect("damage", headFactor) + handle.damage();
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            Module extra = slot.id().equals(ToolSlots.HEAD) || slot.id().equals(ToolSlots.HANDLE) ? null : moduleIn(tool, slot.id());
            if (extra != null) {
                float own = factorIn(tool, slot.id());
                damage += extra.damage();
                speed *= eased(extra.speed(), Quality.effect("speed", own));
            }
        }
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            ToolSlots.Factors factors = !SimpleSmithing.on() && in(tool, slot.id()) == null && open(tool, slot.id()) ? slot.missing() : null;
            if (factors != null) {
                durability *= factors.durability();
                damage *= factors.damage();
                speed *= factors.speed();
            }
        }
        return new Stats(Math.max(1, Math.round(durability)), speed, metal.training() >= 0 ? 0 : Math.max(0.5F, damage));
    }

    private static Stats shooting(ItemStack tool, Module head) {
        HeadKinds.Kind kind = HeadKinds.of(head.kind());
        ToolMaterial limbs = material(head);
        float own = factorIn(tool, ToolSlots.HEAD);
        float power = kind.blow() * (1 + 0.1F * limbs.damage()) * Quality.effect("damage", own) + head.damage();
        float speed = kind.speed() * head.speed() / (1 + 0.08F * Math.max(0, limbs.damage()));
        float durability = (limbs.durability() + head.durability()) * Quality.effect("durability", own);
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            Module part = slot.id().equals(ToolSlots.HEAD) ? null : moduleIn(tool, slot.id());
            if (part != null) {
                power += part.damage();
                speed *= eased(part.speed(), Quality.effect("speed", factorIn(tool, slot.id())));
            }
        }
        return new Stats(Math.max(1, Math.round(durability)), Math.max(0.3F, speed), Math.max(0.3F, power));
    }

    public static float partFactor(ItemStack tool, String slot) {
        return factorIn(tool, slot);
    }

    private static float factorIn(ItemStack tool, String slot) {
        int quality = partQuality(tool, slot);
        if (quality < 0 && slot.equals(ToolSlots.HEAD) && tool.has(Smithing.QUALITY.get())) {
            quality = Quality.of(tool);
        }
        return quality < 0 ? 1F : Quality.factor(quality);
    }

    private static float eased(float base, float effect) {
        return base < 1 ? 1 - (1 - base) / effect : base * effect;
    }

    public static int pairDurability(ItemStack tool) {
        Module binding = moduleIn(tool, ToolSlots.BINDING);
        if (!isPair(tool) || binding == null) {
            return 0;
        }
        float halves = 0;
        for (String slot : List.of(ToolSlots.HANDLE, ToolSlots.PAIR)) {
            halves += moduleIn(tool, slot).durability() * Quality.effect("durability", factorIn(tool, slot));
        }
        return Math.max(1, Math.round(halves * binding.clasp() * Quality.effect("durability", factorIn(tool, ToolSlots.BINDING))));
    }

    private static TagKey<Block> incorrectFor(String tier) {
        Identifier tag = tier.contains(":") ? Identifier.parse(tier.replace("#", "")) : Identifier.withDefaultNamespace("incorrect_for_" + tier + "_tool");
        return TagKey.create(net.minecraft.core.registries.Registries.BLOCK, tag);
    }

    public static void rebuild(ItemStack tool) {
        migrate(tool);
        int headQuality = partQuality(tool, ToolSlots.HEAD);
        if (headQuality >= 0) {
            Quality.set(tool, headQuality);
        }
        Stats stats = stats(tool);
        int held = pairDurability(tool);
        if (held > 0) {
            float worn = worn(tool);
            tool.remove(Smithing.WEAR.get());
            tool.set(DataComponents.MAX_DAMAGE, held);
            tool.set(DataComponents.DAMAGE, Math.min(held - 1, Math.round(worn * held)));
            return;
        }
        if (stats == null) {
            if (in(tool, ToolSlots.HEAD) != null && tool.has(DataComponents.MAX_DAMAGE) && tool.getDamageValue() > 0) {
                tool.set(Smithing.WEAR.get(), (float) tool.getDamageValue() / tool.getMaxDamage());
            }
            tool.remove(DataComponents.TOOL);
            tool.remove(DataComponents.MAX_DAMAGE);
            tool.remove(DataComponents.DAMAGE);
            tool.remove(DataComponents.ATTRIBUTE_MODIFIERS);
            return;
        }
        Module head = moduleIn(tool, "head");
        float worn = tool.has(DataComponents.MAX_DAMAGE) ? (float) tool.getDamageValue() / tool.getMaxDamage() : 0;
        if (shooter(tool) != null) {
            worn = Math.max(worn, tool.getOrDefault(Smithing.WEAR.get(), 0F));
            tool.remove(Smithing.WEAR.get());
            tool.set(DataComponents.MAX_DAMAGE, stats.durability());
            tool.set(DataComponents.DAMAGE, Math.min(stats.durability() - 1, Math.round(worn * stats.durability())));
            return;
        }
        List<Tool.Rule> rules = new ArrayList<>();
        if (!isWeapon(head.kind())) {
            String kind = HeadKinds.of(head.kind()).mines();
            TagKey<Block> mines = TagKey.create(net.minecraft.core.registries.Registries.BLOCK, kind.contains(":")
                    ? Identifier.parse(kind.replace("#", "")) : Identifier.withDefaultNamespace("mineable/" + kind));
            rules.add(Tool.Rule.deniesDrops(BuiltInRegistries.BLOCK.getOrThrow(incorrectFor(material(head).tier()))));
            rules.add(Tool.Rule.minesAndDrops(BuiltInRegistries.BLOCK.getOrThrow(mines), stats.speed()));
        }
        tool.set(DataComponents.TOOL, new Tool(rules, 1.0F, 1, true));
        tool.set(DataComponents.MAX_DAMAGE, stats.durability());
        Float headWear = tool.get(Smithing.WEAR.get());
        if (headWear != null) {
            worn = Math.max(worn, headWear);
            tool.remove(Smithing.WEAR.get());
        }
        tool.set(DataComponents.DAMAGE, Math.min(stats.durability() - 1, Math.round(worn * stats.durability())));
        tool.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, stats.damage(), AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, swing(tool), AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build());
    }

    static int wear(Item item, ItemStack stack, int amount, net.minecraft.world.entity.@org.jspecify.annotations.Nullable LivingEntity owner,
            Consumer<Item> onBroken) {
        if (amount <= 0 || owner == null || owner.hasInfiniteMaterials() || !stack.isDamageableItem()) {
            return amount;
        }
        if (!isPair(stack) && headKind(stack) != null) {
            String kind = strain.equals(BLOW) && shooter(stack) != null ? SHOT : strain;
            if (strained(stack, amount, kind, owner)) {
                return 0;
            }
            amount = rounded(amount * ToolSlots.of(ToolSlots.HEAD).wears(kind), owner.getRandom());
            if (owner instanceof net.minecraft.world.entity.player.Player) {
                Edge.dull(stack, amount);
            }
            if (Metals.of(net.picklejar.epos.combat.WeaponWear.metalPart(stack)) != null && shooter(stack) == null) {
                return Math.clamp(stack.getMaxDamage() - 1 - stack.getDamageValue(), 0, amount);
            }
        }
        if (stack.getDamageValue() + amount < stack.getMaxDamage()) {
            return amount;
        }
        snapped(stack).forEach(part -> give(owner, part));
        stack.shrink(1);
        onBroken.accept(item);
        return 0;
    }

    private static int rounded(float points, net.minecraft.util.RandomSource random) {
        int whole = (int) points;
        return random.nextFloat() < points - whole ? whole + 1 : whole;
    }

    private static boolean strained(ItemStack stack, int amount, String kind, net.minecraft.world.entity.LivingEntity owner) {
        List<String> gone = new ArrayList<>();
        for (String slot : assembly(stack).parts().keySet()) {
            Module part = moduleIn(stack, slot);
            ToolSlots.Slot rules = ToolSlots.of(slot);
            if (slot.equals(ToolSlots.HEAD) || part == null || rules == null || rules.wears(kind) <= 0) {
                continue;
            }
            float points = amount * rules.wears(kind) * (0.8F + 0.4F * owner.getRandom().nextFloat());
            float wear = partWear(stack, slot) + points / (life(part) * Quality.effect("durability", factorIn(stack, slot)));
            partWear(stack, slot, Math.min(1, wear));
            if (wear >= 1) {
                gone.add(slot);
            }
        }
        EquipmentSlot hand = owner.getMainHandItem() == stack ? EquipmentSlot.MAINHAND : owner.getOffhandItem() == stack ? EquipmentSlot.OFFHAND : null;
        if (gone.isEmpty() || hand == null) {
            return false;
        }
        ItemStack rest = stack;
        for (String slot : gone) {
            if (in(rest, slot) == null) {
                continue;
            }
            Component name = name(in(rest, slot));
            String item = in(rest, slot);
            rest = remove(rest, slot, part -> {
                if (!BuiltInRegistries.ITEM.getKey(part.getItem()).toString().equals(item) || MailWork.metalOf(part) != null) {
                    give(owner, part);
                }
            });
            if (owner instanceof net.minecraft.world.entity.player.Player player) {
                player.sendOverlayMessage(Component.translatable("smithing.epos.part_broke", name));
            }
        }
        owner.setItemSlot(hand, collapse(rest));
        owner.level().playSound(null, owner.blockPosition(), SoundEvents.ITEM_BREAK.value(), owner.getSoundSource(), 0.8F, 0.9F);
        return true;
    }

    private static void give(net.minecraft.world.entity.LivingEntity owner, ItemStack part) {
        if (owner instanceof net.minecraft.world.entity.player.Player player) {
            player.getInventory().placeItemBackInInventory(part);
        } else if (owner.level() instanceof ServerLevel level) {
            owner.spawnAtLocation(level, part);
        }
    }

    static Component nameOf(ItemStack stack) {
        Module head = moduleIn(stack, "head");
        if (isPair(stack)) {
            return Component.translatable("item.epos.modular_tool.pair");
        }
        if (head == null) {
            return Component.translatable(in(stack, "handle") != null ? "item.epos.modular_tool.bare_handle" : "item.epos.modular_tool.unfinished");
        }
        String shape = head.kind();
        if (shooter(stack) != null ? !finished(stack) || !Stringing.strung(stack) : in(stack, "handle") == null) {
            return Component.translatable("item.epos.modular_tool.head." + shape);
        }
        Component name;
        if (isPole(stack)) {
            name = head.style().equals("common") ? Component.translatable("item.epos.modular_tool.pole." + shape)
                    : Component.translatableWithFallback("item.epos.modular_tool.pole." + head.style() + "." + shape,
                            Component.translatable("item.epos.modular_tool.pole." + shape).getString());
        } else {
            name = head.style().equals("common") ? Component.translatable("item.epos.modular_tool." + shape)
                    : Component.translatableWithFallback("item.epos.modular_tool." + head.style() + "." + shape,
                            Component.translatable("item.epos.modular_tool." + shape).getString());
        }
        return name;
    }

    public interface Assembled {
    }

    static int barWidth(ItemStack stack) {
        return Math.clamp(Math.round(13 * weakest(stack)), 0, 13);
    }

    static int barColor(ItemStack stack) {
        return net.minecraft.util.Mth.hsvToRgb(weakest(stack) / 3, 1, 1);
    }

    public static class ModularToolItem extends Item implements Assembled {
        public ModularToolItem(Item.Properties properties) {
            super(properties.stacksTo(1));
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
            super.inventoryTick(stack, level, owner, slot);
            migrate(stack);
        }

        @Override
        public <T extends net.minecraft.world.entity.LivingEntity> int damageItem(ItemStack stack, int amount,
                @org.jspecify.annotations.Nullable T owner, Consumer<Item> onBroken) {
            return wear(this, stack, amount, owner, onBroken);
        }

        private static ItemAbility ability(ItemStack stack) {
            Module head = moduleIn(stack, "head");
            if (head == null || in(stack, "handle") == null) {
                return null;
            }
            String action = HeadKinds.of(head.kind()).action();
            return action == null ? null : switch (action) {
                case "hoe_till" -> ItemAbilities.HOE_TILL;
                case "shovel_flatten" -> ItemAbilities.SHOVEL_FLATTEN;
                case "axe_strip" -> ItemAbilities.AXE_STRIP;
                default -> null;
            };
        }

        @Override
        public boolean canPerformAction(ItemInstance stack, ItemAbility action) {
            return (stack instanceof ItemStack item && action == ability(item)) || super.canPerformAction(stack, action);
        }

        @Override
        public net.minecraft.world.item.ItemUseAnimation getUseAnimation(ItemStack stack) {
            return throwable(stack) ? net.picklejar.epos.combat.SpearItem.animation() : super.getUseAnimation(stack);
        }

        @Override
        public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity user) {
            return throwable(stack) ? 72000 : super.getUseDuration(stack, user);
        }

        @Override
        public InteractionResult use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
                net.minecraft.world.InteractionHand hand) {
            InteractionResult drawn = throwable(player.getItemInHand(hand))
                    ? net.picklejar.epos.combat.SpearItem.draw(player, hand) : null;
            return drawn != null ? drawn : super.use(level, player, hand);
        }

        @Override
        public boolean releaseUsing(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity,
                int remainingTime) {
            return throwable(stack) && net.picklejar.epos.combat.SpearItem.release(stack, level, entity, remainingTime);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            var action = ability(context.getItemInHand());
            if (action == null) {
                return super.useOn(context);
            }
            var level = context.getLevel();
            var pos = context.getClickedPos();
            var changed = level.getBlockState(pos).getToolModifiedState(context, action, false);
            if (changed == null || (action == ItemAbilities.HOE_TILL && !level.getBlockState(pos.above()).isAir())) {
                return super.useOn(context);
            }
            level.playSound(context.getPlayer(), pos, action == ItemAbilities.HOE_TILL
                    ? SoundEvents.HOE_TILL : action == ItemAbilities.SHOVEL_FLATTEN
                    ? SoundEvents.SHOVEL_FLATTEN : SoundEvents.AXE_STRIP,
                    SoundSource.BLOCKS, 1.0F, 1.0F);
            if (!level.isClientSide()) {
                level.setBlock(pos, changed, 11);
                if (context.getPlayer() != null) {
                    context.getItemInHand().hurtAndBreak(1, context.getPlayer(), context.getHand());
                }
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public boolean isBarVisible(ItemStack stack) {
            return ModularTools.weakest(stack) < 1;
        }

        @Override
        public int getBarWidth(ItemStack stack) {
            return ModularTools.barWidth(stack);
        }

        @Override
        public int getBarColor(ItemStack stack) {
            return ModularTools.barColor(stack);
        }

        @Override
        public Component getName(ItemStack stack) {
            return nameOf(stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
                TooltipFlag flag) {
            describeParts(stack, tooltip);
            Smithing.describe(stack, tooltip, flag.isAdvanced());
        }
    }

    public static boolean isPlain(ItemStack stack) {
        return plain(stack) != null;
    }

    public static void describeParts(ItemStack stack, Consumer<Component> tooltip) {
        net.minecraft.world.entity.player.Player player = viewer.get();
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            String part = in(stack, slot.id());
            if (part != null && !sees(player, stack, slot.id(), part)) {
                tooltip.accept(unknown(part));
            } else if (part != null) {
                var line = Component.translatable(slot.lang("slot")).append(": ").append(name(part));
                int quality = partQuality(stack, slot.id());
                if (quality >= 0) {
                    line.append(" (").append(Quality.name(quality)).append(")");
                }
                float worn = partWear(stack, slot.id());
                if (worn >= 0.01F) {
                    line.append(" · " + Math.round((1 - worn) * 100) + "%");
                }
                tooltip.accept(line.withColor(0xA0A0A0));
            }
        }
    }

    abstract static class Loader<T> extends SimplePreparableReloadListener<Map<String, T>> {
        private final String folder;
        private final Map<String, T> target;
        final Map<String, Identifier> files = new HashMap<>();

        Loader(String folder, Map<String, T> target) {
            this.folder = folder;
            this.target = target;
        }

        abstract T parse(JsonObject json);

        abstract String key(T value);

        @Override
        protected Map<String, T> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, T> found = new HashMap<>();
            files.clear();
            for (var file : resources.listResources(folder, path -> path.getPath().endsWith(".json")).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    T value = parse(JsonParser.parseReader(reader).getAsJsonObject());
                    found.put(key(value), value);
                    files.put(key(value), file.getKey());
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad " + folder + " " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, T> loaded, ResourceManager resources, ProfilerFiller profiler) {
            target.clear();
            target.putAll(loaded);
            CombatData.forget();
        }
    }

    public static final class ModuleLoader extends Loader<Module> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_modules");

        public ModuleLoader() {
            super("smithing/modules", MODULES);
        }

        @Override
        Module parse(JsonObject json) {
            String slot = json.get("slot").getAsString();
            String kind = json.has("kind") ? json.get("kind").getAsString() : slot;
            String material = json.has("material") ? json.get("material").getAsString() : "";
            String key = json.has("key") ? json.get("key").getAsString() : kind + "_" + material;
            return new Module(json.get("item").getAsString(), slot, key, kind, material,
                    json.has("durability") ? json.get("durability").getAsInt() : 0, json.has("speed") ? json.get("speed").getAsFloat() : 1.0F,
                    json.has("style") ? json.get("style").getAsString() : "common", json.has("damage") ? json.get("damage").getAsFloat() : 0,
                    json.has("sides") ? json.get("sides").getAsInt() : 1, json.has("length") ? json.get("length").getAsString() : "normal",
                    json.has("holds") ? json.get("holds").getAsString() : "any",
                    json.has("becomes") ? json.get("becomes").getAsString() : "", strings(json, "made_with"),
                    json.has("retired") && json.get("retired").getAsBoolean(),
                    json.has("knowledge") ? Identifier.parse(json.get("knowledge").getAsString()).toString() : "",
                    json.has("clasp") ? json.get("clasp").getAsFloat() : 0, pair(json),
                    json.has("look") ? Identifier.parse(json.get("look").getAsString()).toString() : "",
                    json.has("weight") ? json.get("weight").getAsDouble() : 0, json.has("volume") ? json.get("volume").getAsDouble() : 0,
                    json.has("covers") ? json.get("covers").getAsDouble() : 1);
        }

        private static Pair pair(JsonObject json) {
            if (!json.has("pair")) {
                return null;
            }
            JsonObject from = json.getAsJsonObject("pair");
            return new Pair(from.get("becomes").getAsString(), from.has("with") ? from.get("with").getAsString() : "");
        }

        private static List<String> strings(JsonObject json, String field) {
            List<String> found = new ArrayList<>();
            if (json.has(field)) {
                json.getAsJsonArray(field).forEach(element -> found.add(element.getAsString()));
            }
            return List.copyOf(found);
        }

        @Override
        String key(Module value) {
            return value.item();
        }

        @Override
        protected void apply(Map<String, Module> loaded, ResourceManager resources, ProfilerFiller profiler) {
            super.apply(loaded, resources, profiler);
            FILES.clear();
            FILES.putAll(files);
            KEYS.clear();
            PLAIN.clear();
            loaded.values().stream().filter(module -> !module.becomes().isEmpty()).forEach(module -> PLAIN.put(module.becomes(), module));
            loaded.values().stream().filter(module -> module.pair() != null && !module.pair().with().isEmpty())
                    .forEach(module -> PLAIN.put(module.pair().becomes(), module));
            loaded.values().stream().sorted(Comparator.comparing(Module::item)).forEach(module -> KEYS.putIfAbsent(module.key(), module));
            CombatData.forget();
        }
    }

    public static final class MaterialLoader extends Loader<ToolMaterial> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_tool_materials");

        public MaterialLoader() {
            super("smithing/tool_materials", MATERIALS);
        }

        @Override
        ToolMaterial parse(JsonObject json) {
            return new ToolMaterial(json.get("material").getAsString(), json.get("tier").getAsString(), json.get("speed").getAsFloat(),
                    json.get("durability").getAsInt(), json.get("damage").getAsFloat(),
                    json.has("training") ? json.get("training").getAsDouble() : -1,
                    json.has("primitive") && json.get("primitive").getAsBoolean());
        }

        @Override
        String key(ToolMaterial value) {
            return value.material();
        }
    }
}
