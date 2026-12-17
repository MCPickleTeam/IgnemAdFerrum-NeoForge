package net.picklejar.ignemadferrum.combat;

import net.minecraft.core.registries.BuiltInRegistries;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.SwingS2C;

/**
 * How beasts fight (wolves, spiders, bears, boars): instead of the vanilla bite on touch, a beast gathers itself (a
 * growl, a moment crouched), then springs at the player, and bites or mauls when it reaches them. The player it is
 * aimed at sees it coming from the front, as a thrust: it can be blocked (perfectly, just as the beast lands), dodged
 * aside, or met with a blow. A beast that misses lands past or short and needs a moment before it springs again.
 */
public final class BeastLunge {
    // beasts that spring at their prey; data-pack tag iaf:beast
    public static final TagKey<EntityType<?>> BEAST =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "beast"));
    private static final int DURATION_TICKS = 20;
    // when it springs, and the stretch (ticks) in which it bites if it reaches its prey
    private static final int LEAP_AT = 7;
    private static final int BITE_FROM = (int) Math.round(DURATION_TICKS * MobSwing.HIT_AT) - 1;
    private static final int BITE_UNTIL = BITE_FROM + 4;
    private static final int COOLDOWN_TICKS = 24;
    private static final double LEAP_SPEED = 0.62;

    private static final Map<Mob, Lunge> ACTIVE = ServerState.perServer(new HashMap<>());
    private static final Map<Mob, Long> LAST_END = ServerState.perServer(new HashMap<>());
    private static boolean biting;

    private static final class Lunge {
        final Player target;
        final long start;
        boolean bitten;

        Lunge(Player target, long start) {
            this.target = target;
            this.start = start;
        }
    }

    private BeastLunge() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, BeastLunge::onBeastAttack);
        NeoForge.EVENT_BUS.addListener(BeastLunge::onTick);
    }

    // the vanilla bite of a beast on a player becomes the start of a spring
    private static void onBeastAttack(LivingIncomingDamageEvent event) {
        if (biting || !(event.getEntity() instanceof Player player)
                || !(event.getSource().getEntity() instanceof Mob beast) || event.getSource().getDirectEntity() != beast
                || !event.getSource().is(DamageTypes.MOB_ATTACK) || !beast.typeHolder().is(BEAST)) {
            return;
        }
        event.setCanceled(true);
        start(beast, player);
    }

    private static void start(Mob beast, Player player) {
        long now = beast.level().getGameTime();
        if (ACTIVE.containsKey(beast) || now - LAST_END.getOrDefault(beast, Long.MIN_VALUE / 2) < COOLDOWN_TICKS
                || MobSwing.attackingOther(player, beast) || attackingOther(player, beast)) {
            return;
        }
        if (Stamina.winded(beast)) {
            return;  // panting: no spring in it
        }
        Stamina.spend(beast, 16.0);
        AttackDirection.choose(beast, AttackDirection.THRUST);
        ACTIVE.put(beast, new Lunge(player, now));
        beast.getNavigation().stop();
        if (beast.level() instanceof ServerLevel level) {
            level.playSound(null, beast.getX(), beast.getY(), beast.getZ(), growl(beast), SoundSource.HOSTILE, 0.9F,
                    0.8F + beast.getRandom().nextFloat() * 0.2F);
        }
        Swing.broadcast(beast, SwingS2C.ATTACK, AttackDirection.THRUST, DURATION_TICKS, WeaponStats.ONE_HANDED);
    }

    // whether a beast other than this one is springing at the player right now
    static boolean attackingOther(Player target, Mob except) {
        for (Map.Entry<Mob, Lunge> entry : ACTIVE.entrySet()) {
            if (entry.getKey() != except && entry.getValue().target == target) {
                return true;
            }
        }
        return false;
    }

    private static SoundEvent growl(Mob beast) {
        String path = BuiltInRegistries.ENTITY_TYPE.getKey(beast.getType()).getPath();
        return switch (path) {
            case "wolf" -> SoundEvents.FOX_AGGRO;
            case "polar_bear" -> SoundEvents.POLAR_BEAR_WARNING;
            case "hoglin", "zoglin" -> SoundEvents.HOGLIN_ANGRY;
            case "ravager" -> SoundEvents.RAVAGER_ROAR;
            default -> SoundEvents.SPIDER_AMBIENT;
        };
    }

    private static void onTick(ServerTickEvent.Post event) {
        Iterator<Map.Entry<Mob, Lunge>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Mob, Lunge> entry = it.next();
            Mob beast = entry.getKey();
            Lunge lunge = entry.getValue();
            long elapsed = beast.level().getGameTime() - lunge.start;
            if (!beast.isAlive() || beast.isRemoved() || !lunge.target.isAlive() || elapsed > DURATION_TICKS) {
                it.remove();
                LAST_END.put(beast, beast.level().getGameTime());
                continue;
            }
            beast.getLookControl().setLookAt(lunge.target);
            if (elapsed < LEAP_AT) {
                beast.getNavigation().stop();  // crouched, gathering itself
            } else if (elapsed == LEAP_AT && beast.onGround()) {
                Vec3 to = lunge.target.position().subtract(beast.position()).multiply(1, 0, 1);
                double distance = to.length();
                if (distance > 0.01) {
                    Vec3 push = to.normalize().scale(Math.min(LEAP_SPEED, 0.18 + distance * 0.16));
                    beast.setDeltaMovement(push.x, 0.32, push.z);
                    beast.hurtMarked = true;
                }
            } else if (!lunge.bitten && elapsed >= BITE_FROM && elapsed <= BITE_UNTIL
                    && beast.getBoundingBox().inflate(0.45).intersects(lunge.target.getBoundingBox())) {
                lunge.bitten = true;
                bite(beast, lunge.target);
            } else if (!lunge.bitten && elapsed == BITE_UNTIL + 1 && beast.level() instanceof ServerLevel level) {
                level.playSound(null, beast.getX(), beast.getY(), beast.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE,
                        SoundSource.HOSTILE, 0.6F, 0.7F);  // sprang short, or past
            }
        }
        LAST_END.keySet().removeIf(Mob::isRemoved);
    }

    private static void bite(Mob beast, Player target) {
        if (!(beast.level() instanceof ServerLevel level)) {
            return;
        }
        biting = true;
        try {
            beast.doHurtTarget(level, target);
        } finally {
            biting = false;
        }
    }
}
