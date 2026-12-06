package net.picklejar.ignemadferrum.combat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatDamageTest {
    private static final DamageProfile SWORD = new DamageProfile(1.2, 0.2, 1.2);
    private static final ArmorStats IRON_CHESTPLATE = new ArmorStats(new DamageProfile(50, 50, 55),
            Map.of(BodyPart.CHEST, new ArmorStats.Cover(1.0, 0.675), BodyPart.ABDOMEN, new ArmorStats.Cover(1.0, 0.54)),
            0.05, 0.05, 0.04);
    private static final ArmorStats GAMBESON = new ArmorStats(new DamageProfile(24, 32, 30),
            Map.of(BodyPart.CHEST, new ArmorStats.Cover(1.0, 0.35), BodyPart.ARM, new ArmorStats.Cover(1.0, 0.25)),
            0.02, 0, 0.01);

    @Test
    void unarmouredBodyTakesVanillaDamageTimesThePart() {
        CombatDamage.Hit hit = CombatDamage.resolve(6, SWORD, BodyPart.CHEST, List.of());
        assertEquals(6 * BodyPart.CHEST.damageMultiplier, hit.damage(), 1e-9);
        assertEquals(6 * BodyPart.NECK.damageMultiplier, CombatDamage.resolve(6, SWORD, BodyPart.NECK, List.of()).damage(), 1e-9);
    }

    @Test
    void penetrationRule() {
        assertEquals(1.0, CombatDamage.reduction(40, 50), 1e-9);   // short of the defense: nothing through
        assertEquals(0.75, CombatDamage.reduction(55, 50), 1e-9);  // 5 over: three quarters stopped
        assertEquals(0.5, CombatDamage.reduction(60, 50), 1e-9);   // 10 over: half
        assertEquals(0.0, CombatDamage.reduction(200, 50), 1e-9);  // far over: all through
        assertEquals(0.0, CombatDamage.reduction(10, 0), 1e-9);    // no defense
    }

    @Test
    void ironSwordAgainstAnIronChestplate() {
        // penetration short of the plate's defense on the chest: while the wearer has breath only the shock of the
        // blow's blunt share comes through (a quarter of it), the cut and the thrust are held
        double full = 6 * BodyPart.CHEST.damageMultiplier;
        double bluntShare = SWORD.strike() / SWORD.total();
        // (and what comes through is softened by how well the plate spreads a blow: its impact mitigation 0.675)
        double soak = 1 - 0.675 * 0.7;
        CombatDamage.Hit chest = CombatDamage.resolve(6, SWORD, BodyPart.CHEST, List.of(IRON_CHESTPLATE));
        assertEquals(full * bluntShare * 0.25 * soak, chest.damage(), 1e-9);
        // a winded wearer: plate lets a fifth of the cut and thrust through, and two fifths of the shock
        CombatDamage.Hit spent = CombatDamage.resolveLayers(6, SWORD, BodyPart.CHEST,
                List.of(new CombatDamage.WornLayer(IRON_CHESTPLATE, 2)), 1.0, true);
        // ... and never less than a quarter of the blow: a spent body cannot take it on its armour any more
        assertEquals(Math.max(full * ((1 - bluntShare) * 0.2 + bluntShare * 0.4 * soak), full * 0.25), spent.damage(), 1e-9);
        // the arm is not covered by the chestplate
        CombatDamage.Hit arm = CombatDamage.resolve(6, SWORD, BodyPart.ARM, List.of(IRON_CHESTPLATE));
        assertEquals(6 * BodyPart.ARM.damageMultiplier, arm.damage(), 1e-9);
    }

    @Test
    void layersAddUp() {
        double gambesonOnly = CombatDamage.resolve(9, SWORD, BodyPart.CHEST, List.of(GAMBESON)).damage();
        double bare = CombatDamage.resolve(9, SWORD, BodyPart.CHEST, List.of()).damage();
        assertTrue(gambesonOnly < bare);
        assertTrue(gambesonOnly > 0);
        double both = CombatDamage.resolve(9, SWORD, BodyPart.CHEST, List.of(IRON_CHESTPLATE, GAMBESON)).damage();
        assertTrue(both <= gambesonOnly);
    }

    @Test
    void bodyParts() {
        assertEquals(BodyPart.CROWN, BodyPart.at(0.97, 0, true));
        assertEquals(BodyPart.FACE, BodyPart.at(0.9, 0, true));
        assertEquals(BodyPart.SIDE_HEAD, BodyPart.at(0.9, 0, false));
        assertEquals(BodyPart.CHEST, BodyPart.at(0.7, 0.2, true));
        assertEquals(BodyPart.SHOULDER, BodyPart.at(0.75, 0.9, true));
        assertEquals(BodyPart.FOOT, BodyPart.at(0.02, 0, true));
        assertEquals(BodyPart.FOOT, BodyPart.byId("feet"));
    }
}
