package net.picklejar.epos.smithing;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.common.catalog.items.MetalCatalog;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.combat.WeaponStats;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;

public final class Heft {
    public static final double IRON = 7.85;
    private static final double USUAL_GUARD = 0.204;
    private static final double SOFT = 0.6;

    public record Load(double weight, double heft) {
        static final Load NONE = new Load(0, 0);

        Load plus(double kilos, double arm) {
            return new Load(weight + kilos, heft + kilos * arm);
        }
    }

    public record Density(String material, double density, double bulk) {
    }

    public record Rules(double unit, double quick, double drag, double needFrom, double needScale, double levels, double mastery,
            double time, double damage, double stamina, double block) {
        static final Rules USUAL = new Rules(0.0052, 1.4, 0.55, 0.5, 12, 10, 0.5, 0.6, 0.5, 0.8, 0.6);

        static Rules parse(JsonObject json) {
            return new Rules(number(json, "unit", USUAL.unit), number(json, "quick", USUAL.quick), number(json, "drag", USUAL.drag),
                    number(json, "need_from", USUAL.needFrom), number(json, "need_scale", USUAL.needScale),
                    number(json, "levels", USUAL.levels), number(json, "mastery", USUAL.mastery), number(json, "time", USUAL.time),
                    number(json, "damage", USUAL.damage), number(json, "stamina", USUAL.stamina), number(json, "block", USUAL.block));
        }

        double speed(double heft) {
            return quick / (1 + drag * Math.max(0, heft));
        }

        double heftAt(double speed) {
            return Math.max(0, (quick / Math.max(0.1, speed) - 1) / drag);
        }

        int need(double heft) {
            return (int) Math.clamp(Math.round(needScale * (Math.sqrt(Math.max(0, heft)) - needFrom)), 1, Skills.MAX_LEVEL);
        }

        double lack(int need, int strength, double skill) {
            return Math.clamp((need - strength) / levels, 0, 1) * (1 - mastery * Math.clamp(skill, 0, 1));
        }
    }

    private static final Map<String, Density> DENSITIES = new HashMap<>();
    private static final Map<String, Rules> RULES = new HashMap<>();

    private Heft() {
    }

    public static Rules rules() {
        return RULES.getOrDefault("weapons", Rules.USUAL);
    }

    private static double number(JsonObject json, String key, double usual) {
        return json.has(key) ? json.get(key).getAsDouble() : usual;
    }

    static double length(String handle) {
        return switch (handle) {
            case "short" -> 0.6;
            case "long" -> 1.6;
            default -> 1.0;
        };
    }

    static double arm(HeadKinds.Kind kind, String handle) {
        return kind.arm() <= 0 ? length(handle) : kind.arm() + Math.max(0, length(handle) - length("short"));
    }

    static double volume(ModularTools.Module part) {
        if (part.volume() > 0) {
            return part.volume();
        }
        int metal = Amounts.base(part.item());
        if (metal > 0) {
            return metal;
        }
        return part.slot().equals(ToolSlots.HEAD) ? ModularTools.usualVolume(part.kind()) : 0;
    }

    static double weight(ModularTools.Module part) {
        if (part.weight() > 0) {
            return part.weight();
        }
        double volume = volume(part);
        if (volume <= 0) {
            return part.slot().equals(ToolSlots.HANDLE) || part.slot().equals(ToolSlots.PAIR)
                    ? switch (part.length()) {
                        case "short" -> 0.12;
                        case "long" -> 0.8;
                        default -> 0.25;
                    } : 0.03;
        }
        Density density = DENSITIES.get(part.material());
        return volume * rules().unit() * (density == null ? IRON : density.density() * density.bulk());
    }

    public static double covers(ItemStack tool, String slot) {
        ModularTools.Module part = ModularTools.moduleIn(tool, slot);
        return part == null ? 0 : part.covers();
    }

    public static double stops(ItemStack tool, String slot) {
        ModularTools.Module part = ModularTools.moduleIn(tool, slot);
        if (part == null) {
            return 0;
        }
        MetalCatalog metal = MetalCatalog.byId(part.material());
        return stops(part.covers(), weight(part), metal == null ? SOFT : metal.mail);
    }

    static double stops(double covers, double kilos, double strength) {
        return covers * Math.clamp(Math.sqrt(kilos / USUAL_GUARD), 0.5, 1.4) * Math.clamp(strength, 0.3, 1.5);
    }

    public static Load of(ItemStack tool) {
        ModularTools.Module head = ModularTools.moduleIn(tool, ToolSlots.HEAD);
        ModularTools.Module handle = ModularTools.moduleIn(tool, ToolSlots.HANDLE);
        if (head == null || handle == null) {
            return Load.NONE;
        }
        double arm = arm(HeadKinds.of(head.kind()), handle.length());
        Load load = Load.NONE.plus(weight(head), arm).plus(weight(handle), length(handle.length()) / 2);
        for (ToolSlots.Slot slot : ToolSlots.all()) {
            ModularTools.Module part = slot.id().equals(ToolSlots.HEAD) || slot.id().equals(ToolSlots.HANDLE) ? null
                    : ModularTools.moduleIn(tool, slot.id());
            if (part != null) {
                load = load.plus(weight(part), slot.arm());
            }
        }
        return load;
    }

    static double usual(ModularTools.Module head, String handle) {
        double volume = Math.max(1, ModularTools.usualVolume(head.kind()));
        return volume * rules().unit() * IRON * arm(HeadKinds.of(head.kind()), handle)
                + (handle.equals("short") ? 0.12 : handle.equals("long") ? 0.8 : 0.25) * length(handle) / 2;
    }

    static float blow(ItemStack tool, ModularTools.Module head) {
        return ratio(of(tool).heft(), usual(head, HeadKinds.of(head.kind()).handle()));
    }

    public static float impact(ItemStack tool) {
        ModularTools.Module head = ModularTools.moduleIn(tool, ToolSlots.HEAD);
        ModularTools.Module handle = ModularTools.moduleIn(tool, ToolSlots.HANDLE);
        return head == null || handle == null ? 1 : ratio(of(tool).heft(), usual(head, handle.length()));
    }

    static float ratio(double heft, double usual) {
        return usual <= 0 ? 1 : (float) Math.clamp(Math.sqrt(Math.max(0, heft) / usual), 0.6, 1.5);
    }

    private static boolean assembled(ItemStack weapon) {
        return ModularTools.isTool(weapon) && of(weapon).weight() > 0;
    }

    public static double heft(ItemStack weapon) {
        if (weapon.isEmpty()) {
            return 0;
        }
        return assembled(weapon) ? of(weapon).heft() : rules().heftAt(CombatData.weapon(weapon).attackSpeedMultiplier());
    }

    public static double speed(ItemStack weapon) {
        return assembled(weapon) ? rules().speed(of(weapon).heft()) : CombatData.weapon(weapon).attackSpeedMultiplier();
    }

    public static int need(ItemStack weapon) {
        return weapon.isEmpty() ? 1 : rules().need(heft(weapon));
    }

    public static double heavy(ItemStack weapon) {
        return Math.clamp(heft(weapon) / 1.4, 0.2, 1);
    }

    public static double lack(LivingEntity wielder, ItemStack weapon) {
        if (weapon.isEmpty() || !Skills.leveled(wielder)) {
            return 0;
        }
        WeaponStats stats = CombatData.weapon(weapon);
        return rules().lack(need(weapon), Skills.level(wielder, Skill.STRENGTH), Skills.progress(wielder, Skill.forStyle(stats.style())));
    }

    public static double time(LivingEntity wielder, ItemStack weapon) {
        return 1 + rules().time() * lack(wielder, weapon);
    }

    public static double damage(LivingEntity wielder, ItemStack weapon) {
        return 1 - rules().damage() * lack(wielder, weapon);
    }

    public static double stamina(LivingEntity wielder, ItemStack weapon) {
        return 1 + rules().stamina() * lack(wielder, weapon);
    }

    public static double block(LivingEntity wielder, ItemStack weapon) {
        return 1 + rules().block() * lack(wielder, weapon);
    }

    public static final class DensityLoader extends ModularTools.Loader<Density> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_density");

        public DensityLoader() {
            super("smithing/density", DENSITIES);
        }

        @Override
        Density parse(JsonObject json) {
            return new Density(json.get("material").getAsString(), json.get("density").getAsDouble(), number(json, "bulk", 1));
        }

        @Override
        String key(Density value) {
            return value.material();
        }
    }

    public static final class RulesLoader extends ModularTools.Loader<Rules> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_handling");

        public RulesLoader() {
            super("smithing/handling", RULES);
        }

        @Override
        Rules parse(JsonObject json) {
            return Rules.parse(json);
        }

        @Override
        String key(Rules value) {
            return "weapons";
        }
    }
}
