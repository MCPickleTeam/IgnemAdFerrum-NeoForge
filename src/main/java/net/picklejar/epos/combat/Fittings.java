package net.picklejar.epos.combat;

import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.smithing.Heft;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.Quality;
import net.picklejar.epos.smithing.Smithing;
import net.picklejar.epos.smithing.ToolSlots;

public final class Fittings {
    public record Guarding(double block, double cost, double window) {
        public static final Guarding NONE = new Guarding(0, 0, 0);
    }

    public record Defence(double block, double cost, double window) {
    }

    private Fittings() {
    }

    public static Defence of(ItemStack weapon) {
        WeaponStats stats = CombatData.weapon(weapon);
        double block = stats.blockImpactMitigation() * WeaponWear.holds(weapon) * Quality.effect("block", factor(weapon, ToolSlots.HEAD));
        double cost = 1;
        double window = 0;
        if (ModularTools.isTool(weapon)) {
            for (ToolSlots.Slot slot : ToolSlots.all()) {
                if (slot.guarding() != Guarding.NONE && ModularTools.in(weapon, slot.id()) != null) {
                    double effect = Quality.effect("fitting", factor(weapon, slot.id())) * WeaponWear.holdsAt(1 - ModularTools.partWear(weapon, slot.id()));
                    block += slot.guarding().block() * effect * Heft.stops(weapon, slot.id());
                    cost += slot.guarding().cost() * effect;
                    window += slot.guarding().window() * effect * Heft.covers(weapon, slot.id());
                }
            }
        } else {
            for (String fitting : stats.fittings()) {
                ToolSlots.Slot slot = ToolSlots.of(fitting);
                if (slot != null) {
                    block += slot.guarding().block();
                    cost += slot.guarding().cost();
                    window += slot.guarding().window();
                }
            }
        }
        return new Defence(Math.clamp(block, 0, 0.95), Math.max(0.3, cost), window);
    }

    public static double impact(ItemStack weapon) {
        WeaponStats stats = CombatData.weapon(weapon);
        DamageProfile panel = stats.panel();
        boolean blunt = panel.strike() > panel.thrust() && panel.strike() > panel.slash();
        double heft = ModularTools.isTool(weapon) ? Heft.impact(weapon) : 1;
        return stats.baseImpact() * heft * (0.5 + 0.5 * WeaponWear.holds(weapon)) * (blunt ? Quality.effect("impact", factor(weapon, ToolSlots.HEAD)) : 1);
    }

    private static float factor(ItemStack weapon, String slot) {
        if (ModularTools.isTool(weapon)) {
            return ModularTools.partFactor(weapon, slot);
        }
        return weapon.has(Smithing.QUALITY.get()) && slot.equals(ToolSlots.HEAD) ? Quality.factor(weapon) : 1F;
    }
}
