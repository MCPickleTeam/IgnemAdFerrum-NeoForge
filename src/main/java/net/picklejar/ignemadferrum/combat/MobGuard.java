package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
import net.picklejar.ignemadferrum.network.SwingS2C;

/**
 * How armed humanoid foes defend, as in Kingdom Come. A foe fighting a player holds its guard on one side and moves
 * it to where the player's own weapon points (their pick on the rose), but only after a moment to read it: a blow from
 * the guarded side is blocked, one from another side lands. So a feint works: point one way, then swing from another
 * just before striking. A foe that blocks may answer at once with a blow of its own; one caught unguarded may jump
 * back instead. A staggered foe cannot guard, and a master strike goes round any guard. Everyone sees the foe's guard
 * as its stance, and the player locked on it also sees the guarded side on the rose.
 */
public final class MobGuard {
    private static final double FIGHT_RANGE = 7.0;
    private static final double RIPOSTE_CHANCE = 0.15;
    private static final double DODGE_CHANCE = 0.06;
    private static final double BLOCKED_COST = 5.0;

    private static final Map<Mob, State> STATES = new HashMap<>();
    private static final java.util.Set<Mob> CIRCLING = new java.util.HashSet<>();

    private static final class State {
        /** How long this foe takes to read the player's weapon, and how often it catches a blow on its guard. */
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

    /** What humanoid foes may carry when they appear (vanilla weapons are gone): the rusty sets. */
    private static final Map<String, List<String>> ARMS = Map.of(
            "zombie", List.of("rusty_hunting_sword", "rusty_short_sword", "rusty_mace"),
            "husk", List.of("rusty_mace", "rusty_short_sword"),
            "zombie_villager", List.of("rusty_hunting_sword", "rusty_mace"),
            "vindicator", List.of("rusty_longsword", "rusty_mace"),
            "piglin", List.of("rusty_short_sword", "rusty_hunting_sword"),
            "piglin_brute", List.of("rusty_halberd"),
            "zombified_piglin", List.of("rusty_short_sword"),
            "wither_skeleton", List.of("rusty_longsword"));

    private MobGuard() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(MobGuard::onTick);
    }

    /** A humanoid foe newly in the world may be armed (half the time; always for those that fight with weapons). */
    public static void arm(Mob mob) {
        if (!mob.getMainHandItem().isEmpty()) {
            return;
        }
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
        List<String> choices = ARMS.get(type);
        if (choices == null) {
            return;
        }
        boolean always = type.equals("vindicator") || type.equals("piglin_brute") || type.equals("wither_skeleton");
        if (!always && mob.getRandom().nextFloat() > 0.5F) {
            return;
        }
        String id = choices.get(mob.getRandom().nextInt(choices.size()));
        mob.setItemSlot(EquipmentSlot.MAINHAND, net.picklejar.ignemadferrum.smithing.RustyGear.make("iaf:" + id, mob.getRandom()));
        mob.setDropChance(EquipmentSlot.MAINHAND, 0.15F);
    }

    private static boolean armed(Mob mob) {
        return CombatData.isWeapon(mob.getMainHandItem());
    }

    /** Foes fighting a player read their weapon and move their guard to it, a moment late. */
    private static void onTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.tickCount % 5 != 0) {
                continue;
            }
            for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(FIGHT_RANGE),
                    mob -> mob.getTarget() == player
                            && mob.getType().builtInRegistryHolder().is(CombatDamage.HUMANOID))) {
                if (armed(mob)) {
                    STATES.computeIfAbsent(mob, m -> {
                        // foes differ: a slow, clumsy one reads late and blocks less (0.5 to 1.1 s, 45 to 70 %)
                        // a bandit is a peasant with a blade: slow to read the player, a poor hand at guarding
                        double skill = m.getRandom().nextDouble() * (Stamina.novice(m) ? 0.35 : 1.0);
                        return new State(22 - (int) Math.round(skill * 12), 0.45 + skill * 0.25);
                    });
                } else {
                    CIRCLING.add(mob);
                }
            }
        }
        // the unarmed ones too wait their turn round the player while another swings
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
            // while another foe swings at the player, the others circle them, waiting their turn
            if (MobSwing.attackingOther(player, mob) && mob.distanceTo(player) < 4.5) {
                mob.getMoveControl().strafe(-0.2F, (mob.getId() % 2 == 0 ? 0.6F : -0.6F));
            } else if (Swing.style(mob.getMainHandItem()) == WeaponStats.POLEARM && mob.distanceTo(player) < 1.8) {
                mob.getMoveControl().strafe(-0.6F, 0.0F);             // a polearm keeps its foe at the end of the haft
            }
            if (Stamina.catchingBreath(mob)) {
                mob.getMoveControl().strafe(-0.7F, (mob.getId() % 2 == 0 ? 0.3F : -0.3F)); // backs off to catch its breath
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

    /** Whether a foe is off balance now (staggered). */
    static boolean isStaggered(Mob mob) {
        State state = STATES.get(mob);
        return state != null && mob.level().getGameTime() < state.staggeredUntil;
    }

    /** A foe knocked off balance cannot guard for a while. */
    static void staggered(Mob mob, int ticks) {
        State state = STATES.get(mob);
        if (state != null) {
            state.staggeredUntil = mob.level().getGameTime() + ticks;
        }
    }

    /**
     * A player's blow is about to land on a foe: whether the foe defends it (a block or a jump back), and if so what
     * happens. True if the blow is stopped.
     */
    static boolean defends(Mob mob, ServerPlayer attacker, AttackDirection direction, boolean master) {
        State state = STATES.get(mob);
        long now = mob.level().getGameTime();
        if (state == null || master || now < state.staggeredUntil || !armed(mob)
                || !(mob.level() instanceof ServerLevel level)) {
            return false;
        }
        if (Stamina.winded(mob)) {
            return false;                                      // out of breath: no guard, no jump
        }
        // a shield in the other hand catches what comes at its face from any side, and more often than a blade
        ItemStack offhand = mob.getOffhandItem();
        boolean shielded = CombatData.isShield(offhand) && Guard.withinShield(mob, attacker, CombatData.shield(offhand));
        double chance = state.blockChance + (shielded ? 0.25 : 0.0);
        if ((state.guard == direction || shielded) && mob.getRandom().nextDouble() < chance) {
            // holding the blow costs the foe breath, as it does a player; without it the guard is beaten down
            double impact = CombatData.weapon(attacker.getMainHandItem()).baseImpact();
            double mitigation = shielded ? CombatData.shield(offhand).blockImpactMitigation()
                    : CombatData.weapon(mob.getMainHandItem()).blockImpactMitigation();
            double cost = impact * (1.0 - mitigation * 0.5)
                    * (1 + Stamina.armourCostIncrease(mob));
            if (!Stamina.spend(mob, cost * (Stamina.novice(mob) ? 1.5 : 1.0))) {
                Guard.stagger(mob, 25);
                Guard.tell(attacker, "combat.iaf.foe_guard_broken");
                return false;
            }
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SHIELD_BLOCK.value(),
                    SoundSource.HOSTILE, 0.9F, 1.0F + mob.getRandom().nextFloat() * 0.2F);
            Swing.broadcast(mob, SwingS2C.BLOCK, state.guard, 10, Swing.style(mob.getMainHandItem()));
            Guard.sparks(mob, false);
            Stamina.spend(attacker, BLOCKED_COST);
            Guard.tell(attacker, "combat.iaf.foe_blocked");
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
            Guard.tell(attacker, "combat.iaf.foe_dodged");
            return true;
        }
        return false;
    }

    /** The side a foe guards, for its client stance (null if it is not fighting). */
    public static AttackDirection guardOf(Mob mob) {
        State state = STATES.get(mob);
        return state == null ? null : state.guard;
    }
}
