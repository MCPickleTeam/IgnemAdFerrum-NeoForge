package net.picklejar.epos.combat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.HeadKinds;
import net.picklejar.epos.smithing.Metals;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.Quality;
import net.picklejar.epos.smithing.ToolSlots;

public final class WeaponWear {
    private static JsonObject data = new JsonObject();

    private WeaponWear() {
    }

    static void load(ResourceManager resources) {
        JsonObject merged = new JsonObject();
        for (var file : new TreeMap<>(resources.listResources("combat/wear", path -> path.getPath().endsWith(".json"))).entrySet()) {
            try (Reader reader = file.getValue().openAsReader()) {
                for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                    merged.add(entry.getKey(), entry.getValue());
                }
            } catch (Exception exception) {
                Epos.LOGGER.warn("Bad weapon wear file " + file.getKey() + ": " + exception.getMessage());
            }
        }
        data = merged;
    }

    private static double number(String key, double fallback) {
        JsonElement value = data.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsDouble() : fallback;
    }

    private static double at(String key, int index, double fallback) {
        JsonElement value = data.get(key);
        if (value == null || !value.isJsonArray() || value.getAsJsonArray().isEmpty()) {
            return fallback;
        }
        var list = value.getAsJsonArray();
        return list.get(Math.clamp(index, 0, list.size() - 1)).getAsDouble();
    }

    public static double whole(ItemStack stack) {
        return stack.isEmpty() || !stack.isDamageableItem() ? 1.0 : 1.0 - stack.getDamageValue() / (double) Math.max(1, stack.getMaxDamage());
    }

    public static double holds(ItemStack stack) {
        return holds(whole(stack), number("worn_from", 0.75), number("worn_least", 0.55));
    }

    public static double holdsAt(double whole) {
        return holds(whole, number("worn_from", 0.75), number("worn_least", 0.55));
    }

    public static double honed() {
        return number("honed", 0.1);
    }

    public static double keen(float edge) {
        return holds(edge, number("edge_from", 0.5), number("edge_least", 0.5));
    }

    static double holds(double whole, double from, double least) {
        return whole >= from || from <= 0 ? 1.0 : least + (1 - least) * Math.max(0, whole) / from;
    }

    static void flesh(LivingEntity attacker) {
        wear(attacker, attacker.getMainHandItem(), number("flesh", 0.2), ItemStack.EMPTY);
    }

    static void struck(LivingEntity attacker, CombatDamage.Hit hit, List<CombatDamage.WornLayer> layers) {
        CombatDamage.WornLayer outer = null;
        for (CombatDamage.WornLayer layer : layers) {
            if (layer.column() >= 0 && layer.column() <= 2 && layer.stats().coverOf(hit.part()) != null
                    && (outer == null || layer.column() > outer.column())) {
                outer = layer;
            }
        }
        if (outer == null) {
            flesh(attacker);
            return;
        }
        double amount = at(hit.kind() == CombatDamage.STRIKE ? "blunt_layers" : "layers", outer.column(), 1.0);
        wear(attacker, attacker.getMainHandItem(), amount, outer.stack());
    }

    static void guarded(LivingEntity attacker, LivingEntity defender, ItemStack guard, boolean shield) {
        double amount = number(shield ? "shield" : "parried", 1.0);
        if (attacker != null) {
            wear(attacker, attacker.getMainHandItem(), amount, guard);
        }
        if (!shield && guard != null) {
            ModularTools.under(ModularTools.GUARD, () -> wear(defender, guard, amount, attacker == null ? ItemStack.EMPTY : attacker.getMainHandItem()));
        }
    }

    public static ItemStack metalPart(ItemStack stack) {
        String head = ModularTools.isTool(stack) ? ModularTools.in(stack, ToolSlots.HEAD) : null;
        return head == null ? stack : new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(head)));
    }

    private static void wear(LivingEntity owner, ItemStack stack, double amount, ItemStack against) {
        if (owner == null || owner.level().isClientSide() || stack == null || stack.isEmpty()
                || !stack.isDamageableItem() || stack.has(DataComponents.WEAPON) || amount <= 0) {
            return;
        }
        Metals.Metal own = Metals.of(metalPart(stack));
        Metals.Metal other = against.isEmpty() ? null : Metals.of(metalPart(against));
        if (own != null && other != null && own.hardness() > 0) {
            amount *= Math.clamp(other.hardness() / own.hardness(), at("hardness", 0, 0.5), at("hardness", 1, 2.0));
        }
        if (ModularTools.isTool(stack)) {
            String head = ModularTools.headKind(stack);
            HeadKinds.Kind kind = head == null ? null : HeadKinds.of(head);
            amount *= kind == null ? 1.0 : kind.wear();
        }
        amount *= Quality.wear(stack);
        int points = (int) amount;
        if (owner.getRandom().nextDouble() < amount - points) {
            points++;
        }
        if (points > 0) {
            stack.hurtAndBreak(points, owner, owner.getMainHandItem() == stack ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
    }
}
