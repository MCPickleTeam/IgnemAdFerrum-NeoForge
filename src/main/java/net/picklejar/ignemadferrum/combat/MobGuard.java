package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.SwingS2C;

public final class MobGuard {
    private static final double FIGHT_RANGE = 7.0;
    private static final double RIPOSTE_CHANCE = 0.15;
    private static final double DODGE_CHANCE = 0.06;
    private static final double BLOCKED_COST = 5.0;

    private static final Map<Mob, State> STATES = ServerState.perServer(new HashMap<>());
    private static final Set<Mob> CIRCLING = ServerState.perServer(new HashSet<>());

    private static final class State {
        final int reactionTicks;
        final double blockChance;
        AttackDirection guard = AttackDirection.RIGHT;
        AttackDirection seen = AttackDirection.RIGHT;
        long seenSince;
        long staggeredUntil;

        State(int reactionTicks, double blockChance) {
            this.reactionTicks = reactionTicks;
            this.blockChance = blockChance;
        }
    }

    private MobGuard() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(MobGuard::onTick);
    }

    public static void arm(Mob mob) {
        if (mob.getMainHandItem().isEmpty()) {
            net.picklejar.ignemadferrum.smithing.Arms.arm(mob);
        }
    }

    private static boolean armed(Mob mob) {
        return CombatData.isWeapon(mob.getMainHandItem());
    }

    private static void onTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.tickCount % 5 != 0) {
                continue;
            }
            for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(FIGHT_RANGE),
                    mob -> mob.getTarget() == player
                            && mob.typeHolder().is(CombatDamage.HUMANOID))) {
                if (armed(mob)) {
                    STATES.computeIfAbsent(mob, m -> {
                        double skill = m.getRandom().nextDouble() * (Stamina.novice(m) ? 0.35 : 1.0);
                        return new State(22 - (int) Math.round(skill * 12), 0.45 + skill * 0.25);
                    });
                } else {
                    CIRCLING.add(mob);
                }
            }
        }
        CIRCLING.removeIf(mob -> !mob.isAlive() || mob.isRemoved() || armed(mob)
                || !(mob.getTarget() instanceof Player player) || mob.distanceTo(player) > FIGHT_RANGE);
        for (Mob mob : CIRCLING) {
            Player player = (Player) mob.getTarget();
            if (MobSwing.attackingOther(player, mob) && mob.distanceTo(player) < 4.5) {
                mob.getMoveControl().strafe(-0.2F, (mob.getId() % 2 == 0 ? 0.6F : -0.6F));
            }
        }
        Iterator<Map.Entry<Mob, State>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Mob, State> entry = it.next();
            Mob mob = entry.getKey();
            State state = entry.getValue();
            if (!mob.isAlive() || mob.isRemoved() || !(mob.getTarget() instanceof Player player)
                    || mob.distanceTo(player) > FIGHT_RANGE || !armed(mob)) {
                it.remove();
                continue;
            }
            if (MobSwing.attackingOther(player, mob) && mob.distanceTo(player) < 4.5) {
                mob.getMoveControl().strafe(-0.2F, (mob.getId() % 2 == 0 ? 0.6F : -0.6F));
            } else if (Swing.style(mob.getMainHandItem()) == WeaponStats.POLEARM && mob.distanceTo(player) < 1.8) {
                mob.getMoveControl().strafe(-0.6F, 0.0F);
            }
            if (Stamina.catchingBreath(mob)) {
                mob.getMoveControl().strafe(-0.7F, (mob.getId() % 2 == 0 ? 0.3F : -0.3F));
            } else {
                MobSwing.reachFor(mob, player);
            }
            long now = mob.level().getGameTime();
            AttackDirection pointed = AttackDirection.of(player);
            if (pointed != state.seen) {
                state.seen = pointed;
                state.seenSince = now;
            }
            if (state.guard != state.seen && now - state.seenSince >= state.reactionTicks && now >= state.staggeredUntil) {
                state.guard = state.seen;
                PacketDistributor.sendToPlayersTrackingEntity(mob, new SwingS2C(mob.getId(), SwingS2C.STANCE,
                        state.guard.ordinal(), 0, Swing.style(mob.getMainHandItem())));
            }
        }
    }

    static boolean isStaggered(Mob mob) {
        State state = STATES.get(mob);
        return state != null && mob.level().getGameTime() < state.staggeredUntil;
    }

    static void staggered(Mob mob, int ticks) {
        State state = STATES.get(mob);
        if (state != null) {
            state.staggeredUntil = mob.level().getGameTime() + ticks;
        }
    }

    static boolean defends(Mob mob, ServerPlayer attacker, AttackDirection direction, boolean master) {
        State state = STATES.get(mob);
        long now = mob.level().getGameTime();
        if (state == null || master || now < state.staggeredUntil || !armed(mob)
                || !(mob.level() instanceof ServerLevel level)) {
            return false;
        }
        if (Stamina.winded(mob)) {
            return false;
        }
        ItemStack offhand = mob.getOffhandItem();
        boolean shielded = CombatData.isShield(offhand) && Guard.withinShield(mob, attacker, CombatData.shield(offhand));
        double chance = state.blockChance + (shielded ? 0.25 : 0.0);
        if ((state.guard == direction || shielded) && mob.getRandom().nextDouble() < chance) {
            double impact = CombatData.weapon(attacker.getMainHandItem()).baseImpact();
            double mitigation = shielded ? CombatData.shield(offhand).blockImpactMitigation()
                    : CombatData.weapon(mob.getMainHandItem()).blockImpactMitigation();
            double cost = impact * (1.0 - mitigation * 0.5)
                    * (1 + Stamina.armourCostIncrease(mob));
            if (!Stamina.spend(mob, cost * (Stamina.novice(mob) ? 1.5 : 1.0))) {
                Guard.stagger(mob, 25);
                return false;
            }
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SHIELD_BLOCK.value(),
                    SoundSource.HOSTILE, 0.9F, 1.0F + mob.getRandom().nextFloat() * 0.2F);
            Swing.broadcast(mob, SwingS2C.BLOCK, state.guard, 10, Swing.style(mob.getMainHandItem()));
            Guard.sparks(mob, false);
            Stamina.spend(attacker, BLOCKED_COST);
            if (mob.getRandom().nextDouble() < RIPOSTE_CHANCE) {
                MobSwing.answer(mob, attacker);
            }
            return true;
        }
        if (state.guard != direction && mob.getRandom().nextDouble() < DODGE_CHANCE && mob.onGround()) {
            Stamina.spend(mob, Dodge.COST * (1 + Stamina.armourCostIncrease(mob)) * Stamina.clumsiness(mob));
            Vec3 away = mob.position().subtract(attacker.position()).multiply(1, 0, 1).normalize().scale(0.7);
            mob.setDeltaMovement(away.x, 0.25, away.z);
            mob.hurtMarked = true;
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE,
                    SoundSource.HOSTILE, 0.7F, 1.3F);
            return true;
        }
        return false;
    }

    public static AttackDirection guardOf(Mob mob) {
        State state = STATES.get(mob);
        return state == null ? null : state.guard;
    }
}
