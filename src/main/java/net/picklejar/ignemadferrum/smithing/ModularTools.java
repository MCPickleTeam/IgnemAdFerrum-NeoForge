package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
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
 * Every part keeps its own quality in the tool (taken off, it is the part it was). Modules are data:
 * {@code smithing/modules/<id>.json} ({@code {"item": "iaf:iron_pick_half", "slot": "head", "kind": "pick", "material": "iron"}},
 * {@code {"item": "iaf:tool_handle", "slot": "handle", "key": "handle", "length": "normal"}},
 * {@code {"item": "iaf:wedge", "slot": "binding", "key": "wedge", "holds": "eye"}}) and the metals' tool qualities
 * {@code smithing/tool_materials/<id>.json}.
 */
public final class ModularTools {
    private static final Map<String, Module> MODULES = new HashMap<>();
    private static final Map<String, ToolMaterial> MATERIALS = new HashMap<>();

    private ModularTools() {
    }

    // one module: slot, key (model name), kind + metal for heads, style (faction), stats (dur added, speed x, damage added),
    // handle length short/normal/long, binding holds eye/tang/any
    public record Module(String item, String slot, String key, String kind, String material, int durability, float speed,
            String style, float damage, int sides, String length, String holds) {
    }

    public record ToolMaterial(String material, String tier, float speed, int durability, float damage) {
    }

    public static List<Module> modules(String slot) {
        return MODULES.values().stream().filter(module -> module.slot().equals(slot)).toList();
    }

    public static Module of(ItemStack stack) {
        return stack.isEmpty() ? null : MODULES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    public static final List<String> SLOTS = List.of("head", "handle", "guard", "binding", "wrap");

    private static DataComponentType<String> component(String slot) {
        return switch (slot) {
            case "head" -> Smithing.HEAD_LEFT.get();
            case "handle" -> Smithing.HANDLE.get();
            case "guard" -> Smithing.GUARD.get();
            case "binding" -> Smithing.BINDING.get();
            default -> Smithing.WRAP.get();
        };
    }

    public static String takes(String slot) {
        return slot;
    }

    // key in that slot or null
    public static String in(ItemStack tool, String slot) {
        return tool.get(component(slot));
    }

    private static Module moduleIn(ItemStack tool, String slot) {
        String key = in(tool, slot);
        return key == null ? null : byKey(key);
    }

    // module by key (its item, to give back on take off) or null
    public static Module byKey(String key) {
        for (Module module : MODULES.values()) {
            if (module.key().equals(key)) {
                return module;
            }
        }
        return null;
    }

    // name of the part = its items name, else the key
    public static Component name(String key) {
        Module module = key == null ? null : byKey(key);
        if (module == null) {
            return Component.translatable("module.iaf." + key);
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

    public static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof ModularToolItem;
    }

    // can go on the bench: a modular tool, or a head/handle to start one. nails guard wrap alone = nothing to build on
    public static boolean workable(ItemStack stack) {
        Module module = of(stack);
        return isTool(stack) || module != null && (module.slot().equals("head") || module.slot().equals("handle"));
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
        ItemStack tool = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "modular_tool")));
        tool.set(component(module.slot()), module.key());
        setPartQuality(tool, module.slot(), Quality.of(stack));
        rustFrom(tool, module.slot(), stack);
        if (stack.has(Smithing.WEAR.get())) {
            tool.set(Smithing.WEAR.get(), stack.get(Smithing.WEAR.get()));  // worn head = worn tool
        }
        rebuild(tool);
        return tool;
    }

    // rust flag for heads and guards, null for the rest
    private static DataComponentType<Boolean> rust(String slot) {
        return switch (slot) {
            case "head" -> Smithing.HEAD_RUST.get();
            case "guard" -> Smithing.GUARD_RUST.get();
            default -> null;
        };
    }

    private static void rustFrom(ItemStack tool, String slot, ItemStack part) {
        var flag = rust(slot);
        if (flag == null) {
            return;
        }
        if (Boolean.TRUE.equals(part.get(Smithing.RUSTED.get()))) {
            tool.set(flag, true);
        } else {
            tool.remove(flag);
        }
    }

    public static boolean rusty(ItemStack tool, String slot) {
        var flag = rust(slot);
        return flag != null && Boolean.TRUE.equals(tool.get(flag));
    }

    // loose part rusty, name says it. reforge = new clean one
    public static void rustPart(ItemStack part) {
        part.set(Smithing.RUSTED.get(), true);
        part.set(DataComponents.ITEM_NAME, Component.translatable("item.iaf.rusty_part", part.getItem().getName(part)));
    }

    // single module tool goes back to just the module
    public static ItemStack collapse(ItemStack tool) {
        if (!isTool(tool)) {
            return tool;
        }
        String only = null;
        for (String slot : SLOTS) {
            if (in(tool, slot) != null) {
                if (only != null) {
                    return tool;
                }
                only = slot;
            }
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

    // can it go in right now: guard only under a blade, binding only the kind that holds this head
    public static boolean fits(ItemStack tool, String slot, ItemStack part) {
        if (!fits(slot, part)) {
            return false;
        }
        if (!open(tool, slot)) {
            return false;  // binding needs head on handle, guard short grip, wrap a handle
        }
        Module module = of(part);
        Module head = moduleIn(tool, "head");
        if (slot.equals("binding")) {
            return head == null || holds(module.holds(), head.kind());
        }
        if (slot.equals("guard")) {
            return head != null && isBlade(head.kind());
        }
        if (slot.equals("head") && in(tool, "binding") != null) {
            Module binding = moduleIn(tool, "binding");
            return binding == null || holds(binding.holds(), module.kind());
        }
        return true;
    }

    // what's under it is there?
    public static boolean open(ItemStack tool, String slot) {
        return switch (slot) {
            case "wrap" -> in(tool, "handle") != null;
            case "binding" -> in(tool, "head") != null && in(tool, "handle") != null;
            case "guard" -> {
                Module head = moduleIn(tool, "head");
                Module handle = moduleIn(tool, "handle");
                yield head != null && isBlade(head.kind()) && handle != null && handle.length().equals("short");
            }
            default -> true;
        };
    }

    // lang key why its closed, for the book
    public static String closedWhy(String slot) {
        return "smithing.iaf.closed_" + slot;
    }

    // puts a part in (copy returned), whatever was there goes to old
    public static ItemStack install(ItemStack tool, String slot, ItemStack part, Consumer<ItemStack> old) {
        ItemStack result = tool.copy();
        Module module = of(part);
        if (in(result, slot) != null) {
            result = remove(result, slot, old);
        }
        result.set(component(slot), module.key());
        setPartQuality(result, slot, Quality.of(part));
        rustFrom(result, slot, part);
        // stuff that lost its footing falls off: guard without short grip or without blade
        if (in(result, "guard") != null && !open(result, "guard")) {
            result = remove(result, "guard", old);
        }
        rebuild(result);
        if (slot.equals("head")) {
            wearFrom(result, part);
        }
        return result;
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
        result.remove(component(slot));
        if (rust(slot) != null) {
            result.remove(rust(slot));
        }
        if (slot.equals("head")) {
            String legacy = result.get(Smithing.HEAD_RIGHT.get());
            if (legacy != null && byKey(legacy) != null) {
                old.accept(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(byKey(legacy).item()))));  // old tools second half
            }
            result.remove(Smithing.HEAD_RIGHT.get());
        }
        // binding goes with what it held, wrap with handle, guard with its footing
        if ((slot.equals("head") || slot.equals("handle")) && in(result, "binding") != null) {
            old.accept(partOf(result, "binding"));
            result.remove(component("binding"));
        }
        if (slot.equals("handle") && in(result, "wrap") != null) {
            old.accept(partOf(result, "wrap"));
            result.remove(component("wrap"));
        }
        if (in(result, "guard") != null && !open(result, "guard")) {
            old.accept(partOf(result, "guard"));
            result.remove(component("guard"));
            result.remove(Smithing.GUARD_RUST.get());
        }
        Map<String, Integer> qualities = new HashMap<>(result.getOrDefault(Smithing.PART_QUALITY.get(), Map.of()));
        qualities.keySet().removeIf(s -> in(result, s) == null);
        result.set(Smithing.PART_QUALITY.get(), qualities);
        rebuild(result);
        return result;
    }

    // slot part back as an item, own quality, head keeps the tools wear
    private static ItemStack partOf(ItemStack tool, String slot) {
        Module module = moduleIn(tool, slot);
        if (module == null) {
            return ItemStack.EMPTY;
        }
        ItemStack part = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(module.item())));
        Integer quality = tool.getOrDefault(Smithing.PART_QUALITY.get(), Map.<String, Integer>of()).get(slot);
        if (quality != null) {
            Quality.set(part, quality);
        } else if (slot.equals("head")) {
            Quality.set(part, Quality.of(tool));  // old tool, quality was the heads
        }
        if (rusty(tool, slot)) {
            rustPart(part);
        }
        if (slot.equals("head") && tool.has(DataComponents.MAX_DAMAGE) && tool.getDamageValue() > 0) {
            // wear goes with the head (blunt chipped edge), anvil fixes it
            part.set(Smithing.WEAR.get(), (float) tool.getDamageValue() / tool.getMaxDamage());
        }
        return part;
    }

    private static void setPartQuality(ItemStack tool, String slot, int quality) {
        Map<String, Integer> qualities = new HashMap<>(tool.getOrDefault(Smithing.PART_QUALITY.get(), Map.of()));
        qualities.put(slot, quality);
        tool.set(Smithing.PART_QUALITY.get(), qualities);
    }

    // part quality or -1
    public static int partQuality(ItemStack tool, String slot) {
        return tool.getOrDefault(Smithing.PART_QUALITY.get(), Map.<String, Integer>of()).getOrDefault(slot, -1);
    }

    // tool quality: head 7/10, handle 2, binding 1, of what's there
    private static int partsQuality(ItemStack tool) {
        Map<String, Integer> qualities = tool.getOrDefault(Smithing.PART_QUALITY.get(), Map.of());
        float sum = 0;
        float weight = 0;
        for (var entry : Map.of("head", 0.7F, "handle", 0.2F, "binding", 0.1F).entrySet()) {
            if (in(tool, entry.getKey()) != null && qualities.containsKey(entry.getKey())) {
                sum += qualities.get(entry.getKey()) * entry.getValue();
                weight += entry.getValue();
            }
        }
        return weight == 0 ? Quality.of(tool) : Math.round(sum / weight);
    }

    // tools from before the parts rework: second half, stick handle, twine
    private static void migrate(ItemStack tool) {
        if (in(tool, "head") == null && tool.get(Smithing.HEAD_RIGHT.get()) != null) {
            tool.set(component("head"), tool.get(Smithing.HEAD_RIGHT.get()));
            tool.remove(Smithing.HEAD_RIGHT.get());
        }
        if ("stick".equals(in(tool, "handle"))) {
            tool.set(component("handle"), "handle");
        }
        if ("twine".equals(in(tool, "wrap"))) {
            tool.remove(component("wrap"));
            if (in(tool, "binding") == null) {
                tool.set(component("binding"), "lashing");
            }
        }
        if (in(tool, "head") != null && !tool.has(Smithing.PART_QUALITY.get())) {
            setPartQuality(tool, "head", Quality.of(tool));
        }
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
    public static boolean isPole(ItemStack tool) {
        Module handle = moduleIn(tool, "handle");
        return handle != null ? handle.length().equals("long") : "haft".equals(in(tool, "handle"));
    }

    // whole = head on handle, bound, guard if grip wants one
    public static boolean finished(ItemStack tool) {
        return in(tool, "head") != null && in(tool, "handle") != null && in(tool, "binding") != null
                && (!open(tool, "guard") || in(tool, "guard") != null);
    }

    public record Stats(int durability, float speed, float damage) {
    }

    private static ToolMaterial material(Module head) {
        return MATERIALS.getOrDefault(head.material(), new ToolMaterial("", "stone", 4, 131, 1));
    }

    // stats from parts. head without handle is just a part (null). no binding = loose, ~half life and softer hits.
    // blade on short grip without guard cuts a bit worse
    public static Stats stats(ItemStack tool) {
        Module head = moduleIn(tool, "head");
        Module handle = moduleIn(tool, "handle");
        if (head == null || handle == null) {
            return null;
        }
        Module guard = moduleIn(tool, "guard");
        Module binding = moduleIn(tool, "binding");
        Module wrap = moduleIn(tool, "wrap");
        float qualityFactor = Quality.factor(Quality.of(tool));  // 0.6 terrible .. 1.6 legendary
        ToolMaterial metal = material(head);
        float speed = metal.speed() * head.speed() * kindSpeed(head.kind()) * handle.speed() * (wrap == null ? 1 : wrap.speed())
                * (0.8F + 0.2F * qualityFactor);
        float durability = metal.durability() + head.durability() + handle.durability();
        float damage = metal.damage() + head.damage() + kindBlow(head.kind()) + handle.damage();
        for (Module extra : new Module[] {guard, binding, wrap}) {
            if (extra != null) {
                durability += extra.durability();
                damage += extra == wrap ? 0 : extra.damage();
            }
        }
        if (rusty(tool, "head")) {
            durability *= 0.6F;  // rust, chips and wears fast
            damage *= 0.85F;
        }
        if (binding == null) {
            durability *= 0.55F;  // loose
            damage *= 0.9F;
            speed *= 0.9F;
        }
        if (guard == null && open(tool, "guard")) {
            damage *= 0.92F;  // no guard, hand holds back
        }
        durability *= qualityFactor;
        damage *= 0.85F + 0.15F * qualityFactor;  // better edge cuts deeper
        return new Stats(Math.max(1, Math.round(durability)), speed, Math.max(0.5F, damage));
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

        // vanilla style block actions: hoe tills shovel paths axe strips
        private static ItemAbility ability(ItemStack stack) {
            Module head = moduleIn(stack, "head");
            if (head == null || stack.get(Smithing.HANDLE.get()) == null) {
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
                return Component.translatable(stack.get(Smithing.HANDLE.get()) != null ? "item.iaf.modular_tool.bare_handle" : "item.iaf.modular_tool.unfinished");
            }
            String shape = head.kind();
            if (stack.get(Smithing.HANDLE.get()) == null) {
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
            return rusty(stack, "head") ? Component.translatable("item.iaf.modular_tool.rusty", name) : name;
        }

        @Override
        // TODO appendHoverText депрекейтед колись перевести на тултіп компоненти. ваніла ще сама так робить тож не горить
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
                TooltipFlag flag) {
            for (String slot : SLOTS) {
                String key = in(stack, slot);
                if (key != null) {
                    var line = Component.translatable("smithing.iaf.slot_" + slot).append(": ").append(name(key));
                    int quality = partQuality(stack, slot);
                    if (quality >= 0 && !slot.equals("wrap") && !slot.equals("guard")) {
                        line.append(" (").append(Quality.name(quality)).append(")");
                    }
                    tooltip.accept(line.withColor(0xA0A0A0));
                }
            }
            if (in(stack, "head") != null && in(stack, "handle") != null && in(stack, "binding") == null) {
                tooltip.accept(Component.translatable("smithing.iaf.tool_loose").withColor(0xB06040));
            } else if (!finished(stack) && stats(stack) != null) {
                tooltip.accept(Component.translatable("smithing.iaf.tool_partial").withColor(0x9A7A50));
            }
            Smithing.describe(stack, tooltip, flag.isAdvanced());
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
                    json.has("holds") ? json.get("holds").getAsString() : "any");
        }

        @Override
        String key(Module value) {
            return value.item();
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
                    json.get("durability").getAsInt(), json.get("damage").getAsFloat());
        }

        @Override
        String key(ToolMaterial value) {
            return value.material();
        }
    }
}
