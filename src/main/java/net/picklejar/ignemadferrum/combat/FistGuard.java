package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.picklejar.ignemadferrum.network.SwingS2C;

/**
 * Guarding with bare fists (held right click with an empty hand, in a fight): the forearms take a blow from the
 * front. As with a weapon, a guard raised just as the blow comes is perfect: it stops it whole, staggers the attacker
 * and opens a master strike. Otherwise the arms stop half the blow, for stamina; out of stamina, the guard is beaten
 * down and the defender staggers.
 */
public final class FistGuard {
    private static final double MITIGATION = 0.5;
    private static final Map<UUID, Long> RAISED_SINCE = new HashMap<>();

    private FistGuard() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, FistGuard::onIncomingDamage);
    }

    public static void set(ServerPlayer player, boolean raised) {
        if (!raised || !player.getMainHandItem().isEmpty()) {
            RAISED_SINCE.remove(player.getUUID());
        } else if (!RAISED_SINCE.containsKey(player.getUUID())) {
            RAISED_SINCE.put(player.getUUID(), player.level().getGameTime());
            Swing.broadcast(player, SwingS2C.BLOCK, AttackDirection.of(player), 10, WeaponStats.FISTS);
        }
    }

    public static boolean raised(Player player) {
        return RAISED_SINCE.containsKey(player.getUUID()) && player.getMainHandItem().isEmpty();
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer defender) || !raised(defender)
                || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || event.getSource().getDirectEntity() != attacker || Swing.isMasterStrike()) {
            return;
        }
        Vec3 look = defender.getViewVector(1.0F).multiply(1, 0, 1).normalize();
        Vec3 to = attacker.position().subtract(defender.position()).multiply(1, 0, 1);
        if (to.lengthSqr() > 0.01 && to.normalize().dot(look) < 0.3) {
            return;                                            // from the side or behind: the fists do not cover it
        }
        long held = defender.level().getGameTime() - RAISED_SINCE.get(defender.getUUID());
        double impact = CombatData.weapon(attacker.getMainHandItem()).baseImpact();
        ServerLevel level = defender.level();
        if (held <= net.picklejar.ignemadferrum.skills.Skills.perfectWindow(defender) && Guard.guardsSide(defender, attacker)) {
            net.picklejar.ignemadferrum.skills.Skills.guarded(defender, WeaponStats.FISTS, true);
            event.setCanceled(true);
            Stamina.spend(defender, 4.0);
            Swing.openMasterStrike(defender);
            Stamina.spend(attacker, 15.0);
            Guard.stagger(attacker, 20);
            level.playSound(null, defender.getX(), defender.getY(), defender.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                    SoundSource.PLAYERS, 0.8F, 1.3F);
            Swing.broadcast(defender, SwingS2C.BLOCK, AttackDirection.of(defender), 10, WeaponStats.FISTS);
            Guard.tell(defender, "combat.iaf.perfect_block");
            Guard.tell(attacker, "combat.iaf.parried");
            return;
        }
        if (!Stamina.spend(defender, impact * 0.8 * (1 + Stamina.armourCostIncrease(defender))
                * net.picklejar.ignemadferrum.skills.Skills.blockCost(defender, WeaponStats.FISTS)
                * (net.picklejar.ignemadferrum.skills.Skills.has(attacker, net.picklejar.ignemadferrum.skills.Perk.Kind.BRUTE) ? 1.25 : 1.0))) {
            RAISED_SINCE.remove(defender.getUUID());
            Guard.stagger(defender, 25);
            Guard.tell(defender, "combat.iaf.guard_broken");
            return;
        }
        event.setAmount((float) (event.getAmount() * (1 - MITIGATION)));
        net.picklejar.ignemadferrum.skills.Skills.guarded(defender, WeaponStats.FISTS, false);
        Stamina.spend(attacker, 6.0 + impact * 0.15);
        level.playSound(null, defender.getX(), defender.getY(), defender.getZ(), SoundEvents.PLAYER_ATTACK_WEAK,
                SoundSource.PLAYERS, 0.9F, 0.9F);
        Swing.broadcast(defender, SwingS2C.BLOCK, AttackDirection.of(defender), 10, WeaponStats.FISTS);
    }
}
