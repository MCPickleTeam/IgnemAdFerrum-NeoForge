package net.picklejar.epos.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.guide.Guide;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.network.LockTargetS2C;
import net.picklejar.epos.network.SwingS2C;
import net.picklejar.epos.skills.Perk;
import net.picklejar.epos.skills.Skills;
import net.picklejar.epos.smithing.Heft;

public final class Swing {
    private static final int BASE_TICKS = 15;
    public static final double HIT_AT = 0.42;

    private static final Map<UUID, Active> ACTIVE = ServerState.perServer(new HashMap<>());
    private static final Map<UUID, Long> MASTER_UNTIL = ServerState.perServer(new HashMap<>());
    private static final int MASTER_WINDOW_TICKS = 24;
    private static final double MASTER_DAMAGE = 1.5;
    private static boolean striking;
    private static boolean masterStrike;
    private static double strikeBonus = 1.0;

    private static final class Active {
        final AttackDirection direction;
        final long start;
        final int hitTick;
        final int endTick;
        final boolean master;
        final double bonus;
        boolean struck;

        Active(AttackDirection direction, long start, int hitTick, int endTick, boolean master, double bonus) {
            this.master = master;
            this.bonus = bonus;
            this.direction = direction;
            this.start = start;
            this.hitTick = hitTick;
            this.endTick = endTick;
        }
    }

    private Swing() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Swing::onTick);
        NeoForge.EVENT_BUS.addListener((AttackEntityEvent event) -> {
            if (!striking && event.getTarget() instanceof LivingEntity
                    && !(event.getTarget() instanceof ArmorStand)) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                ACTIVE.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player
                    && event.getSource().getEntity() instanceof LivingEntity attacker
                    && event.getSource().getDirectEntity() == attacker && attacker != player
                    && attacker.distanceTo(player) < 6) {
                PacketDistributor.sendToPlayer(player, new LockTargetS2C(attacker.getId()));
            }
        });
    }

    public static boolean isStriking() {
        return striking;
    }

    public static boolean isMasterStrike() {
        return masterStrike;
    }

    public static void openMasterStrike(LivingEntity defender) {
        if (defender instanceof Player player) {
            int window = Skills.has(player, Perk.Kind.RIPOSTE) ? MASTER_WINDOW_TICKS * 3 / 2 : MASTER_WINDOW_TICKS;
            MASTER_UNTIL.put(player.getUUID(), player.level().getGameTime() + window);
        }
    }

    public static double masterDamage() {
        return strikeBonus;
    }

    public static int style(ItemStack weapon) {
        return CombatData.weapon(weapon).style();
    }

    public static int durationTicks(ItemStack weapon) {
        return durationTicks(weapon, 1.0);
    }

    public static int durationTicks(ItemStack weapon, double staminaRatio) {
        double speed = Math.max(0.3, Heft.speed(weapon));
        return Math.clamp(Math.round(BASE_TICKS / speed * Stamina.swingSlowdown(staminaRatio)), 8, 48);
    }

    public static int durationTicks(ItemStack weapon, double staminaRatio, ItemStack offhand) {
        double shield = Math.max(0.3, CombatData.shield(offhand).attackSpeed());
        return Math.clamp(Math.round(durationTicks(weapon, staminaRatio) / shield), 8, 60);
    }

    public static void start(ServerPlayer player, AttackDirection direction) {
        ItemStack weapon = player.getMainHandItem();
        if (!player.isAlive() || player.isSpectator() || player.isUsingItem()) {
            return;
        }
        long now = player.level().getGameTime();
        Active current = ACTIVE.get(player.getUUID());
        if (current != null && now - current.start < current.endTick) {
            return;
        }
        if (Stamina.winded(player)) {
            return;
        }
        if (CombatData.isWeapon(weapon) && Executition.tryStart(player)) {
            return;
        }
        AttackDirection.choose(player, direction);
        int duration = (int) Math.round(durationTicks(weapon, Stamina.ratio(player), player.getOffhandItem())
                * Wounds.swingSlowdown(player) * Skills.swingTime(player, weapon));
        boolean master = now <= MASTER_UNTIL.getOrDefault(player.getUUID(), Long.MIN_VALUE);
        MASTER_UNTIL.remove(player.getUUID());
        double bonus = master ? MASTER_DAMAGE : 1.0;
        Combos.Combo combo = master || !CombatData.isWeapon(weapon) ? null : Combos.starting(player, direction);
        if (combo != null) {
            master = true;
            bonus = combo.damage();
            duration = (int) Math.round(combo.durationTicks() * Wounds.swingSlowdown(player));
            Guide.did(player, "combo");
        }
        ACTIVE.put(player.getUUID(), new Active(direction, now, (int) Math.round(duration * (combo != null ? 0.5 : HIT_AT)),
                duration, master, bonus));
        WeaponStats stats = CombatData.weapon(weapon);
        Stamina.spend(player, (6.0 + stats.baseImpact() * 0.15) * direction.staminaCost
                * (1 + Stamina.armourCostIncrease(player))
                * Skills.swingCost(player, stats.style()) * Heft.stamina(player, weapon)
                * CombatData.shield(player.getOffhandItem()).attackStaminaCost());
        if (combo != null) {
            broadcast(player, SwingS2C.COMBO, direction, duration, Combos.index(combo));
        } else {
            broadcast(player, SwingS2C.ATTACK, direction, duration, style(weapon));
        }
    }

    public static void broadcast(LivingEntity entity, int kind, AttackDirection direction, int durationTicks,
            int style) {
        if (!entity.level().isClientSide()) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,
                    new SwingS2C(entity.getId(), kind, direction.ordinal(), durationTicks, style));
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Active active = ACTIVE.get(player.getUUID());
        if (active == null) {
            return;
        }
        long elapsed = player.level().getGameTime() - active.start;
        if (!active.struck && elapsed >= active.hitTick) {
            active.struck = true;
            strike(player, active.direction, active.master, active.bonus);
        }
        if (elapsed >= active.endTick) {
            ACTIVE.remove(player.getUUID());
        }
    }

    private static void strike(ServerPlayer player, AttackDirection direction, boolean master, double bonus) {
        WeaponStats stats = CombatData.weapon(player.getMainHandItem());
        BladeSweep.Mark mark = BladeSweep.sweep(player, direction, stats.reach(), stats.style(), entity -> true);
        LivingEntity target = mark == null ? null : mark.target();
        if (target != null && stats.style() == WeaponStats.POLEARM && mark.distance() < stats.reach() * 0.45) {
            bonus *= 0.5;
        }
        if (target == null) {
            if (player.level() instanceof ServerLevel level) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE,
                        SoundSource.PLAYERS, 0.8F, 0.9F + player.getRandom().nextFloat() * 0.2F);
            }
            Combos.broken(player);
            return;
        }
        if (target instanceof Mob foe && MobGuard.defends(foe, player, direction, master)) {
            Combos.broken(player);
            return;
        }
        striking = true;
        masterStrike = master;
        strikeBonus = bonus;
        float healthBefore = target.getHealth();
        try {
            player.attack(target);
            if (target.getHealth() < healthBefore) {
                Combos.landed(player, direction);
                Guide.did(player, "struck");
            } else {
                Combos.broken(player);
            }
            PacketDistributor.sendToPlayer(player, new LockTargetS2C(target.getId()));
        } finally {
            striking = false;
            masterStrike = false;
            strikeBonus = 1.0;
        }
    }

    private static Vec3 closestPoint(Entity entity, Vec3 from) {
        var box = entity.getBoundingBox();
        return new Vec3(Math.clamp(from.x, box.minX, box.maxX), Math.clamp(from.y, box.minY, box.maxY),
                Math.clamp(from.z, box.minZ, box.maxZ));
    }
}
