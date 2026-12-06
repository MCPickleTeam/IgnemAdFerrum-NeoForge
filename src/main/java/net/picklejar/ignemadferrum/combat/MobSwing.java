package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.picklejar.ignemadferrum.network.SwingS2C;

/**
 * Humanoid foes swing like the player does, as in Kingdom Come: instead of the vanilla instant hit, a foe in reach
 * winds up a blow from a side or from above (everyone sees it on its body, and the player it is aimed at sees where
 * it comes from), and it lands partway through, if the player is still in reach and in front. That is the moment to
 * block (perfectly, just before it lands), to dodge, or to step back.
 */
public final class MobSwing {
    private static final int DURATION_TICKS = 22;
    /** A foe keeps this share of its breath back for guarding: below it, it stops attacking and recovers. */
    static final double RESERVE = 0.2;
    /** The blow lands at this share of the swing (the client times its warning by the same share). */
    public static final double HIT_AT = 0.6;
    /** After a blow a foe waits this long, and up to as long again at random, before the next: no endless flurry. */
    private static final int COOLDOWN_TICKS = 30;
    /** Bare hands and claws still reach this far (a foe leans into its blow). */
    private static final double MIN_REACH = 1.8;
    /** Weapons longer than this let a foe strike from further than vanilla would. */
    private static final double LONG_REACH = 2.4;

    private static final Map<Mob, Active> ACTIVE = new HashMap<>();
    private static final Map<Mob, Long> LAST_END = new HashMap<>();
    private static boolean striking;

    private record Active(Player target, AttackDirection direction, long start, int duration) {}

    private MobSwing() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, MobSwing::onMobAttack);
        NeoForge.EVENT_BUS.addListener(MobSwing::onTick);
    }

    /** The vanilla hit of a humanoid foe on a player becomes the start of a swing. */
    private static void onMobAttack(LivingIncomingDamageEvent event) {
        if (striking || !(event.getEntity() instanceof Player player)
                || !(event.getSource().getEntity() instanceof Mob mob) || event.getSource().getDirectEntity() != mob
                || !event.getSource().is(DamageTypes.MOB_ATTACK)
                || !mob.getType().builtInRegistryHolder().is(CombatDamage.HUMANOID)) {
            return;
        }
        event.setCanceled(true);
        long now = mob.level().getGameTime();
        if (ACTIVE.containsKey(mob) || now < LAST_END.getOrDefault(mob, Long.MIN_VALUE)) {
            return;
        }
        if (attackingOther(player, mob) || BeastLunge.attackingOther(player, mob)) {
            return;                                            // one at a time: another foe is already swinging at them
        }
        begin(mob, player);
    }

    /**
     * A foe winds up a blow, if it has the breath: a winded foe cannot swing at all, a tired one swings slower, and
     * every blow costs it stamina as a player's does (more in heavy armour).
     */
    private static void begin(Mob mob, Player target) {
        if (Stamina.catchingBreath(mob)) {
            return;                                            // catching its breath, or keeping some to guard with
        }
        WeaponStats stats = CombatData.weapon(mob.getMainHandItem());
        Stamina.spend(mob, (6.0 + stats.baseImpact() * 0.15) * (1 + Stamina.armourCostIncrease(mob)) * Stamina.clumsiness(mob));
        int duration = (int) Math.round(DURATION_TICKS * Stamina.swingSlowdown(Stamina.ratio(mob)));
        AttackDirection[] choices = {AttackDirection.LEFT, AttackDirection.RIGHT, AttackDirection.TOP};
        AttackDirection direction = choices[mob.getRandom().nextInt(choices.length)];
        AttackDirection.choose(mob, direction);               // so a parry can be judged against it
        ACTIVE.put(mob, new Active(target, direction, mob.level().getGameTime(), duration));
        Swing.broadcast(mob, SwingS2C.ATTACK, direction, duration, Swing.style(mob.getMainHandItem()));
    }

    /** Whether a foe other than this one is swinging at the player right now. */
    static boolean attackingOther(Player target, Mob except) {
        for (Map.Entry<Mob, Active> entry : ACTIVE.entrySet()) {
            if (entry.getKey() != except && entry.getValue().target() == target) {
                return true;
            }
        }
        return false;
    }

    /** A foe with a long weapon strikes from its own reach, not waiting to stand as close as a vanilla foe does. */
    static void reachFor(Mob mob, Player target) {
        WeaponStats stats = CombatData.weapon(mob.getMainHandItem());
        long now = mob.level().getGameTime();
        if (stats.reach() <= LONG_REACH || ACTIVE.containsKey(mob)
                || now < LAST_END.getOrDefault(mob, Long.MIN_VALUE) || attackingOther(target, mob)
                || !BladeSweep.within(mob, target, stats.reach() - 0.25) || !mob.hasLineOfSight(target)) {
            return;
        }
        answer(mob, target);
    }

    /** A foe that just blocked answers with a blow at once (no waiting for its next vanilla attack). */
    static void answer(Mob mob, Player target) {
        if (ACTIVE.containsKey(mob)) {
            return;
        }
        begin(mob, target);
    }

    private static void onTick(ServerTickEvent.Post event) {
        Iterator<Map.Entry<Mob, Active>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Mob, Active> entry = it.next();
            Mob mob = entry.getKey();
            Active active = entry.getValue();
            long elapsed = mob.level().getGameTime() - active.start();
            if (!mob.isAlive() || mob.isRemoved() || elapsed > active.duration()) {
                it.remove();
                // a trained foe takes its time; a bandit is eager and swings again soon, wasting its breath
                int pause = Stamina.novice(mob) ? COOLDOWN_TICKS / 2 : COOLDOWN_TICKS;
                LAST_END.put(mob, mob.level().getGameTime() + pause + mob.getRandom().nextInt(pause));
                continue;
            }
            if (elapsed == Math.round(active.duration() * HIT_AT)) {
                strike(mob, active.target(), active.direction());
            }
        }
        LAST_END.keySet().removeIf(mob -> mob.isRemoved());
    }

    private static void strike(Mob mob, Player target, AttackDirection direction) {
        WeaponStats stats = CombatData.weapon(mob.getMainHandItem());
        double reach = Math.max(MIN_REACH, stats.reach()) + 0.1;
        boolean hits = target.isAlive() && mob.level() instanceof ServerLevel
                && BladeSweep.sweep(mob, direction, reach, stats.style(), entity -> entity == target) != null;
        if (!hits || !(mob.level() instanceof ServerLevel level)) {
            if (mob.level() instanceof ServerLevel level) {
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE,
                        SoundSource.HOSTILE, 0.7F, 0.8F);
            }
            return;
        }
        striking = true;
        try {
            mob.doHurtTarget(level, target);
        } finally {
            striking = false;
        }
    }
}
