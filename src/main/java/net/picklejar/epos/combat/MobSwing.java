package net.picklejar.epos.combat;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.network.SwingS2C;
import net.picklejar.epos.settings.Features;

public final class MobSwing {
    private static final int DURATION_TICKS = 22;
    static final double RESERVE = 0.2;
    public static final double HIT_AT = 0.6;
    private static final int COOLDOWN_TICKS = 30;
    private static final double MIN_REACH = 1.8;
    private static final double LONG_REACH = 2.4;

    private static final Map<Mob, Active> ACTIVE = ServerState.perServer(new HashMap<>());
    private static final Map<Mob, Long> LAST_END = ServerState.perServer(new HashMap<>());
    private static boolean striking;

    private record Active(LivingEntity target, AttackDirection direction, long start, int duration) {}

    private MobSwing() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, MobSwing::onMobAttack);
        NeoForge.EVENT_BUS.addListener(MobSwing::onTick);
    }

    private static void onMobAttack(LivingIncomingDamageEvent event) {
        if (striking || !directional(event.getEntity())
                || !(event.getSource().getEntity() instanceof Mob mob) || event.getSource().getDirectEntity() != mob
                || !event.getSource().is(DamageTypes.MOB_ATTACK)
                || !mob.typeHolder().is(CombatDamage.HUMANOID) && !mob.typeHolder().is(CombatDamage.CLAWED)) {
            return;
        }
        event.setCanceled(true);
        swipe(mob, event.getEntity());
    }

    public static boolean directional(LivingEntity target) {
        return target instanceof Player || Features.on(Features.Feature.MOBS_DIRECTIONAL);
    }

    public static boolean swipe(Mob mob, LivingEntity target) {
        if (ACTIVE.containsKey(mob) || mob.level().getGameTime() < LAST_END.getOrDefault(mob, Long.MIN_VALUE)
                || attackingOther(target, mob) || BeastLunge.attackingOther(target, mob)) {
            return false;
        }
        begin(mob, target);
        return ACTIVE.containsKey(mob);
    }

    public static void warn(Mob mob, LivingEntity target, AttackDirection direction, int ticksToHit) {
        Stamina.spend(mob, 12.0);
        AttackDirection.choose(mob, direction);
        aim(mob, target, direction, (int) Math.round(ticksToHit / HIT_AT), CombatData.weapon(mob).style());
    }

    static void aim(Mob mob, LivingEntity target, AttackDirection direction, int duration, int style) {
        Threat.attacks(mob, target);
        PacketDistributor.sendToPlayersTrackingEntity(mob,
                new SwingS2C(mob.getId(), SwingS2C.ATTACK, direction.ordinal(), duration, style, target.getId()));
    }

    public static void land(Mob mob, LivingEntity target, AttackDirection direction) {
        AttackDirection.choose(mob, direction);
        hit(mob, target);
    }

    private static void begin(Mob mob, LivingEntity target) {
        if (Stamina.catchingBreath(mob)) {
            return;
        }
        MobGuard.notice(mob, target);
        WeaponStats stats = CombatData.weapon(mob);
        Stamina.spend(mob, (6.0 + stats.baseImpact() * 0.15) * (1 + Stamina.armourCostIncrease(mob)) * Stamina.clumsiness(mob));
        int duration = (int) Math.round(DURATION_TICKS * Stamina.swingSlowdown(Stamina.ratio(mob))
                * net.picklejar.epos.smithing.Heft.time(mob, mob.getMainHandItem()));
        AttackDirection[] choices = {AttackDirection.LEFT, AttackDirection.RIGHT, AttackDirection.TOP};
        AttackDirection direction = choices[mob.getRandom().nextInt(mob.typeHolder().is(CombatDamage.CLAWED) ? 2 : choices.length)];
        AttackDirection.choose(mob, direction);
        ACTIVE.put(mob, new Active(target, direction, mob.level().getGameTime(), duration));
        aim(mob, target, direction, duration, stats.style());
    }

    public static boolean resting(Mob mob) {
        return !ACTIVE.containsKey(mob) && mob.level().getGameTime() < LAST_END.getOrDefault(mob, Long.MIN_VALUE);
    }

    public static boolean attackingOther(LivingEntity target, Mob except) {
        if (!(target instanceof Player)) {
            return false;
        }
        for (Map.Entry<Mob, Active> entry : ACTIVE.entrySet()) {
            if (entry.getKey() != except && entry.getValue().target() == target) {
                return true;
            }
        }
        return false;
    }

    static void reachFor(Mob mob, LivingEntity target) {
        WeaponStats stats = CombatData.weapon(mob.getMainHandItem());
        long now = mob.level().getGameTime();
        if (stats.reach() <= LONG_REACH || ACTIVE.containsKey(mob)
                || now < LAST_END.getOrDefault(mob, Long.MIN_VALUE) || attackingOther(target, mob)
                || !BladeSweep.within(mob, target, stats.reach() - 0.25) || !mob.hasLineOfSight(target)) {
            return;
        }
        answer(mob, target);
    }

    static void answer(Mob mob, LivingEntity target) {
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

    private static void strike(Mob mob, LivingEntity target, AttackDirection direction) {
        WeaponStats stats = CombatData.weapon(mob);
        double reach = Math.max(MIN_REACH, stats.reach()) + 0.1;
        boolean hits = target.isAlive() && mob.level() instanceof ServerLevel
                && BladeSweep.sweep(mob, direction, reach, stats.style(), entity -> entity == target) != null;
        if (!hits) {
            if (mob.level() instanceof ServerLevel level) {
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE,
                        SoundSource.HOSTILE, 0.7F, 0.8F);
            }
            return;
        }
        if (target instanceof Mob foe && MobGuard.defends(foe, mob, direction, false)) {
            return;
        }
        hit(mob, target);
    }

    private static void hit(Mob mob, LivingEntity target) {
        if (!(mob.level() instanceof ServerLevel level)) {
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
