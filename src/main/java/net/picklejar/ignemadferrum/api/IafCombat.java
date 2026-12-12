package net.picklejar.ignemadferrum.api;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.combat.ArmorStats;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.combat.DamageProfile;
import net.picklejar.ignemadferrum.combat.WeaponStats;

/**
 * Read-only view of IAF's combat values for any item stack: what a weapon does and what a worn piece holds.
 * Values come from the combat data packs ({@code data/<ns>/combat/...}) and from the item itself (modular tools).
 *
 * @since 0.5.4
 */
public final class IafCombat {
    private IafCombat() {
    }

    /** damage of each kind, or defense against it */
    public record Damage(double thrust, double strike, double slash) {
    }

    /**
     * a weapon as IAF fights with it. style: one_handed, longsword, polearm, heavy, fists, shield
     */
    public record Weapon(Damage damage, double impact, double armorBreak, double reach, double speedMultiplier, String style) {
    }

    /** a worn piece: its defense, how much of each body part it covers (0..1), what it costs to wear */
    public record Armor(Damage defense, Map<String, Double> cover, double staminaCost, double attackSpeedPenalty,
            double movementSpeedPenalty) {
    }

    /** how IAF fights with this stack (an empty hand counts as fists) */
    public static Weapon weapon(ItemStack stack) {
        WeaponStats stats = CombatData.weapon(stack);
        return new Weapon(damage(stats.panel()), stats.baseImpact(), stats.armorBreak(), stats.reach(),
                stats.attackSpeedMultiplier(), style(stats.style()));
    }

    /** whether IAF treats this stack as a weapon */
    public static boolean isWeapon(ItemStack stack) {
        return CombatData.isWeapon(stack);
    }

    /** the armour values of this stack, or empty if it protects nothing */
    public static Optional<Armor> armor(ItemStack stack) {
        ArmorStats stats = CombatData.armor(stack);
        if (stats == ArmorStats.NONE) {
            return Optional.empty();
        }
        Map<String, Double> cover = new LinkedHashMap<>();
        stats.parts().forEach((part, c) -> cover.put(part.name().toLowerCase(java.util.Locale.ROOT), c.protection()));
        return Optional.of(new Armor(damage(stats.defense()), Map.copyOf(cover), stats.staminaCostIncrease(),
                stats.attackSpeedPenalty(), stats.movementSpeedPenalty()));
    }

    private static Damage damage(DamageProfile profile) {
        return new Damage(profile.thrust(), profile.strike(), profile.slash());
    }

    private static String style(int style) {
        return switch (style) {
            case WeaponStats.LONGSWORD -> "longsword";
            case WeaponStats.POLEARM -> "polearm";
            case WeaponStats.HEAVY -> "heavy";
            case WeaponStats.FISTS -> "fists";
            case WeaponStats.SHIELD -> "shield";
            default -> "one_handed";
        };
    }
}
