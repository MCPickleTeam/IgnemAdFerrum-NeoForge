package net.picklejar.ignemadferrum.smithing;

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
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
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
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * Tools and weapons made of modules, as in Tetra (own code), put together on the assembly bench:
 * <ul>
 * <li>a head: one forged piece (a pick or axe head with its poll, a hatchet, a broad axe, a hammer, a blade, a mace
 * head): what the tool does and how well, from its kind, its metal and how well it was forged;</li>
 * <li>a handle carved at the bench: short (a grip: swords, daggers, hatchets), common, or long (a haft: a polearm),
 * each with its own quality;</li>
 * <li>a guard, only over a short grip under a blade, that keeps the hand off the edge;</li>
 * <li>a binding that holds head and handle together: a wedge driven into an eye, rivets through a tang or a socket,
 * or a lashing of twine (on anything, the weakest); without one the head sits loose;</li>
 * <li>and if one likes a wrap round the grip (leather, string, soft wire).</li>
 * </ul>
 * {@code smithing/modules/<id>.json} ({@code {"item": "iaf:iron_pick_half", "slot": "head", "kind": "pick", "material": "iron"}},
 * {@code {"item": "iaf:tool_handle", "slot": "handle", "key": "handle", "length": "normal"}},
 * {@code {"item": "iaf:wedge", "slot": "binding", "key": "wedge", "holds": "eye"}}) and the metals' tool qualities
 * {@code smithing/tool_materials/<id>.json}.
 */
public final class ModularTools {
    private static final Identifier MODULAR_TOOL = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "modular_tool");
    private static final Map<String, Module> MODULES = new HashMap<>();
    private static final Map<String, Module> KEYS = new HashMap<>();
    private static final Map<String, Module> PLAIN = new HashMap<>();
    private static final Map<String, ToolMaterial> MATERIALS = new HashMap<>();

    private ModularTools() {
    }

    // one module: slot, key (model name), kind + metal for heads, style (faction), stats (dur added, speed x, damage added),
    public record Module(String item, String slot, String key, String kind, String material, int durability, float speed,
            String style, float damage, int sides, String length, String holds,
            String becomes, List<String> madeWith, boolean retired) {
    }

    public record ToolMaterial(String material, String tier, float speed, int durability, float damage,
            double training) {
    }

    public static double training(Module head) {
        return material(head).training();
    }

    public static List<Module> modules(String slot) {
        return MODULES.values().stream().filter(module -> module.slot().equals(slot)).toList();
    }

    public static Module of(ItemStack stack) {
        return stack.isEmpty() ? null : MODULES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    private static Assembly assembly(ItemStack tool) {
        Assembly assembly = tool.get(Smithing.ASSEMBLY.get());
        if (assembly != null) {
            return assembly;
        }
        Module head = plain(tool);
        return head != null ? standard(head) : legacy(tool);
    }

    private static Module plain(ItemStack stack) {
        return PLAIN.isEmpty() ? null : PLAIN.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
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

    private static Assembly legacy(ItemStack tool) {
        Map<String, String> keys = new HashMap<>();
        LEGACY.forEach((slot, type) -> {
            String key = tool.get(type.get());
            if (key != null) {
                keys.put(slot, key);
            }
        });
        String second = tool.get(Smithing.HEAD_RIGHT.get());
        if (keys.isEmpty() && second == null) {
            return Assembly.EMPTY;
        }
        Set<String> rusty = new HashSet<>();
        if (Boolean.TRUE.equals(tool.get(Smithing.HEAD_RUST.get()))) {
            rusty.add("head");
        }
        if (Boolean.TRUE.equals(tool.get(Smithing.GUARD_RUST.get()))) {
            rusty.add("guard");
        }
        return Assembly.fromLegacy(keys, second, tool.get(Smithing.PART_QUALITY.get()), rusty, Quality.of(tool), key -> {
            Module module = byKey(key);
            return module == null ? key : module.item();
        });
    }

    private static final Map<String, Supplier<DataComponentType<String>>> LEGACY = Map.of("head", Smithing.HEAD_LEFT,
            "handle", Smithing.HANDLE, "guard", Smithing.GUARD, "binding", Smithing.BINDING, "wrap", Smithing.WRAP);

    private static void migrate(ItemStack tool) {
        if (!tool.has(Smithing.ASSEMBLY.get())) {
            set(tool, assembly(tool));
        }
    }

    private static void set(ItemStack tool, Assembly assembly) {
        if (!tool.has(Smithing.ASSEMBLY.get())) {
            if (!tool.has(Smithing.HEAD_LEFT.get())) {
                tool.remove(Smithing.HEAD_RIGHT.get());
            }
            LEGACY.values().forEach(type -> tool.remove(type.get()));
            tool.remove(Smithing.PART_QUALITY.get());
            tool.remove(Smithing.HEAD_RUST.get());
            tool.remove(Smithing.GUARD_RUST.get());
        }
        tool.set(Smithing.ASSEMBLY.get(), assembly);
    }

    private static void put(ItemStack tool, String slot, ItemStack part) {
        ToolSlots.Slot kind = ToolSlots.of(slot);
        set(tool, assembly(tool).with(slot, new Assembly.Part(of(Rust.migrate(part)).item(), Quality.of(part))));
    }

    public static String in(ItemStack tool, String slot) {
        Assembly.Part part = assembly(tool).get(slot);
        return part == null ? null : part.item();
    }

    private static Module moduleIn(ItemStack tool, String slot) {
        String item = in(tool, slot);
        return item == null ? null : module(item);
    }

    public static String keyIn(ItemStack tool, String slot) {
        Module module = moduleIn(tool, slot);
        return module == null ? null : module.key();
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
            return Component.translatable("module.iaf." + item);
        }
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(module.item()))).getHoverName();
    }

    // heads of a kind, common make, any metal
    public static List<Module> heads(String kind) {
        List<Module> found = new ArrayList<>();
        for (Module module : MODULES.values()) {
            if (module.slot().equals("head") && module.kind().equals(kind) && module.style().equals("common")) {
                found.add(module);
            }
        }
        return found;
    }

    private static ToolSlots.Slot slotOf(Module module) {
        return module == null ? null : ToolSlots.of(module.slot());
    }

    public static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof ModularToolItem || plain(stack) != null;
    }

    public static boolean workable(ItemStack stack) {
        Module module = of(stack);
        return isTool(stack) || slotOf(module) != null && slotOf(module).starts();
    }


    // kinds are data now, HeadKinds (smithing/kinds/*.json)

    // blade on a tang, short grip under it takes a guard
    public static boolean isBlade(String kind) {
        return HeadKinds.of(kind).blade();
    }

    // eyed head, wedge holds it
    public static boolean isEyed(String kind) {
        return HeadKinds.of(kind).eyed();
    }

    public static boolean isWeapon(String kind) {
        return HeadKinds.of(kind).weapon();
    }

    // wedge = eye, rivets = tang/socket (not eye), lashing = whatever
    private static boolean holds(String holds, String kind) {
        return switch (holds) {
            case "eye" -> isEyed(kind);
            case "tang" -> !isEyed(kind);
            default -> true;
        };
    }

    // bench view: the tool itself or a lone module as a started tool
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
            tool.set(Smithing.WEAR.get(), stack.get(Smithing.WEAR.get()));  // worn head = worn tool
        }
        rebuild(tool);
        return tool;
    }

    // single module tool goes back to just the module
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
        return module != null && module.slot().equals(slot);
    }

    public static boolean fits(ItemStack tool, String slot, ItemStack part) {
        if (!fits(slot, part) || !open(tool, slot)) {
            return false;
        }
        Module module = of(part);
        if (!slot.equals(ToolSlots.HEAD)) {
            Module head = moduleIn(tool, ToolSlots.HEAD);
            return head == null || holds(module.holds(), head.kind());
        }
        for (String other : assembly(tool).parts().keySet()) {
            Module there = other.equals(slot) ? null : moduleIn(tool, other);
            if (there != null && !holds(there.holds(), module.kind())) {
                return false;
            }
        }
        return true;
    }

    // what's under it is there?
    public static boolean open(ItemStack tool, String slot) {
        ToolSlots.Slot rules = ToolSlots.of(slot);
        if (rules == null) {
            return false;
        }
        for (String need : rules.needs()) {
            if (in(tool, need) == null) {
                return false;
            }
        }
        if (rules.blade()) {
            Module head = moduleIn(tool, ToolSlots.HEAD);
            if (head == null || !isBlade(head.kind())) {
                return false;
            }
        }
        if (rules.handleLength() != null) {
            Module handle = moduleIn(tool, ToolSlots.HANDLE);
            return handle != null && handle.length().equals(rules.handleLength());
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
                    again = true;
                }
            }
        }
    }

    // lang key why its closed, for the book
    public static String closedWhy(String slot) {
        ToolSlots.Slot rules = ToolSlots.of(slot);
        return rules == null ? "smithing.iaf.closed_" + slot : rules.lang("closed");
    }

    // puts a part in (copy returned), whatever was there goes to old
    public static ItemStack install(ItemStack tool, String slot, ItemStack part, Consumer<ItemStack> old) {
        ItemStack result = tool.copy();
        if (in(result, slot) != null) {
            result = remove(result, slot, old);
        }
        put(result, slot, part);
        // stuff that lost its footing falls off: guard without short grip or without blade
        dropLoose(result, old);
        rebuild(result);
        if (slot.equals("head")) {
            wearFrom(result, part);
        }
        return settle(result);
    }

    // speed factor and blow from the kind
    private static float kindSpeed(String kind) {
        return HeadKinds.of(kind).speed();
    }

    private static float kindBlow(String kind) {
        return HeadKinds.of(kind).blow();
    }

    // attack speed from the head. dagger fast, mace and long blades slow
    private static double swing(Module head) {
        return head == null ? -2.8 : HeadKinds.of(head.kind()).swing();
    }

    // axe-ish = wood and a heavier swing
    public static boolean axeLike(String kind) {
        return HeadKinds.of(kind).mines().equals("axe");
    }

    // hammer head on a handle hits the anvil too
    public static boolean isHammer(ItemStack stack) {
        if (!isTool(stack) || in(stack, "handle") == null) {
            return false;
        }
        Module head = moduleIn(stack, "head");
        return head != null && head.kind().equals("hammer");
    }

    // take a module off (copy returned), what's on top of it falls too
    public static ItemStack remove(ItemStack tool, String slot, Consumer<ItemStack> old) {
        ItemStack result = tool.copy();
        if (in(result, slot) == null) {
            return result;
        }
        old.accept(partOf(result, slot));
        set(result, assembly(result).with(slot, null));
        if (slot.equals(ToolSlots.HEAD)) {
            String legacy = result.get(Smithing.HEAD_RIGHT.get());
            if (legacy != null && byKey(legacy) != null) {
                old.accept(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(byKey(legacy).item()))));  // old tools second half
            }
            result.remove(Smithing.HEAD_RIGHT.get());
        }
        dropLoose(result, old);
        rebuild(result);
        return settle(result);
    }

    // slot part back as an item, own quality, head keeps the tools wear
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
            Quality.set(part, Quality.of(tool));  // old tool, quality was the heads
        }
        if (slot.equals("head") && tool.has(DataComponents.MAX_DAMAGE) && tool.getDamageValue() > 0) {
            // wear goes with the head (blunt chipped edge), anvil fixes it
            part.set(Smithing.WEAR.get(), (float) tool.getDamageValue() / tool.getMaxDamage());
        } else if (slot.equals("head") && tool.has(Smithing.WEAR.get())) {
            part.set(Smithing.WEAR.get(), tool.get(Smithing.WEAR.get()));
        }
        return part;
    }

    // part quality or -1
    public static int partQuality(ItemStack tool, String slot) {
        Assembly.Part part = assembly(tool).get(slot);
        return part == null ? -1 : part.quality();
    }

    private static int partsQuality(ItemStack tool) {
        float sum = 0;
        float weight = 0;
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            int quality = partQuality(tool, slot.id());
            if (quality >= 0 && slot.weight() > 0) {
                sum += quality * slot.weight();
                weight += slot.weight();
            }
        }
        return weight == 0 ? Quality.of(tool) : Math.round(sum / weight);
    }

    // worn head wears the tool as much
    private static void wearFrom(ItemStack tool, ItemStack part) {
        Float wear = part.get(Smithing.WEAR.get());
        if (wear != null && tool.has(DataComponents.MAX_DAMAGE)) {
            tool.setDamageValue(Math.max(tool.getDamageValue(), Math.min(tool.getMaxDamage() - 1, Math.round(wear * tool.getMaxDamage()))));
        } else if (wear != null) {
            tool.set(Smithing.WEAR.get(), Math.max(wear, tool.getOrDefault(Smithing.WEAR.get(), 0.0F)));  // kept until there's a handle
        }
    }

    // long haft = polearm, two hands, more reach
    public static boolean throwable(ItemStack tool) {
        Module head = isTool(tool) ? moduleIn(tool, ToolSlots.HEAD) : null;
        return head != null && in(tool, ToolSlots.HANDLE) != null && HeadKinds.of(head.kind()).throwable();
    }

    public static boolean isPole(ItemStack tool) {
        Module handle = moduleIn(tool, "handle");
        return handle != null && handle.length().equals("long");
    }

    public static boolean finished(ItemStack tool) {
        if (in(tool, ToolSlots.HEAD) == null || in(tool, ToolSlots.HANDLE) == null) {
            return false;
        }
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            if (slot.required() && in(tool, slot.id()) == null && open(tool, slot.id())) {
                return false;
            }
        }
        return true;
    }

    private static ItemStack settle(ItemStack tool) {
        Module head = moduleIn(tool, ToolSlots.HEAD);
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
        return MATERIALS.getOrDefault(head.material(), new ToolMaterial("", "stone", 4, 131, 1, -1));
    }

    public static Stats stats(ItemStack tool) {
        Module head = moduleIn(tool, "head");
        Module handle = moduleIn(tool, "handle");
        if (head == null || handle == null) {
            return null;
        }
        float qualityFactor = Quality.factor(Quality.of(tool));  // 0.6 terrible .. 1.6 legendary
        ToolMaterial metal = material(head);
        float speed = metal.speed() * head.speed() * kindSpeed(head.kind()) * handle.speed()
                * (0.8F + 0.2F * qualityFactor);
        float durability = metal.durability() + head.durability() + handle.durability();
        float damage = metal.damage() + head.damage() + kindBlow(head.kind()) + handle.damage();
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            Module extra = slot.id().equals(ToolSlots.HEAD) || slot.id().equals(ToolSlots.HANDLE) ? null : moduleIn(tool, slot.id());
            if (extra != null) {
                durability += extra.durability();
                damage += extra.damage();
                speed *= extra.speed();
            }
        }
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            ToolSlots.Factors factors = in(tool, slot.id()) == null && open(tool, slot.id()) ? slot.missing() : null;
            if (factors != null) {
                durability *= factors.durability();
                damage *= factors.damage();
                speed *= factors.speed();
            }
        }
        durability *= qualityFactor;
        damage *= 0.85F + 0.15F * qualityFactor;  // better edge cuts deeper
        return new Stats(Math.max(1, Math.round(durability)), speed, metal.training() >= 0 ? 0 : Math.max(0.5F, damage));
    }

    private static TagKey<Block> incorrectFor(String tier) {
        return switch (tier) {
            case "wood" -> BlockTags.INCORRECT_FOR_WOODEN_TOOL;
            case "stone" -> BlockTags.INCORRECT_FOR_STONE_TOOL;
            case "copper" -> BlockTags.INCORRECT_FOR_COPPER_TOOL;
            case "gold" -> BlockTags.INCORRECT_FOR_GOLD_TOOL;
            case "diamond" -> BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
            case "netherite" -> BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
            default -> BlockTags.INCORRECT_FOR_IRON_TOOL;
        };
    }

    // sets everything from modules: quality, what it mines and up to what tier, speed, life (wear kept proportional), damage.
    // no head on handle = just parts, does nothing
    public static void rebuild(ItemStack tool) {
        migrate(tool);
        Quality.set(tool, partsQuality(tool));
        Stats stats = stats(tool);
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
        List<Tool.Rule> rules = new ArrayList<>();
        if (!isWeapon(head.kind())) {
            TagKey<Block> mines = switch (HeadKinds.of(head.kind()).mines()) {
                case "axe" -> BlockTags.MINEABLE_WITH_AXE;
                case "shovel" -> BlockTags.MINEABLE_WITH_SHOVEL;
                case "hoe" -> BlockTags.MINEABLE_WITH_HOE;
                default -> BlockTags.MINEABLE_WITH_PICKAXE;
            };
            rules.add(Tool.Rule.deniesDrops(BuiltInRegistries.BLOCK.getOrThrow(incorrectFor(material(head).tier()))));
            rules.add(Tool.Rule.minesAndDrops(BuiltInRegistries.BLOCK.getOrThrow(mines), stats.speed()));
        }
        tool.set(DataComponents.TOOL, new Tool(rules, 1.0F, 1, true));
        tool.set(DataComponents.MAX_DAMAGE, stats.durability());
        // worn head wear (until there's a life to wear) else own wear proportional
        Float headWear = tool.get(Smithing.WEAR.get());
        if (headWear != null) {
            worn = Math.max(worn, headWear);
            tool.remove(Smithing.WEAR.get());
        }
        tool.set(DataComponents.DAMAGE, Math.min(stats.durability() - 1, Math.round(worn * stats.durability())));
        tool.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, stats.damage(), AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, swing(head), AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build());
    }

    // named by head (and haft for polearms), parts in tooltip
    public static class ModularToolItem extends Item {
        public ModularToolItem(Item.Properties properties) {
            super(properties.stacksTo(1));
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
            super.inventoryTick(stack, level, owner, slot);
            migrate(stack);
        }

        // vanilla style block actions: hoe tills shovel paths axe strips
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
            return throwable(stack) ? net.picklejar.ignemadferrum.combat.SpearItem.animation() : super.getUseAnimation(stack);
        }

        @Override
        public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity user) {
            return throwable(stack) ? 72000 : super.getUseDuration(stack, user);
        }

        @Override
        public InteractionResult use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
                net.minecraft.world.InteractionHand hand) {
            InteractionResult drawn = throwable(player.getItemInHand(hand))
                    ? net.picklejar.ignemadferrum.combat.SpearItem.draw(player, hand) : null;
            return drawn != null ? drawn : super.use(level, player, hand);
        }

        @Override
        public boolean releaseUsing(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity,
                int remainingTime) {
            return throwable(stack) && net.picklejar.ignemadferrum.combat.SpearItem.release(stack, level, entity, remainingTime);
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
        public Component getName(ItemStack stack) {
            Module head = moduleIn(stack, "head");
            if (head == null) {
                // no head, handle waiting
                return Component.translatable(in(stack, "handle") != null ? "item.iaf.modular_tool.bare_handle" : "item.iaf.modular_tool.unfinished");
            }
            String shape = head.kind();
            if (in(stack, "handle") == null) {
                return Component.translatable("item.iaf.modular_tool.head." + shape);  // head alone, part not tool
            }
            Component name;
            if (isPole(stack)) {
                name = Component.translatable("item.iaf.modular_tool.pole." + shape);  // on a haft, polearm
            } else {
                // faction make has its own name (item.iaf.modular_tool.<style>.<shape>) else common
                name = head.style().equals("common") ? Component.translatable("item.iaf.modular_tool." + shape)
                        : Component.translatableWithFallback("item.iaf.modular_tool." + head.style() + "." + shape,
                                Component.translatable("item.iaf.modular_tool." + shape).getString());
            }
            return name;
        }

        @Override
        // TODO appendHoverText депрекейтед колись перевести на тултіп компоненти. ваніла ще сама так робить тож не горить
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
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            String part = in(stack, slot.id());
            if (part != null) {
                var line = Component.translatable(slot.lang("slot")).append(": ").append(name(part));
                int quality = partQuality(stack, slot.id());
                if (quality >= 0 && slot.weight() > 0) {
                    line.append(" (").append(Quality.name(quality)).append(")");
                }
                tooltip.accept(line.withColor(0xA0A0A0));
            }
        }
    }

    abstract static class Loader<T> extends SimplePreparableReloadListener<Map<String, T>> {
        private final String folder;
        private final Map<String, T> target;

        Loader(String folder, Map<String, T> target) {
            this.folder = folder;
            this.target = target;
        }

        abstract T parse(JsonObject json);

        abstract String key(T value);

        @Override
        protected Map<String, T> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, T> found = new HashMap<>();
            for (var file : resources.listResources(folder, path -> path.getPath().endsWith(".json")).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    T value = parse(JsonParser.parseReader(reader).getAsJsonObject());
                    found.put(key(value), value);
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad " + folder + " " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, T> loaded, ResourceManager resources, ProfilerFiller profiler) {
            target.clear();
            target.putAll(loaded);
        }
    }

    public static final class ModuleLoader extends Loader<Module> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_modules");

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
                    json.has("retired") && json.get("retired").getAsBoolean());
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
            KEYS.clear();
            PLAIN.clear();
            loaded.values().stream().filter(module -> !module.becomes().isEmpty()).forEach(module -> PLAIN.put(module.becomes(), module));
            loaded.values().stream().sorted(Comparator.comparing(Module::item)).forEach(module -> KEYS.putIfAbsent(module.key(), module));
        }
    }

    public static final class MaterialLoader extends Loader<ToolMaterial> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_tool_materials");

        public MaterialLoader() {
            super("smithing/tool_materials", MATERIALS);
        }

        @Override
        ToolMaterial parse(JsonObject json) {
            return new ToolMaterial(json.get("material").getAsString(), json.get("tier").getAsString(), json.get("speed").getAsFloat(),
                    json.get("durability").getAsInt(), json.get("damage").getAsFloat(),
                    json.has("training") ? json.get("training").getAsDouble() : -1);
        }

        @Override
        String key(ToolMaterial value) {
            return value.material();
        }
    }
}
